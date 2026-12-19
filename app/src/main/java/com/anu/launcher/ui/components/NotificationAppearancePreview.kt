package com.anu.launcher.ui.components

import android.app.PendingIntent
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationActionItem
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.service.NotificationMessageItem
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.frostedGlassSurface
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import com.anu.launcher.data.resetNotificationElementImageSizes
import com.anu.launcher.data.resetNotificationElementTextSizes
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private enum class NotificationPreviewMode(val label: String) {
    RICH("Rich"),
    CHAT("Chat"),
    BOTH("Both"),
    LIVE("Live")
}

private data class NotificationPreviewBitmaps(
    val newsAppIcon: ImageBitmap,
    val chatAppIcon: ImageBitmap,
    val thumb: ImageBitmap,
    val bigPicture: ImageBitmap,
    val conversationAvatar: ImageBitmap,
    val senderAvatar: ImageBitmap,
    val chatPhoto: ImageBitmap,
    val replyActionIcon: ImageBitmap,
    val checkActionIcon: ImageBitmap
)

@Volatile
private var cachedNotificationPreviewBitmaps: NotificationPreviewBitmaps? = null

private fun getOrBuildPreviewBitmaps(): NotificationPreviewBitmaps {
    cachedNotificationPreviewBitmaps?.let { return it }
    return buildPreviewBitmaps().also { cachedNotificationPreviewBitmaps = it }
}

private fun buildPreviewBitmaps(): NotificationPreviewBitmaps {
    fun makeAppIcon(topColor: Int, bottomColor: Int, drawAccent: (Canvas, Paint) -> Unit): ImageBitmap {
        val bmp = Bitmap.createBitmap(72, 72, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 72f, 72f, topColor, bottomColor, Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(RectF(0f, 0f, 72f, 72f), 18f, 18f, bgPaint)
        val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
        drawAccent(canvas, fgPaint)
        return bmp.asImageBitmap()
    }

    fun makeScenicBitmap(
        width: Int,
        height: Int,
        skyTop: Int,
        skyBottom: Int,
        sunColor: Int,
        hillBack: Int,
        hillFront: Int
    ): ImageBitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val w = width.toFloat()
        val h = height.toFloat()

        val skyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, h, skyTop, skyBottom, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w, h, skyPaint)

        val sunPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = sunColor }
        canvas.drawCircle(w * 0.72f, h * 0.34f, minOf(w, h) * 0.16f, sunPaint)

        val backPath = Path().apply {
            moveTo(0f, h * 0.72f)
            lineTo(w * 0.28f, h * 0.44f)
            lineTo(w * 0.56f, h * 0.66f)
            lineTo(w * 0.82f, h * 0.48f)
            lineTo(w, h * 0.64f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        canvas.drawPath(backPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = hillBack })

        val frontPath = Path().apply {
            moveTo(0f, h * 0.82f)
            lineTo(w * 0.36f, h * 0.62f)
            lineTo(w * 0.68f, h * 0.78f)
            lineTo(w, h * 0.66f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        canvas.drawPath(frontPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = hillFront })
        return bmp.asImageBitmap()
    }

    fun makeAvatarBitmap(topColor: Int, bottomColor: Int, ringColor: Int): ImageBitmap {
        val bmp = Bitmap.createBitmap(80, 80, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 80f, 80f, topColor, bottomColor, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, 80f, 80f, bgPaint)
        val silhouettePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ringColor }
        canvas.drawCircle(40f, 30f, 13f, silhouettePaint)
        canvas.drawOval(RectF(17f, 47f, 63f, 86f), silhouettePaint)
        return bmp.asImageBitmap()
    }

    val newsAppIcon = makeAppIcon(0xFF3B82F6.toInt(), 0xFF1D4ED8.toInt()) { canvas, paint ->
        canvas.drawRoundRect(RectF(16f, 18f, 56f, 28f), 4f, 4f, paint)
        paint.alpha = 210
        canvas.drawRoundRect(RectF(16f, 34f, 46f, 42f), 4f, 4f, paint)
        canvas.drawRoundRect(RectF(16f, 48f, 52f, 56f), 4f, 4f, paint)
    }

    val chatAppIcon = makeAppIcon(0xFF10B981.toInt(), 0xFF047857.toInt()) { canvas, paint ->
        canvas.drawRoundRect(RectF(15f, 18f, 57f, 48f), 12f, 12f, paint)
        val tail = Path().apply {
            moveTo(22f, 44f)
            lineTo(17f, 56f)
            lineTo(32f, 46f)
            close()
        }
        canvas.drawPath(tail, paint)
    }

    val thumb = makeScenicBitmap(
        width = 128,
        height = 128,
        skyTop = 0xFFFB7185.toInt(),
        skyBottom = 0xFFF59E0B.toInt(),
        sunColor = 0xFFFEF3C7.toInt(),
        hillBack = 0xFF7C2D12.toInt(),
        hillFront = 0xFF431407.toInt()
    )

    val bigPicture = makeScenicBitmap(
        width = 360,
        height = 180,
        skyTop = 0xFF1E3A8A.toInt(),
        skyBottom = 0xFFF97316.toInt(),
        sunColor = 0xFFFDE68A.toInt(),
        hillBack = 0xFF312E81.toInt(),
        hillFront = 0xFF0F172A.toInt()
    )

    val chatPhoto = makeScenicBitmap(
        width = 280,
        height = 160,
        skyTop = 0xFF0EA5E9.toInt(),
        skyBottom = 0xFFBAE6FD.toInt(),
        sunColor = 0xFFFEF08A.toInt(),
        hillBack = 0xFF0D9488.toInt(),
        hillFront = 0xFF134E4A.toInt()
    )

    val conversationAvatar = makeAvatarBitmap(
        topColor = 0xFF6366F1.toInt(),
        bottomColor = 0xFF8B5CF6.toInt(),
        ringColor = 0xFFE0E7FF.toInt()
    )

    val senderAvatar = makeAvatarBitmap(
        topColor = 0xFF14B8A6.toInt(),
        bottomColor = 0xFF0F766E.toInt(),
        ringColor = 0xFFCCFBF1.toInt()
    )

    fun makeMonoGlyphIcon(drawGlyph: (Canvas, Paint) -> Unit): ImageBitmap {
        val bmp = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 5f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        drawGlyph(canvas, paint)
        return bmp.asImageBitmap()
    }

    val replyActionIcon = makeMonoGlyphIcon { canvas, paint ->
        val p = Path().apply {
            moveTo(20f, 12f)
            lineTo(10f, 22f)
            lineTo(20f, 32f)
        }
        canvas.drawPath(p, paint)
        val arc = Path().apply {
            moveTo(11f, 22f)
            lineTo(29f, 22f)
            quadTo(38f, 22f, 38f, 34f)
        }
        canvas.drawPath(arc, paint)
    }

    val checkActionIcon = makeMonoGlyphIcon { canvas, paint ->
        val p = Path().apply {
            moveTo(10f, 25f)
            lineTo(20f, 35f)
            lineTo(38f, 15f)
        }
        canvas.drawPath(p, paint)
    }

    return NotificationPreviewBitmaps(
        newsAppIcon = newsAppIcon,
        chatAppIcon = chatAppIcon,
        thumb = thumb,
        bigPicture = bigPicture,
        conversationAvatar = conversationAvatar,
        senderAvatar = senderAvatar,
        chatPhoto = chatPhoto,
        replyActionIcon = replyActionIcon,
        checkActionIcon = checkActionIcon
    )
}

@Composable
internal fun NotificationAppearanceLivePreviewCard(
    settings: LauncherSettings,
    showPinStudioButton: Boolean,
    onOpenPreviewStudio: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val baseDensity = LocalDensity.current
    val liveNotifications by NotificationHub.notifications.collectAsStateWithLifecycle()
    val hasLive = liveNotifications.isNotEmpty()
    var previewMode by remember { mutableStateOf(NotificationPreviewMode.RICH) }
    val effectiveMode = if (previewMode == NotificationPreviewMode.LIVE && !hasLive) {
        NotificationPreviewMode.RICH
    } else {
        previewMode
    }

    var previewResetTick by remember { mutableIntStateOf(0) }
    var feedbackLabel by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(feedbackLabel) {
        if (feedbackLabel != null) {
            delay(2_200L)
            feedbackLabel = null
        }
    }

    val context = LocalContext.current
    val previewDummyIntent = remember(context) {
        PendingIntent.getBroadcast(
            context.applicationContext,
            99137,
            Intent("com.anu.launcher.PREVIEW_NOOP").setPackage(context.packageName),
            PendingIntent.FLAG_IMMUTABLE
        )
    }
    val bitmaps = remember { getOrBuildPreviewBitmaps() }
    val previewBaseTime = remember { System.currentTimeMillis() }

    val richSample = remember(bitmaps, previewBaseTime, previewDummyIntent) {
        ActiveNotificationItem(
            key = "__preview_rich__",
            packageName = "com.preview.brief",
            appName = "Daily Brief",
            subText = "Featured",
            title = "Evening Forecast & Sunset",
            text = "Clear skies expected tonight with golden hour starting around 6:15 PM.",
            postTime = previewBaseTime - 2 * 60_000L,
            isClearable = true,
            isOngoing = false,
            isMedia = false,
            appIcon = bitmaps.newsAppIcon,
            largeIcon = bitmaps.thumb,
            contentIntent = null,
            actions = listOf(
                NotificationActionItem(
                    title = "Save",
                    actionIntent = previewDummyIntent,
                    icon = bitmaps.checkActionIcon,
                    isIconMonochrome = true,
                    remoteInputs = emptyList(),
                    replyPlaceholder = null,
                    replyChoices = emptyList()
                ),
                NotificationActionItem(
                    title = "Share",
                    actionIntent = previewDummyIntent,
                    icon = null,
                    isIconMonochrome = true,
                    remoteInputs = emptyList(),
                    replyPlaceholder = null,
                    replyChoices = emptyList()
                )
            ),
            bigPicture = bitmaps.bigPicture,
            bigPictureDescription = "Sunset mountains preview",
            accentColorArgb = 0xFF3B82F6.toInt()
        )
    }

    val chatSample = remember(bitmaps, previewBaseTime, previewDummyIntent) {
        ActiveNotificationItem(
            key = "__preview_chat__",
            packageName = "com.preview.chat",
            appName = "Messages",
            subText = "Design Group",
            title = "Design Group",
            text = "Grabbed a window table — looks awesome!",
            postTime = previewBaseTime - 60_000L,
            isClearable = true,
            isOngoing = false,
            isMedia = false,
            appIcon = bitmaps.chatAppIcon,
            contentIntent = null,
            actions = listOf(
                NotificationActionItem(
                    title = "Reply",
                    actionIntent = previewDummyIntent,
                    icon = bitmaps.replyActionIcon,
                    isIconMonochrome = true,
                    remoteInputs = emptyList(),
                    replyPlaceholder = null,
                    replyChoices = emptyList()
                ),
                NotificationActionItem(
                    title = "Mark read",
                    actionIntent = previewDummyIntent,
                    icon = bitmaps.checkActionIcon,
                    isIconMonochrome = true,
                    remoteInputs = emptyList(),
                    replyPlaceholder = null,
                    replyChoices = emptyList()
                )
            ),
            isGroupConversation = true,
            conversationAvatar = bitmaps.conversationAvatar,
            accentColorArgb = 0xFF10B981.toInt(),
            messages = listOf(
                NotificationMessageItem(
                    id = "preview_msg_1",
                    senderName = "Aarav",
                    text = "Grabbed a window table — looks awesome!",
                    timestamp = previewBaseTime - 4 * 60_000L,
                    isFromSelf = false,
                    senderAvatar = bitmaps.senderAvatar,
                    attachmentLabel = "Photo",
                    attachmentPreview = bitmaps.chatPhoto
                ),
                NotificationMessageItem(
                    id = "preview_msg_2",
                    senderName = "You",
                    text = "On my way in 5 mins!",
                    timestamp = previewBaseTime - 60_000L,
                    isFromSelf = true,
                    senderAvatar = null,
                    attachmentLabel = null,
                    attachmentPreview = null
                )
            )
        )
    }

    val previewItems = remember(effectiveMode, richSample, chatSample, liveNotifications) {
        when (effectiveMode) {
            NotificationPreviewMode.RICH -> listOf(richSample)
            NotificationPreviewMode.CHAT -> listOf(chatSample)
            NotificationPreviewMode.BOTH -> listOf(richSample, chatSample)
            NotificationPreviewMode.LIVE -> liveNotifications.take(2)
        }
    }

    val previewBehavior = remember(settings) {
        NotificationCardBehaviorConfig(
            showNotifications = settings.showNotificationsInNotificationCard,
            showWeatherCalendarCard = settings.showWeatherCalendarCard,
            pinWeatherCalendarAtTop = settings.pinWeatherCalendarInNotificationCard,
            swipeLeftAction = settings.notificationSwipeLeftAction,
            swipeRightAction = settings.notificationSwipeRightAction,
            defaultSnoozeMinutes = settings.notificationSnoozeMinutes,
            showWidgetBorders = settings.showWidgetBorders,
            textScalePercent = settings.notificationTextScalePercent,
            headerTextScalePercent = settings.notificationHeaderTextScalePercent,
            titleTextScalePercent = settings.notificationTitleTextScalePercent,
            bodyTextScalePercent = settings.notificationBodyTextScalePercent,
            imageScalePercent = settings.notificationImageScalePercent,
            appIconScalePercent = settings.notificationAppIconScalePercent,
            thumbScalePercent = settings.notificationThumbScalePercent,
            bigPictureScalePercent = settings.notificationBigPictureScalePercent,
            chatPhotoScalePercent = settings.notificationChatPhotoScalePercent,
            showSnoozeButton = settings.showNotificationSnoozeButton,
            controlButtonScalePercent = settings.notificationControlButtonScalePercent,
            actionButtonScalePercent = settings.notificationActionButtonScalePercent,
            itemSpacingDp = settings.notificationItemSpacingDp,
            cardPaddingDp = settings.notificationCardPaddingDp,
            hideCardBackground = settings.hideNotificationCardBackground,
            showCardHeader = settings.showNotificationCardHeader,
            maxVisibleCount = settings.notificationMaxVisibleCount,
            autoCollapseWhenEmpty = settings.autoCollapseEmptyNotifications,
            groupNotificationsByApp = settings.groupNotificationsByApp
        )
    }

    val scaledDensity = remember(baseDensity, settings.notificationTextScalePercent) {
        val factor = settings.notificationTextScalePercent.coerceIn(
            NotificationWidgetConfig.MIN_TEXT_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_TEXT_SCALE_PERCENT
        ) / 100f
        Density(density = baseDensity.density, fontScale = baseDensity.fontScale * factor)
    }

    val safeRadiusDp = settings.notificationCornerRadiusDp.coerceIn(
        NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
    )
    val outerShape = RoundedCornerShape(safeRadiusDp.dp)
    val innerRadius = (safeRadiusDp * 0.72f).roundToInt().coerceIn(0, safeRadiusDp).dp
    val cardPad = if (settings.hideNotificationCardBackground) {
        0.dp
    } else {
        settings.notificationCardPaddingDp.coerceIn(
            NotificationWidgetConfig.MIN_CARD_PADDING_DP,
            NotificationWidgetConfig.MAX_CARD_PADDING_DP
        ).dp
    }
    val itemGap = settings.notificationItemSpacingDp.coerceIn(
        NotificationWidgetConfig.MIN_ITEM_SPACING_DP,
        NotificationWidgetConfig.MAX_ITEM_SPACING_DP
    ).dp
    val hideOuterBackground = settings.hideNotificationCardBackground
    val showFrostedFrame = !hideOuterBackground && palette.isTransparentTheme && settings.showWidgetBorders
    val showWidgetBorder = !hideOuterBackground &&
        settings.showWidgetBorders &&
        !palette.isTransparentTheme &&
        palette.cardSurface.alpha > 0.02f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_visibility),
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = feedbackLabel ?: "Live preview",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (feedbackLabel != null) palette.primary else palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (showPinStudioButton && onOpenPreviewStudio != null) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.primaryContainer)
                        .border(0.75.dp, palette.primary.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                        .clickable(onClick = onOpenPreviewStudio)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_pin),
                        contentDescription = "Pin preview",
                        tint = palette.onPrimaryContainer,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Pin preview",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onPrimaryContainer
                    )
                }
            }
        }

        val modeChoices = remember(hasLive) {
            if (hasLive) {
                listOf(
                    NotificationPreviewMode.RICH,
                    NotificationPreviewMode.CHAT,
                    NotificationPreviewMode.BOTH,
                    NotificationPreviewMode.LIVE
                )
            } else {
                listOf(
                    NotificationPreviewMode.RICH,
                    NotificationPreviewMode.CHAT,
                    NotificationPreviewMode.BOTH
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            modeChoices.forEach { mode ->
                val selected = mode == effectiveMode
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selected) palette.primaryContainer else palette.cardSurfaceElevated)
                        .border(
                            width = if (selected) 1.25.dp else 0.75.dp,
                            color = if (selected) palette.primary else palette.borderSubtle,
                            shape = RoundedCornerShape(999.dp)
                        )
                        .clickable { previewMode = mode }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (mode == NotificationPreviewMode.LIVE) {
                            "${mode.label} (${liveNotifications.size.coerceAtMost(2)})"
                        } else {
                            mode.label
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) palette.onPrimaryContainer else palette.textSecondary,
                        maxLines = 1
                    )
                }
            }
        }

        val previewContentPalette = remember(palette, hideOuterBackground, settings.showWidgetBorders) {
            resolveSmartHubContentPalette(
                palette = palette,
                hideOuterBackground = hideOuterBackground,
                showWidgetBorders = settings.showWidgetBorders
            )
        }
        // Exact outer Notification card frame with scaledDensity + LocalNotificationCardBehavior
        CompositionLocalProvider(
            LocalNotificationCardBehavior provides previewBehavior,
            LocalDensity provides scaledDensity,
            LocalNotificationTextDensityApplied provides true,
            LocalLauncherPalette provides previewContentPalette
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        when {
                            hideOuterBackground -> Modifier
                                .clip(outerShape)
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
                            else -> Modifier
                                .clip(outerShape)
                                .background(palette.cardSurface)
                        }
                    )
                    .padding(cardPad),
                verticalArrangement = Arrangement.spacedBy(itemGap)
            ) {
                if (settings.showNotificationCardHeader) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                painter = painterResource(R.drawable.ic_notifications),
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${stringResource(R.string.notifications_title)} (${previewItems.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = "Clear all",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = palette.primary
                        )
                    }
                }

                key(previewResetTick, effectiveMode) {
                    previewItems.forEach { sample ->
                        SwipeableNotificationRow(
                            notification = sample,
                            swipeLeftAction = settings.notificationSwipeLeftAction,
                            swipeRightAction = settings.notificationSwipeRightAction,
                            defaultSnoozeMinutes = settings.notificationSnoozeMinutes,
                            showCloseButton = settings.showNotificationCloseButton,
                            closeButtonOnLeft = settings.notificationCloseButtonOnLeft,
                            cardCornerRadius = innerRadius,
                            onOpen = {
                                feedbackLabel = "Preview tap: ${sample.appName}"
                            },
                            onTriggerAction = { action ->
                                feedbackLabel = "Preview action: ${action.title}"
                            },
                            onSendDirectReply = { _, _, _ ->
                                feedbackLabel = "Preview reply tested"
                            },
                            onDismiss = {
                                feedbackLabel = "Tested: Dismiss"
                                previewResetTick++
                            },
                            onSnooze = { mins ->
                                feedbackLabel = "Tested: Snooze ${NotificationWidgetConfig.formatSnoozeLabel(mins)}"
                                previewResetTick++
                            },
                            onLongPress = {
                                feedbackLabel = "Preview long-press"
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun NotificationAppearanceControls(
    stateHolder: LauncherStateHolder,
    includeHeaderToggle: Boolean = false
) {
    val palette = LocalLauncherPalette.current
    val settings = stateHolder.state.settings

    Text(
        text = "Dismiss × button",
        style = MaterialTheme.typography.titleSmall,
        color = palette.textPrimary
    )
    Text(
        text = "Choose where to place the close button on notification cards, or hide it",
        style = MaterialTheme.typography.bodySmall,
        color = palette.textMuted
    )
    Spacer(modifier = Modifier.height(8.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val closeOptions = listOf(
            Triple("Hidden", false, settings.notificationCloseButtonOnLeft),
            Triple("Left", true, true),
            Triple("Right", true, false)
        )
        closeOptions.forEach { (label, show, onLeft) ->
            val isSelected = if (!show) {
                !settings.showNotificationCloseButton
            } else {
                settings.showNotificationCloseButton && settings.notificationCloseButtonOnLeft == onLeft
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                    .border(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) palette.primary else palette.borderSubtle,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .clickable { stateHolder.setNotificationCloseButtonMode(show, onLeft) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                    maxLines = 1
                )
            }
        }
    }

    if (settings.showNotificationCloseButton) {
        Spacer(modifier = Modifier.height(8.dp))
        SettingToggleRow(
            title = "Show snooze button",
            subtitle = "Display the quick snooze clock button beside the Dismiss × button",
            checked = settings.showNotificationSnoozeButton,
            onCheckedChange = { stateHolder.updateSettings { copy(showNotificationSnoozeButton = it) } }
        )
        Spacer(modifier = Modifier.height(4.dp))
        SettingSliderRow(
            title = "Close & snooze button size",
            subtitle = "Scale the Dismiss × and Snooze circular buttons on notification cards",
            value = settings.notificationControlButtonScalePercent,
            min = NotificationWidgetConfig.MIN_CONTROL_BUTTON_SCALE_PERCENT,
            max = NotificationWidgetConfig.MAX_CONTROL_BUTTON_SCALE_PERCENT,
            step = NotificationWidgetConfig.CONTROL_BUTTON_SCALE_STEP_PERCENT,
            valueSuffix = "%",
            onValueChange = { stateHolder.setNotificationControlButtonScalePercent(it) }
        )
    }

    Spacer(modifier = Modifier.height(6.dp))

    SettingSliderRow(
        title = "Action buttons size",
        subtitle = "Scale Reply, Mark read, Media controls & Call action buttons",
        value = settings.notificationActionButtonScalePercent,
        min = NotificationWidgetConfig.MIN_ACTION_BUTTON_SCALE_PERCENT,
        max = NotificationWidgetConfig.MAX_ACTION_BUTTON_SCALE_PERCENT,
        step = NotificationWidgetConfig.ACTION_BUTTON_SCALE_STEP_PERCENT,
        valueSuffix = "%",
        onValueChange = { stateHolder.setNotificationActionButtonScalePercent(it) }
    )

    Spacer(modifier = Modifier.height(10.dp))

    SettingSliderRow(
        title = "Notification widget corner radius",
        subtitle = "Uniformly adjusts outer frame, cards, actions, badges, and conversation bubbles",
        value = settings.notificationCornerRadiusDp,
        min = NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        max = NotificationWidgetConfig.MAX_CORNER_RADIUS_DP,
        step = NotificationWidgetConfig.CORNER_RADIUS_STEP_DP,
        valueSuffix = "dp",
        onValueChange = { stateHolder.setNotificationCornerRadiusDp(it) }
    )

    SettingSliderRow(
        title = "Notification text size (overall)",
        subtitle = "Master scale for all text inside the Notification card",
        value = settings.notificationTextScalePercent,
        min = NotificationWidgetConfig.MIN_TEXT_SCALE_PERCENT,
        max = NotificationWidgetConfig.MAX_TEXT_SCALE_PERCENT,
        step = NotificationWidgetConfig.TEXT_SCALE_STEP_PERCENT,
        valueSuffix = "%",
        onValueChange = { stateHolder.setNotificationTextScalePercent(it) }
    )

    var expandIndividualTextSizes by remember { mutableStateOf(false) }
    val hasCustomElementTextSizes =
        settings.notificationHeaderTextScalePercent != NotificationWidgetConfig.DEFAULT_ELEMENT_TEXT_SCALE_PERCENT ||
            settings.notificationTitleTextScalePercent != NotificationWidgetConfig.DEFAULT_ELEMENT_TEXT_SCALE_PERCENT ||
            settings.notificationBodyTextScalePercent != NotificationWidgetConfig.DEFAULT_ELEMENT_TEXT_SCALE_PERCENT
    val textSummary = if (hasCustomElementTextSizes) {
        "Header ${settings.notificationHeaderTextScalePercent}% • Title ${settings.notificationTitleTextScalePercent}% • Body ${settings.notificationBodyTextScalePercent}%"
    } else {
        "Default (100% each)"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expandIndividualTextSizes = !expandIndividualTextSizes }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Individual text sizes",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
                Text(
                    text = textSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hasCustomElementTextSizes) palette.primary else palette.textMuted
                )
            }
            Icon(
                painter = painterResource(if (expandIndividualTextSizes) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                contentDescription = if (expandIndividualTextSizes) "Collapse" else "Expand",
                tint = palette.textMuted,
                modifier = Modifier.size(18.dp)
            )
        }
        if (expandIndividualTextSizes) {
            Spacer(modifier = Modifier.height(6.dp))
            SettingSliderRow(
                title = "Header & time text",
                subtitle = "App name, timestamp, badges & chat sender names",
                value = settings.notificationHeaderTextScalePercent,
                min = NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT,
                max = NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT,
                step = NotificationWidgetConfig.ELEMENT_TEXT_SCALE_STEP_PERCENT,
                valueSuffix = "%",
                onValueChange = { stateHolder.setNotificationHeaderTextScalePercent(it) }
            )
            SettingSliderRow(
                title = "Title text",
                subtitle = "Notification title & conversation name",
                value = settings.notificationTitleTextScalePercent,
                min = NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT,
                max = NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT,
                step = NotificationWidgetConfig.ELEMENT_TEXT_SCALE_STEP_PERCENT,
                valueSuffix = "%",
                onValueChange = { stateHolder.setNotificationTitleTextScalePercent(it) }
            )
            SettingSliderRow(
                title = "Body & messages text",
                subtitle = "Notification content & chat message bubbles",
                value = settings.notificationBodyTextScalePercent,
                min = NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT,
                max = NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT,
                step = NotificationWidgetConfig.ELEMENT_TEXT_SCALE_STEP_PERCENT,
                valueSuffix = "%",
                onValueChange = { stateHolder.setNotificationBodyTextScalePercent(it) }
            )
            if (hasCustomElementTextSizes) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { stateHolder.resetNotificationElementTextSizes() }) {
                        Text("Reset text sizes", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                    }
                }
            }
        }
    }

    SettingSliderRow(
        title = "Notification image size (overall)",
        subtitle = "Master scale for all images inside notifications",
        value = settings.notificationImageScalePercent,
        min = NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT,
        max = NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT,
        step = NotificationWidgetConfig.IMAGE_SCALE_STEP_PERCENT,
        valueSuffix = "%",
        onValueChange = { stateHolder.setNotificationImageScalePercent(it) }
    )

    var expandIndividualImageSizes by remember { mutableStateOf(false) }
    val hasCustomElementImageSizes =
        settings.notificationAppIconScalePercent != NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT ||
            settings.notificationThumbScalePercent != NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT ||
            settings.notificationBigPictureScalePercent != NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT ||
            settings.notificationChatPhotoScalePercent != NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT
    val imageSummary = if (hasCustomElementImageSizes) {
        "Icon ${settings.notificationAppIconScalePercent}% • Thumb ${settings.notificationThumbScalePercent}% • Picture ${settings.notificationBigPictureScalePercent}% • Chat ${settings.notificationChatPhotoScalePercent}%"
    } else {
        "Default (100% each)"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.cardSurfaceSubtle)
            .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expandIndividualImageSizes = !expandIndividualImageSizes }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Individual image sizes",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
                Text(
                    text = imageSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hasCustomElementImageSizes) palette.primary else palette.textMuted
                )
            }
            Icon(
                painter = painterResource(if (expandIndividualImageSizes) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                contentDescription = if (expandIndividualImageSizes) "Collapse" else "Expand",
                tint = palette.textMuted,
                modifier = Modifier.size(18.dp)
            )
        }
        if (expandIndividualImageSizes) {
            Spacer(modifier = Modifier.height(6.dp))
            SettingSliderRow(
                title = "App icon & avatar",
                subtitle = "Small app icon, conversation avatar & group sender avatars",
                value = settings.notificationAppIconScalePercent,
                min = NotificationWidgetConfig.MIN_APP_ICON_SCALE_PERCENT,
                max = NotificationWidgetConfig.MAX_APP_ICON_SCALE_PERCENT,
                step = NotificationWidgetConfig.IMAGE_SCALE_STEP_PERCENT,
                valueSuffix = "%",
                onValueChange = { stateHolder.setNotificationAppIconScalePercent(it) }
            )
            SettingSliderRow(
                title = "Thumbnail (large icon)",
                subtitle = "Right-side notification thumbnail, album art & caller photo",
                value = settings.notificationThumbScalePercent,
                min = NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT,
                max = NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT,
                step = NotificationWidgetConfig.IMAGE_SCALE_STEP_PERCENT,
                valueSuffix = "%",
                onValueChange = { stateHolder.setNotificationThumbScalePercent(it) }
            )
            SettingSliderRow(
                title = "Big picture",
                subtitle = "Expanded banner image inside rich notifications",
                value = settings.notificationBigPictureScalePercent,
                min = NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT,
                max = NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT,
                step = NotificationWidgetConfig.IMAGE_SCALE_STEP_PERCENT,
                valueSuffix = "%",
                onValueChange = { stateHolder.setNotificationBigPictureScalePercent(it) }
            )
            SettingSliderRow(
                title = "Chat photo preview",
                subtitle = "Inline image attachments inside MessagingStyle bubbles",
                value = settings.notificationChatPhotoScalePercent,
                min = NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT,
                max = NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT,
                step = NotificationWidgetConfig.IMAGE_SCALE_STEP_PERCENT,
                valueSuffix = "%",
                onValueChange = { stateHolder.setNotificationChatPhotoScalePercent(it) }
            )
            if (hasCustomElementImageSizes) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { stateHolder.resetNotificationElementImageSizes() }) {
                        Text("Reset image sizes", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                    }
                }
            }
        }
    }

    SettingSliderRow(
        title = "Notification item spacing",
        subtitle = "Vertical gap between notification rows inside the Notifications container",
        value = settings.notificationItemSpacingDp,
        min = NotificationWidgetConfig.MIN_ITEM_SPACING_DP,
        max = NotificationWidgetConfig.MAX_ITEM_SPACING_DP,
        step = NotificationWidgetConfig.ITEM_SPACING_STEP_DP,
        valueSuffix = "dp",
        onValueChange = { stateHolder.setNotificationItemSpacingDp(it) }
    )

    if (!settings.hideNotificationCardBackground) {
        SettingSliderRow(
            title = "Smart Hub card padding",
            subtitle = "Inner padding around content inside Smart Hub (0dp = flush edges)",
            value = settings.notificationCardPaddingDp,
            min = NotificationWidgetConfig.MIN_CARD_PADDING_DP,
            max = NotificationWidgetConfig.MAX_CARD_PADDING_DP,
            step = NotificationWidgetConfig.CARD_PADDING_STEP_DP,
            valueSuffix = "dp",
            onValueChange = { stateHolder.setNotificationCardPaddingDp(it) }
        )
    }

    Spacer(modifier = Modifier.height(6.dp))

    SettingToggleRow(
        title = "Hide Smart Hub background",
        subtitle = "Remove the outer Smart Hub frame & border so Weather, Notifications, Containers & Widgets float separately with the same card styling",
        checked = settings.hideNotificationCardBackground,
        onCheckedChange = { stateHolder.updateSettings { copy(hideNotificationCardBackground = it) } }
    )

    if (includeHeaderToggle) {
        Spacer(modifier = Modifier.height(4.dp))
        SettingToggleRow(
            title = "Show Notifications header bar",
            subtitle = "Display the Notifications (count), History, Clear all, and collapse toggle bar",
            checked = settings.showNotificationCardHeader,
            onCheckedChange = { stateHolder.setShowNotificationCardHeader(it) }
        )
    }
}

@Composable
internal fun NotificationAppearancePreviewStudioDialog(
    stateHolder: LauncherStateHolder,
    onDismiss: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val settings = stateHolder.state.settings

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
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
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_visibility),
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Notification Preview Studio",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Preview stays pinned while you adjust sliders below",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.done),
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Pinned top live preview (scrolls independently if tall, never scrolls away while dragging controls below)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 270.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                NotificationAppearanceLivePreviewCard(
                    settings = settings,
                    showPinStudioButton = false
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(8.dp))

            // Independently scrollable controls below the pinned preview
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
            ) {
                NotificationAppearanceControls(
                    stateHolder = stateHolder,
                    includeHeaderToggle = true
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            HorizontalDivider(color = palette.divider)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.done),
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primary
                    )
                }
            }
        }
    }
}
