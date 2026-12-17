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
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.os.SystemClock
import android.text.format.DateFormat
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.toArgb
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
import androidx.compose.ui.viewinterop.AndroidView
import com.anu.launcher.R
import com.anu.launcher.data.CalendarRepository
import com.anu.launcher.model.NotificationSwipeAction
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.MediaProgressInfo
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.service.NotificationActionItem
import com.anu.launcher.service.NotificationMessageItem
import com.anu.launcher.service.NotificationCallInfo
import com.anu.launcher.service.NotificationChronometerInfo
import com.anu.launcher.service.NotificationProgressInfo
import com.anu.launcher.model.ThemeContrastOption
import com.anu.launcher.ui.theme.ColorMath
import com.anu.launcher.ui.theme.LauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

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
    val behavior = LocalNotificationCardBehavior.current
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
    behavior: NotificationCardBehaviorConfig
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
    val metrics = rememberNotificationRowScaleMetrics(LocalNotificationCardBehavior.current)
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
                    tint = palette.tertiary,
                    modifier = Modifier.size(10.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = "Pinned",
                    style = metrics.headerLabelStyle,
                    color = palette.warning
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
                tint = palette.warning,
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

private fun themedRemoteViewsContext(base: Context, isDark: Boolean): Context {
    val desiredNight = if (isDark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
    val currentNight = base.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
    if (currentNight == desiredNight) return base
    val cfg = Configuration(base.resources.configuration).apply {
        uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or desiredNight
    }
    return runCatching { base.createConfigurationContext(cfg) }.getOrDefault(base)
}

private fun hasOwnVisibleBackground(view: View): Boolean {
    val bg = view.background ?: return false
    return when (bg) {
        is ColorDrawable -> AndroidColor.alpha(bg.color) >= 140
        else -> bg.alpha >= 140
    }
}

private fun adaptRemoteViewsTextContrast(root: View, palette: LauncherPalette) {
    val effectiveCardBg = ColorMath.compositeOver(
        palette.cardSurfaceElevated,
        if (palette.isDark) Color(0xFF121620) else Color(0xFFF3F5F9)
    )
    val primaryArgb = palette.textPrimary.toArgb()
    val secondaryArgb = palette.textSecondary.toArgb()

    fun visit(view: View, ancestorHasBackground: Boolean) {
        val ownBg = hasOwnVisibleBackground(view)
        val hasSurfaceBehind = ancestorHasBackground || ownBg
        if (view is TextView && !hasSurfaceBehind) {
            val curColor = view.currentTextColor
            val curAlpha = AndroidColor.alpha(curColor)
            if (curAlpha >= 32) {
                val ratio = ColorMath.contrastRatio(Color(curColor).copy(alpha = 1f), effectiveCardBg)
                if (ratio < 3.6f) {
                    view.setTextColor(if (curAlpha <= 195) secondaryArgb else primaryArgb)
                }
            }
            val hintColor = view.currentHintTextColor
            val hintAlpha = AndroidColor.alpha(hintColor)
            if (hintAlpha >= 32) {
                val hintRatio = ColorMath.contrastRatio(Color(hintColor).copy(alpha = 1f), effectiveCardBg)
                if (hintRatio < 3.0f) {
                    view.setHintTextColor(secondaryArgb)
                }
            }
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                visit(view.getChildAt(i), hasSurfaceBehind)
            }
        }
    }

    visit(root, ancestorHasBackground = false)
}

private class RemoteViewsAppliedState {
    var lastAppliedRef: RemoteViews? = null
    var lastAppliedLayoutId: Int = 0
    var lastTintKey: Int = 0

    fun reset() {
        lastAppliedRef = null
        lastAppliedLayoutId = 0
        lastTintKey = 0
    }
}

@Composable
private fun NotificationRemoteViewsHost(
    notificationKey: String,
    primaryRemoteViews: RemoteViews,
    fallbackRemoteViews: RemoteViews?,
    cornerRadius: Dp,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
    onInflateFailed: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val latestOnOpen by rememberUpdatedState(onOpen)
    val latestOnLongPress by rememberUpdatedState(onLongPress)
    val latestOnFailed by rememberUpdatedState(onInflateFailed)
    val applied = remember(notificationKey, palette.isDark) { RemoteViewsAppliedState() }
    val currentTintKey = remember(palette.textPrimary, palette.textSecondary, palette.cardSurfaceElevated) {
        var h = palette.textPrimary.hashCode()
        h = 31 * h + palette.textSecondary.hashCode()
        31 * h + palette.cardSurfaceElevated.hashCode()
    }
    val clipShape = RoundedCornerShape(cornerRadius)

    key(notificationKey, palette.isDark) {
        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 280.dp)
                .clip(clipShape),
            factory = { ctx ->
                FrameLayout(ctx).apply {
                    clipToPadding = false
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                    setOnClickListener { latestOnOpen() }
                    setOnLongClickListener {
                        latestOnLongPress()
                        true
                    }
                }
            },
            update = { container ->
                container.setOnClickListener { latestOnOpen() }
                container.setOnLongClickListener {
                    latestOnLongPress()
                    true
                }
                if (applied.lastAppliedRef === primaryRemoteViews && container.childCount > 0) {
                    if (applied.lastTintKey != currentTintKey) {
                        container.getChildAt(0)?.let { adaptRemoteViewsTextContrast(it, palette) }
                        applied.lastTintKey = currentTintKey
                    }
                    return@AndroidView
                }

                val themedCtx = themedRemoteViewsContext(container.context, palette.isDark)

                // Fast in-place reapply when layout resource ID is unchanged (prevents flicker on live updates)
                val existingChild = container.getChildAt(0)
                val reapplied = existingChild != null &&
                    applied.lastAppliedLayoutId != 0 &&
                    applied.lastAppliedLayoutId == primaryRemoteViews.layoutId &&
                    runCatching {
                        primaryRemoteViews.reapply(themedCtx, existingChild)
                    }.isSuccess

                if (reapplied) {
                    adaptRemoteViewsTextContrast(existingChild, palette)
                    applied.lastAppliedRef = primaryRemoteViews
                    applied.lastTintKey = currentTintKey
                    return@AndroidView
                }

                var appliedLayoutId = primaryRemoteViews.layoutId
                val inflated = runCatching {
                    primaryRemoteViews.apply(themedCtx, container)
                }.getOrNull() ?: fallbackRemoteViews?.let { fb ->
                    appliedLayoutId = fb.layoutId
                    runCatching { fb.apply(themedCtx, container) }.getOrNull()
                }

                if (inflated != null) {
                    val lp = inflated.layoutParams ?: FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                    lp.width = ViewGroup.LayoutParams.MATCH_PARENT
                    if (lp.height == ViewGroup.LayoutParams.MATCH_PARENT) {
                        lp.height = ViewGroup.LayoutParams.WRAP_CONTENT
                    }
                    inflated.layoutParams = lp
                    adaptRemoteViewsTextContrast(inflated, palette)
                    container.removeAllViews()
                    container.addView(inflated)
                    applied.lastAppliedRef = primaryRemoteViews
                    applied.lastAppliedLayoutId = appliedLayoutId
                    applied.lastTintKey = currentTintKey
                } else {
                    container.removeAllViews()
                    applied.reset()
                    latestOnFailed()
                }
            },
            onRelease = { container ->
                container.setOnClickListener(null)
                container.setOnLongClickListener(null)
                container.removeAllViews()
                applied.reset()
            }
        )
    }
}

private const val COLLAPSED_MESSAGE_LIMIT = 4

private val DarkSenderAccentPalette = listOf(
    Color(0xFF93C5FD),
    Color(0xFF6EE7B7),
    Color(0xFFFCD34D),
    Color(0xFFC4B5FD),
    Color(0xFFFDA4AF),
    Color(0xFF67E8F9),
    Color(0xFFFDBA74)
)

private val LightSenderAccentPalette = listOf(
    Color(0xFF1D4ED8),
    Color(0xFF047857),
    Color(0xFFB45309),
    Color(0xFF6D28D9),
    Color(0xFFBE123C),
    Color(0xFF0E7490),
    Color(0xFFC2410C)
)

private fun senderAccentColor(senderName: String, isDark: Boolean): Color {
    val accents = if (isDark) DarkSenderAccentPalette else LightSenderAccentPalette
    if (senderName.isBlank()) return accents[0]
    val idx = (senderName.lowercase().hashCode() and 0x7fffffff) % accents.size
    return accents[idx]
}

@Composable
private fun MessagingConversationSection(
    notificationKey: String,
    conversationTitle: String,
    isGroupConversation: Boolean,
    messages: List<NotificationMessageItem>,
    bubbleCornerRadius: Dp = 14.dp
) {
    val palette = LocalLauncherPalette.current
    val mainBubbleRadius = bubbleCornerRadius.coerceIn(0.dp, 22.dp)
    val contBubbleRadius = (mainBubbleRadius * 0.5f).coerceAtLeast(0.dp)
    val tailBubbleRadius = (mainBubbleRadius * 0.33f).coerceAtLeast(0.dp)
    val toggleShape = RoundedCornerShape(mainBubbleRadius)
    val expanded = NotificationUiRuntimeStore.isConversationExpanded(notificationKey)
    val hiddenCount = (messages.size - COLLAPSED_MESSAGE_LIMIT).coerceAtLeast(0)
    val visibleMessages = if (expanded || hiddenCount == 0) {
        messages
    } else {
        messages.takeLast(COLLAPSED_MESSAGE_LIMIT)
    }

    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (hiddenCount > 0) {
            Box(
                modifier = Modifier
                    .clip(toggleShape)
                    .background(palette.cardSurfaceSubtle)
                    .border(0.75.dp, palette.primary.copy(alpha = 0.45f), toggleShape)
                    .clickable { NotificationUiRuntimeStore.setConversationExpanded(notificationKey, !expanded) }
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            ) {
                val msgBehavior = LocalNotificationCardBehavior.current
                val msgHeaderScale = msgBehavior.headerTextScalePercent.coerceIn(
                    NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT,
                    NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT
                ) / 100f
                Text(
                    text = if (expanded) {
                        "Show fewer messages"
                    } else {
                        "Show $hiddenCount earlier message${if (hiddenCount == 1) "" else "s"}"
                    },
                    style = MaterialTheme.typography.labelSmall.scaledBy(msgHeaderScale),
                    color = palette.primary
                )
            }
        }

        visibleMessages.forEachIndexed { index, msg ->
            key(msg.id) {
                val prev = visibleMessages.getOrNull(index - 1)
                val next = visibleMessages.getOrNull(index + 1)

                val isContinuation = prev != null &&
                    prev.isFromSelf == msg.isFromSelf &&
                    prev.senderName.equals(msg.senderName, ignoreCase = true)

                val isLastInRun = next == null ||
                    next.isFromSelf != msg.isFromSelf ||
                    !next.senderName.equals(msg.senderName, ignoreCase = true)

                val msgTimeText = remember(msg.timestamp, is24Hour) {
                    if (msg.timestamp > 0L) CalendarRepository.formatLocalTime(msg.timestamp, is24Hour) else ""
                }
                val nextTimeText = remember(next?.timestamp, is24Hour) {
                    val ts = next?.timestamp ?: 0L
                    if (ts > 0L) CalendarRepository.formatLocalTime(ts, is24Hour) else ""
                }
                val showTimestamp = msgTimeText.isNotEmpty() && (isLastInRun || msgTimeText != nextTimeText)

                val showSenderHeader = !isContinuation && when {
                    msg.isFromSelf -> true
                    isGroupConversation -> msg.senderName.isNotEmpty()
                    else -> msg.senderName.isNotEmpty() &&
                        !msg.senderName.equals(conversationTitle, ignoreCase = true)
                }

                if (msg.isFromSelf) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 24.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        val outShape = RoundedCornerShape(
                            topStart = mainBubbleRadius,
                            topEnd = if (isContinuation) contBubbleRadius else mainBubbleRadius,
                            bottomStart = mainBubbleRadius,
                            bottomEnd = tailBubbleRadius
                        )
                        Column(
                            modifier = Modifier
                                .clip(outShape)
                                .background(palette.outgoingBubbleSurface)
                                .border(0.75.dp, palette.outgoingBubbleBorder, outShape)
                                .padding(horizontal = 9.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            if (showSenderHeader) {
                                val senderHeaderScale = LocalNotificationCardBehavior.current.headerTextScalePercent.coerceIn(
                                    NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT,
                                    NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT
                                ) / 100f
                                Text(
                                    text = "You",
                                    style = MaterialTheme.typography.labelSmall.scaledBy(senderHeaderScale),
                                    color = palette.onPrimaryContainer,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(1.dp))
                            }
                            MessageBubbleBody(
                                message = msg,
                                timestampText = if (showTimestamp) msgTimeText else null,
                                alignEnd = true,
                                textColor = palette.onPrimaryContainer,
                                attachmentCornerRadius = (mainBubbleRadius * 0.7f).coerceAtLeast(0.dp)
                            )
                        }
                    }
                } else {
                    val accent = remember(msg.senderName, palette.isDark, palette.cardSurfaceSubtle, palette.contrastLevel) {
                        val base = senderAccentColor(msg.senderName, palette.isDark)
                        val minRatio = when (palette.contrastLevel) {
                            ThemeContrastOption.STANDARD -> 4.5f
                            ThemeContrastOption.MEDIUM -> 5.6f
                            ThemeContrastOption.HIGH -> 7.0f
                        }
                        ColorMath.ensureContrast(
                            foreground = base,
                            background = palette.cardSurfaceSubtle,
                            minRatio = minRatio,
                            preferLighter = palette.isDark
                        )
                    }
                    val bubbleShape = RoundedCornerShape(
                        topStart = if (isContinuation) contBubbleRadius else tailBubbleRadius,
                        topEnd = mainBubbleRadius,
                        bottomStart = mainBubbleRadius,
                        bottomEnd = mainBubbleRadius
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        val msgRowBehavior = LocalNotificationCardBehavior.current
                        val msgHeaderScale = msgRowBehavior.headerTextScalePercent.coerceIn(
                            NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT,
                            NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT
                        ) / 100f
                        val senderAvatarDp = (
                            18f *
                                (msgRowBehavior.imageScalePercent.coerceIn(NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT, NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT) / 100f) *
                                (msgRowBehavior.appIconScalePercent.coerceIn(NotificationWidgetConfig.MIN_APP_ICON_SCALE_PERCENT, NotificationWidgetConfig.MAX_APP_ICON_SCALE_PERCENT) / 100f)
                            ).coerceIn(14f, 32f).dp
                        if (isGroupConversation) {
                            if (!isContinuation) {
                                if (msg.senderAvatar != null) {
                                    Image(
                                        bitmap = msg.senderAvatar,
                                        contentDescription = msg.senderName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(senderAvatarDp)
                                            .clip(CircleShape)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(senderAvatarDp)
                                            .clip(CircleShape)
                                            .background(accent.copy(alpha = 0.20f))
                                            .border(0.75.dp, accent.copy(alpha = 0.7f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = msg.senderName.take(1).uppercase().ifEmpty { "?" },
                                            style = MaterialTheme.typography.labelSmall.scaledBy(msgHeaderScale),
                                            color = accent,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.width(senderAvatarDp))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                        }

                        Column(
                            modifier = Modifier
                                .clip(bubbleShape)
                                .background(palette.cardSurfaceSubtle)
                                .border(0.75.dp, palette.borderSubtle, bubbleShape)
                                .padding(horizontal = 9.dp, vertical = 6.dp)
                        ) {
                            if (showSenderHeader) {
                                Text(
                                    text = msg.senderName,
                                    style = MaterialTheme.typography.labelSmall.scaledBy(msgHeaderScale),
                                    color = accent,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(1.dp))
                            }
                            MessageBubbleBody(
                                message = msg,
                                timestampText = if (showTimestamp) msgTimeText else null,
                                alignEnd = false,
                                textColor = palette.textPrimary,
                                attachmentCornerRadius = (mainBubbleRadius * 0.7f).coerceAtLeast(0.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageBubbleBody(
    message: NotificationMessageItem,
    timestampText: String?,
    alignEnd: Boolean,
    textColor: Color,
    attachmentCornerRadius: Dp = 8.dp
) {
    val palette = LocalLauncherPalette.current
    val bubbleBehavior = LocalNotificationCardBehavior.current
    val bubbleHeaderScale = bubbleBehavior.headerTextScalePercent.coerceIn(
        NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT,
        NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT
    ) / 100f
    val bubbleBodyScale = bubbleBehavior.bodyTextScalePercent.coerceIn(
        NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT,
        NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT
    ) / 100f
    val chatPhotoScale = (
        (bubbleBehavior.imageScalePercent.coerceIn(NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT, NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT) / 100f) *
            (bubbleBehavior.chatPhotoScalePercent.coerceIn(NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT, NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT) / 100f)
        )
    val attachShape = RoundedCornerShape(attachmentCornerRadius)
    Column(
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start
    ) {
        val attachPreview = message.attachmentPreview
        if (attachPreview != null && attachPreview.width > 0 && attachPreview.height > 0) {
            val attachAspect = (attachPreview.width.toFloat() / attachPreview.height.toFloat()).coerceIn(0.35f, 4.0f)
            BoxWithConstraints {
                val safeBubbleW = if (maxWidth.value.isFinite()) maxWidth else 220.dp
                val baseH = (safeBubbleW / attachAspect).coerceAtMost(128.dp)
                val baseW = (baseH * attachAspect).coerceAtMost(safeBubbleW)
                val desiredW = baseW * chatPhotoScale
                val desiredH = baseH * chatPhotoScale
                val (finalW, finalH, scaleMode) = if (desiredW <= safeBubbleW) {
                    val clampedH = desiredH.coerceIn(32.dp, 240.dp)
                    val clampedW = (clampedH * attachAspect).coerceAtMost(safeBubbleW)
                    Triple(clampedW, clampedH, ContentScale.Fit)
                } else {
                    val clampedH = desiredH.coerceIn(32.dp, 240.dp)
                    Triple(safeBubbleW, clampedH, ContentScale.Crop)
                }
                Image(
                    bitmap = attachPreview,
                    contentDescription = message.attachmentLabel ?: "Attachment",
                    contentScale = scaleMode,
                    modifier = Modifier
                        .width(finalW)
                        .height(finalH)
                        .clip(attachShape)
                )
            }
            if (message.text.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
            }
        } else if (message.attachmentLabel != null) {
            Box(
                modifier = Modifier
                    .clip(attachShape)
                    .background(palette.pillBackground)
                    .border(0.5.dp, palette.primary.copy(alpha = 0.45f), attachShape)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = message.attachmentLabel,
                    style = MaterialTheme.typography.labelSmall.scaledBy(bubbleHeaderScale),
                    color = palette.primary
                )
            }
            if (message.text.isNotEmpty()) {
                Spacer(modifier = Modifier.height(3.dp))
            }
        }

        if (message.text.isNotEmpty()) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodySmall.scaledBy(bubbleBodyScale),
                color = textColor.copy(alpha = 0.94f)
            )
        }

        if (!timestampText.isNullOrEmpty()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = timestampText,
                style = MaterialTheme.typography.labelSmall.scaledBy(bubbleHeaderScale),
                color = textColor.copy(alpha = 0.56f)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MediaProgressSection(
    notificationKey: String,
    progress: MediaProgressInfo,
    onSeek: (Long) -> Unit
) {
    val palette = LocalLauncherPalette.current
    var barWidthPx by remember { mutableFloatStateOf(1f) }
    var optimisticPosMs by remember(
        notificationKey,
        progress.positionMs,
        progress.updateTimeElapsedMs,
        progress.durationMs
    ) {
        mutableStateOf<Long?>(null)
    }
    LaunchedEffect(optimisticPosMs) {
        if (optimisticPosMs != null) {
            delay(1_500L)
            optimisticPosMs = null
        }
    }

    var nowElapsedMs by remember(
        notificationKey,
        progress.positionMs,
        progress.updateTimeElapsedMs,
        progress.durationMs
    ) {
        mutableLongStateOf(SystemClock.elapsedRealtime())
    }

    val isLauncherStarted = LocalIsLauncherStarted.current
    LaunchedEffect(
        isLauncherStarted,
        notificationKey,
        progress.isPlaying,
        progress.positionMs,
        progress.updateTimeElapsedMs,
        progress.durationMs,
        progress.playbackSpeed
    ) {
        nowElapsedMs = SystemClock.elapsedRealtime()
        if (
            isLauncherStarted &&
            progress.isTimeBased &&
            progress.isPlaying &&
            progress.playbackSpeed > 0f &&
            progress.durationMs > 0L
        ) {
            while (true) {
                delay(500L)
                nowElapsedMs = SystemClock.elapsedRealtime()
            }
        }
    }

    val currentPos = optimisticPosMs ?: progress.currentPositionMs(nowElapsedMs)
    val fraction = if (progress.durationMs > 0L) {
        (currentPos.toFloat() / progress.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val isWaving = isLauncherStarted && progress.isPlaying
    val waveAmplitude by animateFloatAsState(
        targetValue = if (isWaving) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "media_wave_amplitude"
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp)
                .onSizeChanged { barWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .then(
                    if (progress.canSeek && progress.durationMs > 0L) {
                        Modifier.pointerInput(notificationKey, progress.durationMs) {
                            detectTapGestures { offset ->
                                val ratio = (offset.x / barWidthPx).coerceIn(0f, 1f)
                                val targetMs = (ratio * progress.durationMs).toLong()
                                optimisticPosMs = targetMs
                                onSeek(targetMs)
                            }
                        }
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.CenterStart
        ) {
            val trackWidth = maxWidth
            LinearWavyProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth(),
                color = palette.primary,
                trackColor = palette.borderSubtle,
                amplitude = { _ -> waveAmplitude },
                wavelength = 24.dp,
                waveSpeed = if (isWaving) 24.dp else 0.dp
            )

            if (progress.canSeek) {
                val thumbSize = 10.dp
                val thumbOffsetX = ((trackWidth - thumbSize) * fraction).coerceAtLeast(0.dp)
                Box(
                    modifier = Modifier
                        .offset(x = thumbOffsetX)
                        .size(thumbSize)
                        .clip(CircleShape)
                        .background(palette.primary)
                )
            }
        }

        if (progress.isTimeBased) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatMediaTime(currentPos),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
                Text(
                    text = formatMediaTime(progress.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
            }
        }
    }
}

private fun formatMediaTime(millis: Long): String {
    val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.getDefault(), "%d:%02d", minutes, seconds)
    }
}

/**
 * Maps common media player notification action labels to crisp Material vector icons.
 * Returns Pair(drawableRes, isPrimaryPlayPause) or null if the action is a custom app action.
 */
private fun resolveMediaActionIcon(
    title: String,
    isPlaying: Boolean?
): Pair<Int, Boolean>? {
    val norm = title.trim().lowercase(Locale.ROOT)
    if (norm.isEmpty()) return null

    return when {
        // Play/Pause combined toggle
        norm.contains("play") && norm.contains("pause") -> {
            val icon = if (isPlaying == true) R.drawable.ic_media_pause else R.drawable.ic_media_play
            icon to true
        }
        // Rewind / Replay / Seek backward (checked before "play" so "replay" maps here)
        norm.contains("rewind") ||
            norm.contains("replay") ||
            norm.contains("seek back") ||
            norm.contains("backward") ||
            norm.contains("back 10") ||
            norm.contains("back 15") ||
            norm.contains("back 30") ||
            norm.contains("-10") ||
            norm.contains("-15") ||
            norm.contains("-30") -> R.drawable.ic_media_rewind to false
        // Fast forward / Seek forward
        norm.contains("fast forward") ||
            norm.contains("fast-forward") ||
            norm.contains("seek forward") ||
            norm.contains("forward") ||
            norm.contains("+10") ||
            norm.contains("+15") ||
            norm.contains("+30") -> R.drawable.ic_media_forward to false
        // Skip previous / next
        norm.contains("previous") || norm == "prev" || norm.startsWith("prev ") || norm == "back" ->
            R.drawable.ic_media_previous to false
        norm.contains("next") || norm == "skip" ->
            R.drawable.ic_media_next to false
        // Pause / Play / Stop
        norm.contains("pause") || norm.contains("suspend") ->
            R.drawable.ic_media_pause to true
        (norm == "play" || norm.startsWith("play ") || norm.contains("resume")) && !norm.contains("playlist") ->
            R.drawable.ic_media_play to true
        norm == "stop" || norm.startsWith("stop ") ->
            R.drawable.ic_media_stop to false
        // Shuffle / Repeat / Favorite / Close
        norm.contains("shuffle") -> R.drawable.ic_media_shuffle to false
        norm.contains("repeat") || norm.contains("loop") -> R.drawable.ic_media_repeat to false
        norm.contains("like") && !norm.contains("dislike") ||
            norm.contains("favorite") ||
            norm.contains("favourite") ||
            norm.contains("love") ||
            norm.contains("heart") -> R.drawable.ic_media_favorite to false
        norm == "close" || norm == "dismiss" || norm == "cancel" || norm == "exit" ->
            R.drawable.ic_close to false
        else -> null
    }
}

@Composable
private fun LiveChronometerBadge(
    chronometer: NotificationChronometerInfo,
    badgeShape: RoundedCornerShape,
    textStyle: TextStyle = MaterialTheme.typography.labelSmall
) {
    val palette = LocalLauncherPalette.current
    val isLauncherStarted = LocalIsLauncherStarted.current
    var nowMillis by remember(chronometer.baseWhenMillis, chronometer.isCountDown) {
        mutableLongStateOf(System.currentTimeMillis())
    }

    LaunchedEffect(isLauncherStarted, chronometer.baseWhenMillis, chronometer.isCountDown) {
        nowMillis = System.currentTimeMillis()
        if (!isLauncherStarted) return@LaunchedEffect
        while (true) {
            delay(1_000L)
            nowMillis = System.currentTimeMillis()
            if (chronometer.isCountDown && nowMillis >= chronometer.baseWhenMillis) {
                break
            }
        }
    }

    val displayMillis = if (chronometer.isCountDown) {
        (chronometer.baseWhenMillis - nowMillis).coerceAtLeast(0L)
    } else {
        (nowMillis - chronometer.baseWhenMillis).coerceAtLeast(0L)
    }
    val formatted = formatMediaTime(displayMillis)
    val bgColor = if (chronometer.isCountDown) palette.warningContainer else palette.primaryContainer
    val fgColor = if (chronometer.isCountDown) palette.warning else palette.onPrimaryContainer

    Box(
        modifier = Modifier
            .clip(badgeShape)
            .background(bgColor)
            .padding(horizontal = 6.dp, vertical = 1.dp)
    ) {
        Text(
            text = formatted,
            style = textStyle,
            fontWeight = FontWeight.SemiBold,
            color = fgColor
        )
    }
}

@Composable
private fun CallStyleActionsRow(
    callInfo: NotificationCallInfo,
    actionShape: RoundedCornerShape,
    actionScale: Float = 1f,
    onTriggerPendingIntent: (String, android.app.PendingIntent) -> Unit
) {
    val callPadH = (10f * actionScale).coerceIn(6f, 16f).dp
    val callPadV = (7f * actionScale).coerceIn(4f, 12f).dp
    val callIconDp = (15f * actionScale).coerceIn(11f, 22f).dp
    val callGapDp = (5f * actionScale).coerceIn(3f, 8f).dp
    val palette = LocalLauncherPalette.current
    val callTextStyle = MaterialTheme.typography.labelMedium.scaledBy(actionScale)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        callInfo.declineIntent?.let { pi ->
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(actionShape)
                    .background(Color(0xFFDC2626))
                    .clickable { onTriggerPendingIntent("Decline", pi) }
                    .padding(horizontal = callPadH, vertical = callPadV),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = "Decline",
                    tint = Color.White,
                    modifier = Modifier.size(callIconDp)
                )
                Spacer(modifier = Modifier.width(callGapDp))
                Text(
                    text = "Decline",
                    style = callTextStyle,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }
        }
        callInfo.hangUpIntent?.let { pi ->
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(actionShape)
                    .background(Color(0xFFDC2626))
                    .clickable { onTriggerPendingIntent("Hang up", pi) }
                    .padding(horizontal = callPadH, vertical = callPadV),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = "Hang up",
                    tint = Color.White,
                    modifier = Modifier.size(callIconDp)
                )
                Spacer(modifier = Modifier.width(callGapDp))
                Text(
                    text = "Hang up",
                    style = callTextStyle,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }
        }
        callInfo.answerIntent?.let { pi ->
            val label = if (callInfo.isVideo) "Answer video" else "Answer"
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(actionShape)
                    .background(palette.success)
                    .clickable { onTriggerPendingIntent(label, pi) }
                    .padding(horizontal = callPadH, vertical = callPadV),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_call),
                    contentDescription = label,
                    tint = palette.onSuccess,
                    modifier = Modifier.size(callIconDp)
                )
                Spacer(modifier = Modifier.width(callGapDp))
                Text(
                    text = label,
                    style = callTextStyle,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.onSuccess
                )
            }
        }
    }
}
