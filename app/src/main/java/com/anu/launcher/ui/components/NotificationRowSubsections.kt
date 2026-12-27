package com.anu.launcher.ui.components
import com.anu.launcher.runQuietly

import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationActionItem
import com.anu.launcher.service.NotificationProgressInfo
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherTransitions
import com.anu.launcher.model.AppProfileType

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
internal fun NotificationRowHeader(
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
                    .clip(rememberLauncherIconShape())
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

        val badgeShape = remember(cardCornerRadius) {
            RoundedCornerShape((cardCornerRadius * 0.75f).coerceAtLeast(0.dp))
        }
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
                    color = palette.onWarningContainer,
                    maxLines = 1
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
internal fun NotificationRowBody(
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
        val picShape = remember(cardCornerRadius) {
            RoundedCornerShape((cardCornerRadius * 0.72f).coerceAtLeast(0.dp))
        }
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
internal fun NotificationRowActions(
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
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun NotificationInlineDirectReply(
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
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
    }

    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(replyAction) {
        runQuietly { focusRequester.requestFocus() }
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
internal fun NotificationProgressSection(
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
        val transitions = LocalLauncherTransitions.current
        val animatedFraction by animateFloatAsState(
            targetValue = progress.fraction,
            animationSpec = transitions.effectsSpec(0.75f),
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
internal fun NotificationDismissIconButton(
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
internal fun NotificationSnoozeIconButton(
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
