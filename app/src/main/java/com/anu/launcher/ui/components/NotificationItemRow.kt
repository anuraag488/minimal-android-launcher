package com.anu.launcher.ui.components

import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import android.text.format.DateFormat
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.CalendarRepository
import com.anu.launcher.model.NotificationSwipeAction
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.service.NotificationActionItem
import com.anu.launcher.service.NotificationProgressInfo
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import com.anu.launcher.model.AppProfileType

internal fun TextStyle.scaledBy(factor: Float): TextStyle {
    if (abs(factor - 1f) < 0.001f) return this
    return copy(
        fontSize = if (fontSize != TextUnit.Unspecified) fontSize * factor else fontSize,
        lineHeight = if (lineHeight != TextUnit.Unspecified) lineHeight * factor else lineHeight
    )
}

private val ConsumeHorizontalNestedScroll = object : NestedScrollConnection {
    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource
    ): Offset = Offset(x = available.x, y = 0f)

    override suspend fun onPostFling(
        consumed: Velocity,
        available: Velocity
    ): Velocity = Velocity(x = available.x, y = 0f)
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
    val behavior = LocalSmartHubBehavior.current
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

private data class NotificationRowScaleMetrics(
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
    behavior: SmartHubBehaviorConfig
): NotificationRowScaleMetrics {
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
    val actionLabelStyle = MaterialTheme.typography.labelSmall.scaledBy(actionButtonScale)
    val actionLabelLineHeightDp = with(LocalDensity.current) {
        val lh = actionLabelStyle.lineHeight
        if (lh != TextUnit.Unspecified) lh.toDp() else (16f * actionButtonScale).dp
    }
    return NotificationRowScaleMetrics(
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
        headerLabelStyle = MaterialTheme.typography.labelSmall.scaledBy(headerTextScale),
        titleTextStyle = MaterialTheme.typography.labelLarge.scaledBy(titleTextScale),
        bodyTextStyle = MaterialTheme.typography.bodySmall.scaledBy(bodyTextScale)
    )
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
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
    val metrics = rememberNotificationRowScaleMetrics(LocalSmartHubBehavior.current)
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val swipeDismissSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val swipeRecoilSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val offsetX = remember(notification.key) { Animatable(0f) }
    var rowWidthPx by remember { mutableFloatStateOf(300f) }
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    val latestOnSnooze by rememberUpdatedState(onSnooze)
    val latestDefaultSnooze by rememberUpdatedState(defaultSnoozeMinutes)

    var activeReplyActionIndex by remember(notification.key) { mutableStateOf<Int?>(null) }
    var replyDraft by remember(notification.key) { mutableStateOf("") }
    var snoozeMenuExpanded by remember(notification.key) { mutableStateOf(false) }

    val context = LocalContext.current
    val is24Hour = DateFormat.is24HourFormat(context)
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
    val activeSwipeAction = when {
        offsetX.value > 0f -> effectiveRightAction
        offsetX.value < 0f -> effectiveLeftAction
        else -> NotificationSwipeAction.OFF
    }
    val swipeProgress = if (allowSwipe) {
        (abs(offsetX.value) / (rowWidthPx * 0.45f).coerceAtLeast(1f)).coerceIn(0f, 1f)
    } else {
        0f
    }

    val cardShape = RoundedCornerShape(cardCornerRadius)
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
    val rowBorderWidth = when {
        highlightArgb != null -> 1.6.dp
        hasAccentColor || notification.isMedia -> 1.25.dp
        else -> 0.75.dp
    }

    val swipeBgBaseColor = when (activeSwipeAction) {
        NotificationSwipeAction.SNOOZE -> Color(0xCCB45309)
        NotificationSwipeAction.DISMISS -> Color(0xCCDC2626)
        NotificationSwipeAction.OFF -> Color.Transparent
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { rowWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .clip(cardShape)
            .background(
                if (allowSwipe && activeSwipeAction != NotificationSwipeAction.OFF && abs(offsetX.value) > 4f) {
                    swipeBgBaseColor.copy(alpha = 0.25f + 0.65f * swipeProgress)
                } else {
                    Color.Transparent
                }
            )
    ) {
        if (allowSwipe && activeSwipeAction != NotificationSwipeAction.OFF && abs(offsetX.value) > 12f) {
            NotificationSwipeBackground(
                activeSwipeAction = activeSwipeAction,
                isSwipeRight = offsetX.value > 0f,
                defaultSnoozeMinutes = defaultSnoozeMinutes,
                modifier = Modifier.matchParentSize()
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(if (allowSwipe) offsetX.value.roundToInt() else 0, 0) }
                .alpha(1f - 0.35f * swipeProgress)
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
                .border(rowBorderWidth, rowBorder, cardShape)
                .then(
                    if (allowSwipe) {
                        Modifier.pointerInput(notification.key, effectiveLeftAction, effectiveRightAction) {
                            var dragX = 0f
                            detectHorizontalDragGestures(
                                onDragStart = {
                                    dragX = offsetX.value
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    val minX = if (latestLeftAction != NotificationSwipeAction.OFF) -rowWidthPx else 0f
                                    val maxX = if (latestRightAction != NotificationSwipeAction.OFF) rowWidthPx else 0f
                                    val clamped = (dragX + dragAmount).coerceIn(minX, maxX)
                                    if (clamped != dragX || abs(dragX) > 1f) {
                                        dragX = clamped
                                        change.consume()
                                        scope.launch {
                                            offsetX.snapTo(clamped)
                                        }
                                    }
                                },
                                onDragEnd = {
                                    val endX = dragX
                                    dragX = 0f
                                    val threshold = (rowWidthPx * 0.32f).coerceAtLeast(90f)
                                    val triggeredAction = when {
                                        endX >= threshold -> latestRightAction
                                        endX <= -threshold -> latestLeftAction
                                        else -> NotificationSwipeAction.OFF
                                    }
                                    if (triggeredAction != NotificationSwipeAction.OFF) {
                                        scope.launch {
                                            val target = if (endX > 0f) rowWidthPx else -rowWidthPx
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
                                        scope.launch {
                                            offsetX.animateTo(0f, swipeRecoilSpec)
                                        }
                                    }
                                },
                                onDragCancel = {
                                    dragX = 0f
                                    scope.launch { offsetX.animateTo(0f, swipeRecoilSpec) }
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

            val actionCornerRadius = (cardCornerRadius * 0.78f).coerceAtLeast(0.dp)
            val actionShape = RoundedCornerShape(actionCornerRadius)
            val mediaBtnShape = if (cardCornerRadius >= 18.dp) {
                CircleShape
            } else {
                RoundedCornerShape((cardCornerRadius * 0.85f).coerceAtLeast(0.dp))
            }
            val replyInputShape = RoundedCornerShape((cardCornerRadius * 0.75f).coerceAtLeast(0.dp))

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
            tint = Color.White,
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
            color = Color.White,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun NotificationRowHeader(
    notification: ActiveNotificationItem,
    metrics: NotificationRowScaleMetrics,
    timeLabel: String,
    cardCornerRadius: Dp,
    showCloseButton: Boolean,
    closeButtonOnLeft: Boolean,
    canSnooze: Boolean,
    snoozeMenuExpanded: Boolean,
    defaultSnoozeMinutes: Int,
    onSnoozeExpandedChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onSnooze: (Int) -> Unit
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showCloseButton && notification.isClearable && closeButtonOnLeft) {
            NotificationDismissIconButton(
                buttonSize = metrics.controlBtnSizeDp,
                iconSize = metrics.controlBtnIconDp,
                onClick = onDismiss
            )
            if (canSnooze && metrics.showSnoozeIconButton) {
                Spacer(modifier = Modifier.width(metrics.controlBtnGapDp))
                NotificationSnoozeIconButton(
                    expanded = snoozeMenuExpanded,
                    defaultMinutes = defaultSnoozeMinutes,
                    buttonSize = metrics.controlBtnSizeDp,
                    iconSize = metrics.controlBtnIconDp,
                    onExpandedChange = onSnoozeExpandedChange,
                    onSelectMinutes = onSnooze
                )
            }
            Spacer(modifier = Modifier.width(metrics.controlBtnGapDp))
        }

        if (notification.conversationAvatar != null) {
            val avatarDp = (26f * metrics.appIconScale).coerceIn(16f, 44f).dp
            val miniBadgeDp = (12f * metrics.appIconScale).coerceIn(9f, 20f).dp
            Box(modifier = Modifier.size(avatarDp)) {
                Image(
                    bitmap = notification.conversationAvatar,
                    contentDescription = notification.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .border(0.75.dp, palette.borderSubtle, CircleShape)
                )
                if (notification.appIcon != null) {
                    Image(
                        bitmap = notification.appIcon,
                        contentDescription = notification.appName,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(miniBadgeDp)
                            .clip(CircleShape)
                            .background(palette.cardSurfaceElevated)
                            .border(0.75.dp, palette.cardSurfaceElevated, CircleShape)
                    )
                }
            }
        } else if (notification.appIcon != null) {
            Image(
                bitmap = notification.appIcon,
                contentDescription = notification.appName,
                modifier = Modifier
                    .size((20f * metrics.appIconScale).coerceIn(14f, 36f).dp)
                    .clip(RoundedCornerShape(5.dp))
            )
        } else {
            Icon(
                painter = painterResource(R.drawable.ic_notifications),
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.size((18f * metrics.appIconScale).coerceIn(13f, 34f).dp)
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        val headerAppLabel = remember(notification.appName, notification.subText) {
            val sub = notification.subText?.trim().orEmpty()
            if (sub.isNotEmpty() && !sub.equals(notification.appName, ignoreCase = true)) {
                "${notification.appName} • $sub"
            } else {
                notification.appName
            }
        }
        Text(
            text = headerAppLabel,
            style = metrics.headerLabelStyle,
            color = palette.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        val badgeShape = RoundedCornerShape((cardCornerRadius * 0.75f).coerceAtLeast(0.dp))
        if (notification.profileType != AppProfileType.PERSONAL) {
            val profileIconRes = when (notification.profileType) {
                AppProfileType.WORK -> R.drawable.ic_cat_work
                AppProfileType.PRIVATE -> R.drawable.ic_cat_shield
                AppProfileType.CLONE, AppProfileType.PERSONAL -> R.drawable.ic_apps
            }
            val profileLabel = when (notification.profileType) {
                AppProfileType.WORK -> "Work"
                AppProfileType.PRIVATE -> "Private"
                AppProfileType.CLONE -> "Clone"
                AppProfileType.PERSONAL -> ""
            }
            Row(
                modifier = Modifier
                    .padding(end = 6.dp)
                    .clip(badgeShape)
                    .background(palette.primaryContainer)
                    .padding(horizontal = 5.dp, vertical = 1.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(profileIconRes),
                    contentDescription = profileLabel,
                    tint = palette.onPrimaryContainer,
                    modifier = Modifier.size(10.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = profileLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.onPrimaryContainer,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
        if (notification.isRulePinned) {
            Row(
                modifier = Modifier
                    .padding(end = 6.dp)
                    .clip(badgeShape)
                    .background(palette.warningContainer)
                    .padding(horizontal = 6.dp, vertical = 1.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_pin),
                    contentDescription = "Pinned",
                    tint = palette.onWarningContainer,
                    modifier = Modifier.size(10.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = "Pinned",
                    style = metrics.headerLabelStyle,
                    color = palette.onWarningContainer
                )
            }
        }

        if (notification.callInfo != null) {
            Row(
                modifier = Modifier
                    .padding(end = 6.dp)
                    .clip(badgeShape)
                    .background(palette.successContainer)
                    .padding(horizontal = 6.dp, vertical = 1.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_call),
                    contentDescription = "Call",
                    tint = palette.onSuccessContainer,
                    modifier = Modifier.size(10.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = if (notification.callInfo.isVideo) "Video" else "Call",
                    style = metrics.headerLabelStyle,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.onSuccessContainer
                )
            }
        } else if (notification.isMedia) {
            Box(
                modifier = Modifier
                    .padding(end = 6.dp)
                    .clip(badgeShape)
                    .background(palette.primaryContainer)
                    .padding(horizontal = 6.dp, vertical = 1.dp)
            ) {
                Text(
                    text = "Media",
                    style = metrics.headerLabelStyle,
                    color = palette.onPrimaryContainer
                )
            }
        } else if (notification.messages.isNotEmpty()) {
            val countBadge = when {
                notification.isGroupConversation && notification.messages.size > 1 ->
                    "Group • ${notification.messages.size}"
                notification.isGroupConversation -> "Group"
                notification.messages.size > 1 -> "${notification.messages.size} msgs"
                else -> null
            }
            if (countBadge != null) {
                Box(
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .clip(badgeShape)
                        .background(palette.primaryContainer)
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = countBadge,
                        style = metrics.headerLabelStyle,
                        color = palette.onPrimaryContainer
                    )
                }
            }
        }

        if (notification.chronometer != null) {
            LiveChronometerBadge(
                chronometer = notification.chronometer,
                badgeShape = badgeShape,
                textStyle = metrics.headerLabelStyle
            )
        } else {
            Text(
                text = timeLabel,
                style = metrics.headerLabelStyle,
                color = palette.textHint
            )
        }

        if (showCloseButton && notification.isClearable && !closeButtonOnLeft) {
            Spacer(modifier = Modifier.width(metrics.controlBtnGapDp))
            if (canSnooze && metrics.showSnoozeIconButton) {
                NotificationSnoozeIconButton(
                    expanded = snoozeMenuExpanded,
                    defaultMinutes = defaultSnoozeMinutes,
                    buttonSize = metrics.controlBtnSizeDp,
                    iconSize = metrics.controlBtnIconDp,
                    onExpandedChange = onSnoozeExpandedChange,
                    onSelectMinutes = onSnooze
                )
                Spacer(modifier = Modifier.width(metrics.controlBtnGapDp))
            }
            NotificationDismissIconButton(
                buttonSize = metrics.controlBtnSizeDp,
                iconSize = metrics.controlBtnIconDp,
                onClick = onDismiss
            )
        }
    }
}

@Composable
private fun NotificationRowBody(
    notification: ActiveNotificationItem,
    metrics: NotificationRowScaleMetrics,
    effectiveAccentArgb: Int?,
    cardCornerRadius: Dp,
    onOpen: () -> Unit,
    onLongPress: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val primaryCustomRv = if (!notification.isMedia) notification.primaryCustomView else null
    val fallbackCustomRv = if (!notification.isMedia) notification.fallbackCustomView else null
    var customViewFailed by remember(notification.key, primaryCustomRv, fallbackCustomRv) {
        mutableStateOf(false)
    }

    if (primaryCustomRv != null && !customViewFailed) {
        NotificationRemoteViewsHost(
            notificationKey = notification.key,
            primaryRemoteViews = primaryCustomRv,
            fallbackRemoteViews = fallbackCustomRv,
            cornerRadius = (cardCornerRadius * 0.72f).coerceAtLeast(0.dp),
            onOpen = onOpen,
            onLongPress = onLongPress,
            onInflateFailed = { customViewFailed = true }
        )
        return
    }

    val thumbSizeDp = (44f * metrics.thumbScale).coerceIn(20f, 96f).dp
    val thumbBitmap = if (notification.messages.isEmpty()) notification.largeIcon else null
    if (thumbBitmap != null) {
        val thumbShape = if (notification.callInfo != null) {
            CircleShape
        } else {
            RoundedCornerShape((cardCornerRadius * 0.62f).coerceAtLeast(6.dp))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = notification.title,
                    style = metrics.titleTextStyle,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Medium
                )
                if (notification.text.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = notification.text,
                        style = metrics.bodyTextStyle,
                        color = palette.textSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Image(
                bitmap = thumbBitmap,
                contentDescription = notification.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(thumbSizeDp)
                    .clip(thumbShape)
                    .border(0.75.dp, palette.borderSubtle, thumbShape)
            )
        }
    } else {
        Text(
            text = notification.title,
            style = metrics.titleTextStyle,
            color = palette.textPrimary,
            fontWeight = FontWeight.Medium
        )

        if (notification.messages.isNotEmpty()) {
            Spacer(modifier = Modifier.height(5.dp))
            MessagingConversationSection(
                notificationKey = notification.key,
                conversationTitle = notification.title,
                isGroupConversation = notification.isGroupConversation,
                messages = notification.messages,
                bubbleCornerRadius = cardCornerRadius
            )
        } else if (notification.text.isNotEmpty()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = notification.text,
                style = metrics.bodyTextStyle,
                color = palette.textSecondary
            )
        }
    }

    val notifProgress = if (!notification.isMedia) notification.progress else null
    if (notifProgress != null) {
        val progressTint = remember(effectiveAccentArgb, palette.isDark, palette.primary) {
            if (effectiveAccentArgb != null) {
                resolveNotificationBorderColor(
                    accentColorArgb = effectiveAccentArgb,
                    isDarkTheme = palette.isDark,
                    isMedia = true,
                    fallbackColor = palette.primary
                ).copy(alpha = 0.95f)
            } else {
                palette.primary
            }
        }
        val alreadyHasPercent = !notifProgress.indeterminate && (
            notification.text.contains("${notifProgress.percent}%") ||
                notification.title.contains("${notifProgress.percent}%")
            )
        Spacer(modifier = Modifier.height(6.dp))
        NotificationProgressSection(
            progress = notifProgress,
            barColor = progressTint,
            showPercentLabel = !notifProgress.indeterminate && !alreadyHasPercent
        )
    }

    val bigPic = notification.bigPicture
    if (bigPic != null && bigPic.width > 0 && bigPic.height > 0) {
        val picShape = RoundedCornerShape((cardCornerRadius * 0.72f).coerceAtLeast(0.dp))
        val aspect = (bigPic.width.toFloat() / bigPic.height.toFloat()).coerceIn(0.35f, 4.0f)
        Spacer(modifier = Modifier.height(6.dp))
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val safeWidth = if (maxWidth.value.isFinite()) maxWidth else 280.dp
            val fitBaseHeight = (safeWidth / aspect).coerceAtMost(210.dp)
            val fitBaseWidth = (fitBaseHeight * aspect).coerceAtMost(safeWidth)
            val desiredWidth = fitBaseWidth * metrics.bigPictureScale
            val desiredHeight = fitBaseHeight * metrics.bigPictureScale
            val (finalWidth, finalHeight, scaleMode) = if (desiredWidth <= safeWidth) {
                val clampedH = desiredHeight.coerceIn(36.dp, 360.dp)
                val clampedW = (clampedH * aspect).coerceAtMost(safeWidth)
                Triple(clampedW, clampedH, ContentScale.Fit)
            } else {
                val clampedH = desiredHeight.coerceIn(36.dp, 360.dp)
                Triple(safeWidth, clampedH, ContentScale.Crop)
            }
            Image(
                bitmap = bigPic,
                contentDescription = notification.bigPictureDescription ?: notification.title,
                contentScale = scaleMode,
                modifier = Modifier
                    .width(finalWidth)
                    .height(finalHeight)
                    .clip(picShape)
                    .border(0.75.dp, palette.borderSubtle, picShape)
            )
        }
    }
}

@Composable
private fun NotificationRowActions(
    notification: ActiveNotificationItem,
    metrics: NotificationRowScaleMetrics,
    actionShape: RoundedCornerShape,
    mediaBtnShape: RoundedCornerShape,
    activeReplyActionIndex: Int?,
    onToggleReplyAction: (Int) -> Unit,
    onTriggerAction: (NotificationActionItem) -> Unit
) {
    val palette = LocalLauncherPalette.current
    if (notification.isMedia) {
        val mediaRowGap = (8f * metrics.actionButtonScale).coerceIn(5f, 12f).dp
        val primaryMediaBoxDp = (38f * metrics.actionButtonScale).coerceIn(26f, 52f).dp
        val secondaryMediaBoxDp = (34f * metrics.actionButtonScale).coerceIn(22f, 46f).dp
        val primaryMediaIconDp = (22f * metrics.actionButtonScale).coerceIn(14f, 30f).dp
        val secondaryMediaIconDp = (19f * metrics.actionButtonScale).coerceIn(12f, 26f).dp
        val mediaTextPadV = (6f * metrics.actionButtonScale).coerceIn(3f, 10f).dp
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .nestedScroll(ConsumeHorizontalNestedScroll)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(mediaRowGap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            notification.actions.forEachIndexed { idx, action ->
                val isReplyOpen = activeReplyActionIndex == idx
                val mappedMedia = remember(action.title, notification.mediaProgress?.isPlaying) {
                    resolveMediaActionIcon(
                        title = action.title,
                        isPlaying = notification.mediaProgress?.isPlaying
                    )
                }
                val hasIcon = mappedMedia != null || action.icon != null
                val isPrimaryControl = mappedMedia?.second == true || isReplyOpen
                val bgColor = if (isPrimaryControl) palette.primary else palette.primaryContainer
                val fgColor = if (isPrimaryControl) palette.onPrimary else palette.onPrimaryContainer
                val borderColor = if (isPrimaryControl) palette.primary else palette.primary.copy(alpha = 0.45f)

                if (hasIcon) {
                    Box(
                        modifier = Modifier
                            .size(if (isPrimaryControl) primaryMediaBoxDp else secondaryMediaBoxDp)
                            .clip(mediaBtnShape)
                            .background(bgColor)
                            .border(0.75.dp, borderColor, mediaBtnShape)
                            .clickable {
                                if (action.hasRemoteInput) {
                                    onToggleReplyAction(idx)
                                } else {
                                    onTriggerAction(action)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (mappedMedia != null) {
                            Icon(
                                painter = painterResource(mappedMedia.first),
                                contentDescription = action.title.ifEmpty { "Media control" },
                                tint = fgColor,
                                modifier = Modifier.size(if (isPrimaryControl) primaryMediaIconDp else secondaryMediaIconDp)
                            )
                        } else if (action.icon != null) {
                            Image(
                                bitmap = action.icon,
                                contentDescription = action.title.ifEmpty { "Media action" },
                                colorFilter = if (action.isIconMonochrome) ColorFilter.tint(fgColor) else null,
                                modifier = Modifier.size(secondaryMediaIconDp)
                            )
                        }
                    }
                } else if (action.title.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = secondaryMediaBoxDp)
                            .clip(actionShape)
                            .background(bgColor)
                            .border(0.75.dp, borderColor, actionShape)
                            .clickable {
                                if (action.hasRemoteInput) {
                                    onToggleReplyAction(idx)
                                } else {
                                    onTriggerAction(action)
                                }
                            }
                            .padding(horizontal = metrics.actionPadH, vertical = mediaTextPadV),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = action.title,
                            style = metrics.actionLabelStyle,
                            color = fgColor,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .nestedScroll(ConsumeHorizontalNestedScroll)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(metrics.actionRowGap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            notification.actions.forEachIndexed { idx, action ->
                val isReplyOpen = activeReplyActionIndex == idx
                val actionFg = if (isReplyOpen) palette.onPrimary else palette.onPrimaryContainer
                Row(
                    modifier = Modifier
                        .heightIn(min = metrics.actionMinHeightDp)
                        .clip(actionShape)
                        .background(if (isReplyOpen) palette.primary else palette.primaryContainer)
                        .border(
                            0.75.dp,
                            if (isReplyOpen) palette.primary else palette.primary.copy(alpha = 0.45f),
                            actionShape
                        )
                        .clickable {
                            if (action.hasRemoteInput) {
                                onToggleReplyAction(idx)
                            } else {
                                onTriggerAction(action)
                            }
                        }
                        .padding(horizontal = metrics.actionPadH, vertical = metrics.actionPadV),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(metrics.actionInnerGap)
                ) {
                    if (action.icon != null) {
                        Image(
                            bitmap = action.icon,
                            contentDescription = action.title.ifEmpty { "Action" },
                            colorFilter = if (action.isIconMonochrome) ColorFilter.tint(actionFg) else null,
                            modifier = Modifier.size(metrics.actionIconDp)
                        )
                    }
                    if (action.title.isNotEmpty()) {
                        Text(
                            text = action.title,
                            style = metrics.actionLabelStyle,
                            color = actionFg,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationInlineDirectReply(
    replyAction: NotificationActionItem,
    replyDraft: String,
    metrics: NotificationRowScaleMetrics,
    actionShape: RoundedCornerShape,
    mediaBtnShape: RoundedCornerShape,
    replyInputShape: RoundedCornerShape,
    onReplyDraftChange: (String) -> Unit,
    onSendReply: (text: String, fromChoice: Boolean) -> Unit,
    onCancelReply: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    if (replyAction.replyChoices.isNotEmpty()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .nestedScroll(ConsumeHorizontalNestedScroll)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            replyAction.replyChoices.forEach { choice ->
                Box(
                    modifier = Modifier
                        .clip(actionShape)
                        .background(palette.cardSurfaceSubtle)
                        .border(0.75.dp, palette.primary.copy(alpha = 0.45f), actionShape)
                        .clickable { onSendReply(choice, true) }
                        .padding(
                            horizontal = metrics.actionPadH,
                            vertical = (4f * metrics.actionButtonScale).coerceIn(2f, 8f).dp
                        )
                ) {
                    Text(
                        text = choice,
                        style = metrics.actionLabelStyle,
                        color = palette.textPrimary,
                        maxLines = 1
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
    }

    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(replyAction) {
        runCatching { focusRequester.requestFocus() }
        keyboardController?.show()
    }

    val submitReply = {
        val trimmed = replyDraft.trim()
        if (trimmed.isNotEmpty()) {
            onSendReply(trimmed, false)
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        OutlinedTextField(
            value = replyDraft,
            onValueChange = onReplyDraftChange,
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester),
            singleLine = true,
            textStyle = MaterialTheme.typography.bodySmall.copy(color = palette.textPrimary),
            shape = replyInputShape,
            placeholder = {
                Text(
                    text = replyAction.replyPlaceholder ?: "Write a reply…",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textHint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { submitReply() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = palette.cardSurfaceSubtle,
                unfocusedContainerColor = palette.cardSurfaceSubtle.copy(alpha = 0.7f),
                focusedBorderColor = palette.primary,
                unfocusedBorderColor = palette.borderSubtle,
                cursorColor = palette.primary
            )
        )

        IconButton(
            onClick = submitReply,
            enabled = replyDraft.isNotBlank(),
            modifier = Modifier
                .size(36.dp)
                .clip(mediaBtnShape)
                .background(if (replyDraft.isNotBlank()) palette.primary else palette.borderSubtle)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_send),
                contentDescription = "Send reply",
                tint = if (replyDraft.isNotBlank()) palette.onPrimary else palette.textMuted,
                modifier = Modifier.size(18.dp)
            )
        }

        IconButton(
            onClick = onCancelReply,
            modifier = Modifier.size(30.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_close),
                contentDescription = "Cancel reply",
                tint = palette.textSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NotificationProgressSection(
    progress: NotificationProgressInfo,
    barColor: Color,
    showPercentLabel: Boolean
) {
    val palette = LocalLauncherPalette.current
    val isLauncherStarted = LocalIsLauncherStarted.current
    val pillShape = RoundedCornerShape(999.dp)

    if (progress.indeterminate) {
        if (!isLauncherStarted) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(pillShape)
                    .background(palette.borderSubtle)
            )
            return
        }
        LinearWavyProgressIndicator(
            modifier = Modifier.fillMaxWidth(),
            color = barColor,
            trackColor = palette.borderSubtle
        )
    } else {
        val animatedFraction by animateFloatAsState(
            targetValue = progress.fraction,
            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
            label = "notif_determinate_progress"
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (progress.segments.size >= 2) {
                val totalLen = progress.segments.sumOf { it.length }.coerceAtLeast(1)
                val filledLen = (animatedFraction * totalLen.toFloat()).coerceIn(0f, totalLen.toFloat())
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    var cursor = 0f
                    progress.segments.forEach { seg ->
                        val segLen = seg.length.toFloat().coerceAtLeast(1f)
                        val segFill = ((filledLen - cursor) / segLen).coerceIn(0f, 1f)
                        cursor += segLen
                        val segColor = seg.colorArgb?.let { Color(it) } ?: barColor
                        Box(
                            modifier = Modifier
                                .weight(segLen)
                                .height(5.dp)
                                .clip(pillShape)
                                .background(palette.borderSubtle)
                        ) {
                            if (segFill > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(segFill)
                                        .height(5.dp)
                                        .clip(pillShape)
                                        .background(segColor)
                                )
                            }
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.5.dp)
                        .clip(pillShape)
                        .background(palette.borderSubtle)
                ) {
                    if (animatedFraction > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedFraction)
                                .height(4.5.dp)
                                .clip(pillShape)
                                .background(barColor)
                        )
                    }
                }
            }
            if (showPercentLabel) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${progress.percent}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun NotificationDismissIconButton(
    buttonSize: Dp = 32.dp,
    iconSize: Dp = 18.dp,
    onClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Box(
        modifier = Modifier
            .size(buttonSize)
            .clip(CircleShape)
            .background(palette.danger.copy(alpha = if (palette.isDark) 0.18f else 0.12f))
            .clickable(onClickLabel = "Dismiss notification", onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_close),
            contentDescription = "Cancel notification",
            tint = palette.danger,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
private fun NotificationSnoozeIconButton(
    expanded: Boolean,
    defaultMinutes: Int,
    buttonSize: Dp = 32.dp,
    iconSize: Dp = 18.dp,
    onExpandedChange: (Boolean) -> Unit,
    onSelectMinutes: (Int) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val presets = remember(defaultMinutes) {
        (listOf(defaultMinutes) + NotificationWidgetConfig.SNOOZE_PRESETS_MINUTES).distinct().sorted()
    }
    Box {
        Box(
            modifier = Modifier
                .size(buttonSize)
                .clip(CircleShape)
                .background(palette.warningContainer.copy(alpha = if (palette.isDark) 0.72f else 0.85f))
                .clickable(onClickLabel = "Snooze notification") { onExpandedChange(true) },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_snooze),
                contentDescription = "Snooze notification",
                tint = palette.onWarningContainer,
                modifier = Modifier.size(iconSize)
            )
        }
        LauncherPopupMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) }
        ) {
            presets.forEach { mins ->
                val isDefault = mins == defaultMinutes
                val label = when {
                    mins < 60 -> "Snooze $mins min"
                    mins == 60 -> "Snooze 1 hour"
                    mins % 60 == 0 -> "Snooze ${mins / 60} hours"
                    else -> "Snooze ${mins / 60}h ${mins % 60}m"
                }
                LauncherPopupMenuItem(
                    text = if (isDefault) "$label (default)" else label,
                    iconRes = R.drawable.ic_snooze,
                    selected = isDefault,
                    onClick = { onSelectMinutes(mins) }
                )
            }
        }
    }
}
