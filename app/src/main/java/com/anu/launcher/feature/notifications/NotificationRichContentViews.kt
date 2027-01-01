package com.anu.launcher.feature.notifications
import com.anu.launcher.core.ui.LocalIsCurrentHomePage
import com.anu.launcher.core.ui.LocalIsHomeVisible
import com.anu.launcher.core.ui.LocalIsLauncherStarted

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anu.launcher.core.SharedMainHandler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.anu.launcher.core.ui.R
import com.anu.launcher.data.CalendarRepository
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.ThemeContrastOption
import com.anu.launcher.service.MediaProgressInfo
import com.anu.launcher.service.NotificationCallInfo
import com.anu.launcher.service.NotificationChronometerInfo
import com.anu.launcher.service.NotificationMessageItem
import com.anu.launcher.ui.theme.ColorMath
import com.anu.launcher.ui.theme.LauncherPalette
import com.anu.launcher.ui.theme.LocalIs24HourFormat
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherTransitions
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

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
        palette.dialogSurface.copy(alpha = 1f)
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
internal fun NotificationRemoteViewsHost(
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
    val clipShape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }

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
    val idx = (senderName.lowercase(Locale.ROOT).hashCode() and 0x7fffffff) % accents.size
    return accents[idx]
}

@Composable
internal fun MessagingConversationSection(
    notificationKey: String,
    conversationTitle: String,
    isGroupConversation: Boolean,
    messages: List<NotificationMessageItem>,
    bubbleCornerRadius: Dp = 14.dp
) {
    val palette = LocalLauncherPalette.current
    val behavior = LocalNotificationWidgetBehavior.current
    val mainBubbleRadius = bubbleCornerRadius.coerceIn(0.dp, 22.dp)
    val contBubbleRadius = (mainBubbleRadius * 0.5f).coerceAtLeast(0.dp)
    val tailBubbleRadius = (mainBubbleRadius * 0.33f).coerceAtLeast(0.dp)
    val attachmentCornerRadius = (mainBubbleRadius * 0.7f).coerceAtLeast(0.dp)
    val headerScale = behavior.headerTextScalePercent.coerceIn(
        NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT,
        NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT
    ) / 100f
    val senderAvatarDp = (
        18f *
            (behavior.imageScalePercent.coerceIn(NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT, NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT) / 100f) *
            (behavior.appIconScalePercent.coerceIn(NotificationWidgetConfig.MIN_APP_ICON_SCALE_PERCENT, NotificationWidgetConfig.MAX_APP_ICON_SCALE_PERCENT) / 100f)
        ).coerceIn(14f, 32f).dp

    val expanded = NotificationUiRuntimeStore.isConversationExpanded(notificationKey)
    val hiddenCount = (messages.size - COLLAPSED_MESSAGE_LIMIT).coerceAtLeast(0)
    val visibleMessages = if (expanded || hiddenCount == 0) {
        messages
    } else {
        messages.takeLast(COLLAPSED_MESSAGE_LIMIT)
    }

    val is24Hour = LocalIs24HourFormat.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (hiddenCount > 0) {
            val toggleChipShape = remember(mainBubbleRadius) { RoundedCornerShape(mainBubbleRadius) }
            ConversationExpandToggleChip(
                notificationKey = notificationKey,
                expanded = expanded,
                hiddenCount = hiddenCount,
                shape = toggleChipShape,
                headerScale = headerScale,
                palette = palette
            )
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
                val timestampText = if (msgTimeText.isNotEmpty() && (isLastInRun || msgTimeText != nextTimeText)) {
                    msgTimeText
                } else {
                    null
                }

                val showSenderHeader = !isContinuation && when {
                    msg.isFromSelf -> true
                    isGroupConversation -> msg.senderName.isNotEmpty()
                    else -> msg.senderName.isNotEmpty() &&
                        !msg.senderName.equals(conversationTitle, ignoreCase = true)
                }

                ConversationMessageBubbleRow(
                    msg = msg,
                    isGroupConversation = isGroupConversation,
                    showSenderHeader = showSenderHeader,
                    isContinuation = isContinuation,
                    timestampText = timestampText,
                    mainBubbleRadius = mainBubbleRadius,
                    contBubbleRadius = contBubbleRadius,
                    tailBubbleRadius = tailBubbleRadius,
                    attachmentCornerRadius = attachmentCornerRadius,
                    headerScale = headerScale,
                    senderAvatarDp = senderAvatarDp,
                    palette = palette
                )
            }
        }
    }
}

@Composable
private fun ConversationExpandToggleChip(
    notificationKey: String,
    expanded: Boolean,
    hiddenCount: Int,
    shape: RoundedCornerShape,
    headerScale: Float,
    palette: LauncherPalette
) {
    Box(
        modifier = Modifier
            .clip(shape)
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.primary.copy(alpha = 0.45f), shape)
            .clickable { NotificationUiRuntimeStore.setConversationExpanded(notificationKey, !expanded) }
            .padding(horizontal = 10.dp, vertical = 3.dp)
    ) {
        Text(
            text = if (expanded) {
                "Show fewer messages"
            } else {
                "Show $hiddenCount earlier message${if (hiddenCount == 1) "" else "s"}"
            },
            style = MaterialTheme.typography.labelSmall.scaledBy(headerScale),
            color = palette.primary
        )
    }
}

@Composable
private fun ConversationMessageBubbleRow(
    msg: NotificationMessageItem,
    isGroupConversation: Boolean,
    showSenderHeader: Boolean,
    isContinuation: Boolean,
    timestampText: String?,
    mainBubbleRadius: Dp,
    contBubbleRadius: Dp,
    tailBubbleRadius: Dp,
    attachmentCornerRadius: Dp,
    headerScale: Float,
    senderAvatarDp: Dp,
    palette: LauncherPalette
) {
    val isSelf = msg.isFromSelf
    val incomingAccent = if (isSelf) {
        palette.onPrimaryContainer
    } else {
        val effectiveBubbleBg = remember(palette.cardSurfaceSubtle, palette.dialogSurface) {
            ColorMath.compositeOver(palette.cardSurfaceSubtle, palette.dialogSurface.copy(alpha = 1f))
        }
        val bubbleIsDark = remember(effectiveBubbleBg) { ColorMath.wcagLuminance(effectiveBubbleBg) < 0.42f }
        remember(msg.senderName, bubbleIsDark, effectiveBubbleBg, palette.contrastLevel) {
            val minRatio = when (palette.contrastLevel) {
                ThemeContrastOption.STANDARD -> 4.5f
                ThemeContrastOption.MEDIUM -> 5.6f
                ThemeContrastOption.HIGH -> 7.0f
            }
            ColorMath.ensureContrast(senderAccentColor(msg.senderName, bubbleIsDark), effectiveBubbleBg, minRatio, bubbleIsDark)
        }
    }
    val bubbleShape = remember(isSelf, mainBubbleRadius, contBubbleRadius, tailBubbleRadius, isContinuation) {
        if (isSelf) {
            RoundedCornerShape(mainBubbleRadius, if (isContinuation) contBubbleRadius else mainBubbleRadius, tailBubbleRadius, mainBubbleRadius)
        } else {
            RoundedCornerShape(if (isContinuation) contBubbleRadius else tailBubbleRadius, mainBubbleRadius, mainBubbleRadius, mainBubbleRadius)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (isSelf) 24.dp else 0.dp, end = if (isSelf) 0.dp else 14.dp),
        horizontalArrangement = if (isSelf) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (!isSelf && isGroupConversation) {
            GroupMessageSenderAvatar(msg, isContinuation, senderAvatarDp, incomingAccent, headerScale)
            Spacer(modifier = Modifier.width(6.dp))
        }
        Column(
            modifier = Modifier
                .clip(bubbleShape)
                .background(if (isSelf) palette.outgoingBubbleSurface else palette.cardSurfaceSubtle)
                .border(0.75.dp, if (isSelf) palette.outgoingBubbleBorder else palette.borderSubtle, bubbleShape)
                .padding(horizontal = 9.dp, vertical = 6.dp),
            horizontalAlignment = if (isSelf) Alignment.End else Alignment.Start
        ) {
            if (showSenderHeader) {
                Text(
                    text = if (isSelf) "You" else msg.senderName,
                    style = MaterialTheme.typography.labelSmall.scaledBy(headerScale),
                    color = incomingAccent,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(1.dp))
            }
            MessageBubbleBody(
                message = msg,
                timestampText = timestampText,
                alignEnd = isSelf,
                textColor = if (isSelf) palette.onPrimaryContainer else palette.textPrimary,
                attachmentCornerRadius = attachmentCornerRadius
            )
        }
    }
}

@Composable
private fun GroupMessageSenderAvatar(
    msg: NotificationMessageItem,
    isContinuation: Boolean,
    senderAvatarDp: Dp,
    accent: Color,
    headerScale: Float
) {
    if (isContinuation) {
        Spacer(modifier = Modifier.width(senderAvatarDp))
        return
    }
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
                style = MaterialTheme.typography.labelSmall.scaledBy(headerScale),
                color = accent,
                fontWeight = FontWeight.SemiBold
            )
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
    val bubbleBehavior = LocalNotificationWidgetBehavior.current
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
    val attachShape = remember(attachmentCornerRadius) { RoundedCornerShape(attachmentCornerRadius) }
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
                color = textColor
            )
        }

        if (!timestampText.isNullOrEmpty()) {
            Spacer(modifier = Modifier.height(2.dp))
            val timestampColor = remember(textColor, alignEnd, palette.outgoingBubbleSurface, palette.cardSurfaceElevated) {
                val bubbleBackdrop = (if (alignEnd) palette.outgoingBubbleSurface else palette.cardSurfaceElevated).copy(alpha = 1f)
                ColorMath.mixOklab(textColor.copy(alpha = 1f), bubbleBackdrop, 0.30f)
                    .copy(alpha = textColor.alpha)
            }
            Text(
                text = timestampText,
                style = MaterialTheme.typography.labelSmall.scaledBy(bubbleHeaderScale),
                color = timestampColor
            )
        }
    }
}

/**
 * Single process-shared, reference-counted 1Hz clock for all visible live media progress bars
 * and notification chronometers. Posts zero callbacks when no live item is visible on screen.
 */
private object SharedLiveSecondClock {
    private val lock = Any()
    private var subscriberCount = 0
    private val _elapsedRealtimeMs = MutableStateFlow(SystemClock.elapsedRealtime())
    val elapsedRealtimeMs: StateFlow<Long> = _elapsedRealtimeMs.asStateFlow()

    private val tickRunnable = object : Runnable {
        override fun run() {
            val now = SystemClock.elapsedRealtime()
            _elapsedRealtimeMs.value = now
            synchronized(lock) {
                if (subscriberCount > 0) {
                    val delayMs = (1_000L - (now % 1_000L)).coerceIn(200L, 1_000L)
                    SharedMainHandler.postDelayed(this, delayMs)
                }
            }
        }
    }

    fun acquire(): () -> Unit {
        synchronized(lock) {
            subscriberCount++
            if (subscriberCount == 1) {
                val now = SystemClock.elapsedRealtime()
                _elapsedRealtimeMs.value = now
                SharedMainHandler.removeCallbacks(tickRunnable)
                val delayMs = (1_000L - (now % 1_000L)).coerceIn(200L, 1_000L)
                SharedMainHandler.postDelayed(tickRunnable, delayMs)
            }
        }
        val released = AtomicBoolean(false)
        return {
            if (released.compareAndSet(false, true)) {
                synchronized(lock) {
                    subscriberCount = (subscriberCount - 1).coerceAtLeast(0)
                    if (subscriberCount == 0) {
                        SharedMainHandler.removeCallbacks(tickRunnable)
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberSharedSecondClock(active: Boolean): State<Long> {
    val clockState = SharedLiveSecondClock.elapsedRealtimeMs.collectAsStateWithLifecycle()
    DisposableEffect(active) {
        if (!active) return@DisposableEffect onDispose {}
        val release = SharedLiveSecondClock.acquire()
        onDispose { release() }
    }
    return clockState
}

@Composable
private fun rememberMediaPlaybackClock(
    isMediaActive: Boolean,
    notificationKey: String,
    progress: MediaProgressInfo
): State<Long> {
    val nowElapsedState = remember(
        notificationKey,
        progress.positionMs,
        progress.updateTimeElapsedMs,
        progress.durationMs
    ) {
        mutableLongStateOf(SystemClock.elapsedRealtime())
    }
    val canAdvance = isMediaActive &&
        progress.isTimeBased &&
        progress.isPlaying &&
        progress.playbackSpeed > 0f &&
        progress.durationMs > 0L &&
        progress.currentPositionMs(nowElapsedState.longValue) < progress.durationMs
    val sharedTick by rememberSharedSecondClock(active = canAdvance)
    LaunchedEffect(
        isMediaActive,
        canAdvance,
        sharedTick,
        notificationKey,
        progress.isPlaying,
        progress.positionMs,
        progress.updateTimeElapsedMs,
        progress.durationMs,
        progress.playbackSpeed
    ) {
        nowElapsedState.longValue = SystemClock.elapsedRealtime()
    }
    return nowElapsedState
}

@Composable
private fun MediaElapsedTimeText(
    currentPositionMs: () -> Long,
    color: Color
) {
    Text(
        text = formatMediaTime(currentPositionMs()),
        style = MaterialTheme.typography.labelSmall,
        color = color
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun MediaProgressSection(
    notificationKey: String,
    progress: MediaProgressInfo,
    onSeek: (Long) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val trackWidthPxState = remember { mutableIntStateOf(0) }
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

    val isLauncherStarted = LocalIsLauncherStarted.current
    val isCurrentHomePage = LocalIsCurrentHomePage.current
    val isHomeVisible = LocalIsHomeVisible.current
    val isMediaActive = isLauncherStarted && isCurrentHomePage && isHomeVisible
    val nowElapsedState = rememberMediaPlaybackClock(
        isMediaActive = isMediaActive,
        notificationKey = notificationKey,
        progress = progress
    )

    val currentPositionMs: () -> Long = {
        optimisticPosMs ?: progress.currentPositionMs(nowElapsedState.value)
    }
    val currentFraction: () -> Float = {
        if (progress.durationMs > 0L) {
            (currentPositionMs().toFloat() / progress.durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
    }

    val transitions = LocalLauncherTransitions.current
    val isWaving = isMediaActive && progress.isPlaying
    val waveAmplitudeState = animateFloatAsState(
        targetValue = if (isWaving) 1f else 0f,
        animationSpec = transitions.effectsSpec(0.75f),
        label = "media_wave_amplitude"
    )

    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp)
                .semantics {
                    progressBarRangeInfo = ProgressBarRangeInfo(currentFraction(), 0f..1f)
                    if (progress.canSeek && progress.durationMs > 0L) {
                        setProgress { target ->
                            val targetMs = (target.coerceIn(0f, 1f) * progress.durationMs).toLong()
                            optimisticPosMs = targetMs
                            onSeek(targetMs)
                            true
                        }
                    }
                }
                .onSizeChanged { trackWidthPxState.intValue = it.width }
                .then(
                    if (progress.canSeek && progress.durationMs > 0L) {
                        Modifier.pointerInput(notificationKey, progress.durationMs, isRtl) {
                            detectTapGestures { offset ->
                                val widthPx = trackWidthPxState.intValue.toFloat().coerceAtLeast(1f)
                                val rawRatio = (offset.x / widthPx).coerceIn(0f, 1f)
                                val ratio = if (isRtl) 1f - rawRatio else rawRatio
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
            LinearWavyProgressIndicator(
                progress = currentFraction,
                modifier = Modifier.fillMaxWidth(),
                color = palette.primary,
                trackColor = palette.borderSubtle,
                amplitude = { _ -> waveAmplitudeState.value },
                wavelength = 24.dp,
                waveSpeed = if (isWaving) 24.dp else 0.dp
            )

            if (progress.canSeek) {
                val thumbSize = 10.dp
                Box(
                    modifier = Modifier
                        .offset {
                            val thumbPx = thumbSize.roundToPx()
                            val availablePx = (trackWidthPxState.intValue - thumbPx).coerceAtLeast(0)
                            IntOffset(x = (availablePx * currentFraction()).roundToInt(), y = 0)
                        }
                        .size(thumbSize)
                        .clip(CircleShape)
                        .background(palette.primary)
                )
            }
        }

        if (progress.isTimeBased) {
            val durationText = remember(progress.durationMs) {
                formatMediaTime(progress.durationMs)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MediaElapsedTimeText(
                    currentPositionMs = currentPositionMs,
                    color = palette.textMuted
                )
                Text(
                    text = durationText,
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
internal fun resolveMediaActionIcon(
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
internal fun LiveChronometerBadge(
    chronometer: NotificationChronometerInfo,
    badgeShape: RoundedCornerShape,
    textStyle: TextStyle = MaterialTheme.typography.labelSmall
) {
    val palette = LocalLauncherPalette.current
    val bgColor = if (chronometer.isCountDown) palette.warningContainer else palette.primaryContainer
    val fgColor = if (chronometer.isCountDown) palette.onWarningContainer else palette.onPrimaryContainer

    Box(
        modifier = Modifier
            .clip(badgeShape)
            .background(bgColor)
            .padding(horizontal = 6.dp, vertical = 1.dp)
    ) {
        LiveChronometerText(
            chronometer = chronometer,
            textStyle = textStyle,
            color = fgColor
        )
    }
}

@Composable
private fun LiveChronometerText(
    chronometer: NotificationChronometerInfo,
    textStyle: TextStyle,
    color: Color
) {
    val isLauncherStarted = LocalIsLauncherStarted.current
    val isCurrentHomePage = LocalIsCurrentHomePage.current
    val isHomeVisible = LocalIsHomeVisible.current
    val isChronoActive = isLauncherStarted && isCurrentHomePage && isHomeVisible
    var nowMillis by remember(chronometer.baseWhenMillis, chronometer.isCountDown) {
        mutableLongStateOf(System.currentTimeMillis())
    }
    val shouldTick = isChronoActive && !(chronometer.isCountDown && nowMillis >= chronometer.baseWhenMillis)
    val sharedTick by rememberSharedSecondClock(active = shouldTick)

    LaunchedEffect(isChronoActive, sharedTick, chronometer.baseWhenMillis, chronometer.isCountDown) {
        nowMillis = System.currentTimeMillis()
    }

    val displayMillis = if (chronometer.isCountDown) {
        (chronometer.baseWhenMillis - nowMillis).coerceAtLeast(0L)
    } else {
        (nowMillis - chronometer.baseWhenMillis).coerceAtLeast(0L)
    }
    Text(
        text = formatMediaTime(displayMillis),
        style = textStyle,
        fontWeight = FontWeight.SemiBold,
        color = color
    )
}

@Composable
internal fun CallStyleActionsRow(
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
        val dangerCallBg = palette.dangerContainer.copy(alpha = 1f)
        callInfo.declineIntent?.let { pi ->
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(actionShape)
                    .background(dangerCallBg)
                    .clickable { onTriggerPendingIntent("Decline", pi) }
                    .padding(horizontal = callPadH, vertical = callPadV),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = "Decline",
                    tint = palette.onDangerContainer,
                    modifier = Modifier.size(callIconDp)
                )
                Spacer(modifier = Modifier.width(callGapDp))
                Text(
                    text = "Decline",
                    style = callTextStyle,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.onDangerContainer
                )
            }
        }
        callInfo.hangUpIntent?.let { pi ->
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(actionShape)
                    .background(dangerCallBg)
                    .clickable { onTriggerPendingIntent("Hang up", pi) }
                    .padding(horizontal = callPadH, vertical = callPadV),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = "Hang up",
                    tint = palette.onDangerContainer,
                    modifier = Modifier.size(callIconDp)
                )
                Spacer(modifier = Modifier.width(callGapDp))
                Text(
                    text = "Hang up",
                    style = callTextStyle,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.onDangerContainer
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
