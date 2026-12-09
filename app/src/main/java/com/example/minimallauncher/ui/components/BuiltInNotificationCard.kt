package com.example.minimallauncher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.Toast
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.minimallauncher.R
import com.example.minimallauncher.data.CalendarRepository
import com.example.minimallauncher.data.UpcomingCalendarEvent
import com.example.minimallauncher.data.WeatherSnapshot
import com.example.minimallauncher.data.WeatherUiState
import com.example.minimallauncher.model.DragPayload
import com.example.minimallauncher.model.GridRect
import com.example.minimallauncher.model.HomeGridConfig
import com.example.minimallauncher.model.HomeItem
import com.example.minimallauncher.model.NotificationWidgetConfig
import com.example.minimallauncher.service.ActiveNotificationItem
import com.example.minimallauncher.service.MediaProgressInfo
import com.example.minimallauncher.service.NotificationHub
import com.example.minimallauncher.service.NotificationActionItem
import com.example.minimallauncher.service.NotificationMessageItem
import com.example.minimallauncher.ui.theme.LocalLauncherPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Local runtime store for Notification card expand/collapse state and expanded messaging threads.
 * Persists across Home page swipes, app switching, theme/config changes, and background restarts,
 * while remaining strictly excluded from LauncherState and Backup/Restore JSON.
 */
object NotificationUiRuntimeStore {
    private const val PREFS_NAME = "notification_runtime_ui_state"
    private const val KEY_CARD_PREFIX = "card_expanded_"

    private var loadedFromPrefs = false
    private val cardExpandedMap = mutableStateMapOf<String, Boolean>()
    private val conversationExpandedMap = mutableStateMapOf<String, Boolean>()

    private fun ensureLoaded(context: Context) {
        if (loadedFromPrefs) return
        loadedFromPrefs = true
        runCatching {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.all.forEach { (k, v) ->
                if (k.startsWith(KEY_CARD_PREFIX) && v is Boolean) {
                    val cardId = k.removePrefix(KEY_CARD_PREFIX)
                    if (cardId.isNotBlank()) {
                        cardExpandedMap[cardId] = v
                    }
                }
            }
        }
    }

    fun isCardExpanded(context: Context, cardId: String): Boolean {
        ensureLoaded(context)
        return cardExpandedMap[cardId] ?: true
    }

    fun setCardExpanded(context: Context, cardId: String, expanded: Boolean) {
        ensureLoaded(context)
        cardExpandedMap[cardId] = expanded
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean("$KEY_CARD_PREFIX$cardId", expanded)
                .apply()
        }
    }

    fun clearCard(context: Context, cardId: String) {
        ensureLoaded(context)
        cardExpandedMap.remove(cardId)
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove("$KEY_CARD_PREFIX$cardId")
                .apply()
        }
    }

    fun isConversationExpanded(notificationKey: String): Boolean =
        conversationExpandedMap[notificationKey] ?: false

    fun setConversationExpanded(notificationKey: String, expanded: Boolean) {
        if (expanded) {
            conversationExpandedMap[notificationKey] = true
        } else {
            conversationExpandedMap.remove(notificationKey)
        }
    }

    fun pruneInactiveConversations(activeKeys: Set<String>) {
        if (conversationExpandedMap.isEmpty()) return
        val stale = conversationExpandedMap.keys.filter { it !in activeKeys }
        stale.forEach { conversationExpandedMap.remove(it) }
    }
}

/**
 * Built-in Home Screen Notification Widget component.
 * - Shows complete notification text, media controls pinned at top, and inline Direct Reply.
 * - Supports dynamic height (up to a configurable max height) or fixed sub-grid sizing.
 * - Supports toggling swipe-to-dismiss and placing the close button on either left or right.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BuiltInNotificationCard(
    item: HomeItem.NotificationCard,
    pageIndex: Int,
    notifications: List<ActiveNotificationItem>,
    hiddenOngoingCount: Int,
    hasNotificationAccess: Boolean,
    isResizing: Boolean,
    dynamicHeight: Boolean,
    maxHeightDp: Dp,
    swipeToCancelEnabled: Boolean,
    showCloseButton: Boolean = true,
    closeButtonOnLeft: Boolean,
    cornerRadiusDp: Int = NotificationWidgetConfig.DEFAULT_CORNER_RADIUS_DP,
    removeOuterPadding: Boolean = false,
    showWeather: Boolean = true,
    weatherState: WeatherUiState = WeatherUiState.MissingApiKey,
    showCalendar: Boolean = true,
    hasCalendarPermission: Boolean = false,
    upcomingEvents: List<UpcomingCalendarEvent> = emptyList(),
    maxSubColumns: Int,
    maxSubRows: Int,
    subCellWidthPx: Float,
    subCellHeightPx: Float,
    onRefreshWeather: () -> Unit = {},
    onConfigureWeather: () -> Unit = {},
    onRequestLocationPermission: () -> Unit = {},
    onOpenWeatherDetails: () -> Unit = {},
    onRequestCalendarPermission: () -> Unit = {},
    onOpenCalendarEvent: (UpcomingCalendarEvent) -> Unit = {},
    onOpenCalendarApp: () -> Unit = {},
    onRequestNotificationAccess: () -> Unit,
    onOpenNotification: (ActiveNotificationItem) -> Unit,
    onTriggerAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit,
    onDismissNotification: (String) -> Unit,
    onCreateRuleFromNotification: (ActiveNotificationItem) -> Unit = {},
    onClearAllClearable: () -> Unit,
    onLongPressCard: () -> Unit,
    onFinishResize: () -> Unit,
    onResizeSpan: (newColSpan: Int, newRowSpan: Int) -> Unit,
    onResizeRect: (GridRect) -> Boolean,
    onRemoveCard: () -> Unit,
    onStartDrag: (DragPayload.HomeNotificationCard, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: () -> Unit,
    onCancelDrag: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val barPosHolder = remember(item.id) { NotificationBarOffsetHolder() }
    val latestItem by rememberUpdatedState(item)
    val latestPage by rememberUpdatedState(pageIndex)
    val latestStartDrag by rememberUpdatedState(onStartDrag)
    val latestDragDelta by rememberUpdatedState(onDragDelta)
    val latestEndDrag by rememberUpdatedState(onEndDrag)
    val latestCancelDrag by rememberUpdatedState(onCancelDrag)

    val clearableCount = remember(notifications) {
        notifications.count { it.isClearable && !it.isMedia && !it.isOngoing }
    }
    val useDynamicSizing = dynamicHeight && !isResizing

    val outerSizeModifier = if (useDynamicSizing) {
        modifier
            .fillMaxWidth()
            .heightIn(max = maxHeightDp)
    } else {
        modifier.fillMaxSize()
    }

    val safeRadiusDp = cornerRadiusDp.coerceIn(
        NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
    )
    val outerRadius = safeRadiusDp.dp
    val innerRadius = (safeRadiusDp * 0.72f).roundToInt().coerceIn(0, safeRadiusDp).dp
    val headerBarRadius = (safeRadiusDp * 0.6f).roundToInt().coerceIn(0, safeRadiusDp).dp
    val outerShape = RoundedCornerShape(outerRadius)

    Box(modifier = outerSizeModifier) {
        Column(
            modifier = (if (useDynamicSizing) Modifier.fillMaxWidth() else Modifier.fillMaxSize())
                .padding(if (isResizing) 9.dp else if (removeOuterPadding) 0.dp else 4.dp)
                .clip(outerShape)
                .background(if (isResizing) palette.dialogSurface else palette.cardSurface)
                .border(
                    width = if (isResizing) 2.dp else 1.dp,
                    color = if (isResizing) palette.primary else palette.borderSubtle,
                    shape = outerShape
                )
                .padding(
                    start = if (isResizing) 10.dp else 8.dp,
                    end = if (isResizing) 10.dp else 8.dp,
                    top = if (isResizing) 11.dp else 8.dp,
                    bottom = if (isResizing) 10.dp else 8.dp
                )
        ) {
            val cardContext = LocalContext.current
            val notificationsExpanded = NotificationUiRuntimeStore.isCardExpanded(cardContext, item.id)
            LaunchedEffect(notifications) {
                NotificationUiRuntimeStore.pruneInactiveConversations(notifications.mapTo(HashSet()) { it.key })
            }
            var menuNotification by remember(item.id) { mutableStateOf<ActiveNotificationItem?>(null) }
            val hasTopSections = showWeather || showCalendar

            // Card Header (long-press to resize/move; drag grip when in resize mode)
            if (isResizing) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { barPosHolder.rootPos = it.positionInRoot() }
                        .clip(RoundedCornerShape(headerBarRadius))
                        .background(palette.cardSurfaceElevated)
                        .pointerInput(item.id) {
                            detectDragGestures(
                                onDragStart = { localOffset ->
                                    val cur = latestItem
                                    latestStartDrag(
                                        DragPayload.HomeNotificationCard(
                                            itemId = cur.id,
                                            colSpan = cur.colSpan,
                                            rowSpan = cur.rowSpan,
                                            sourcePageIndex = latestPage
                                        ),
                                        barPosHolder.rootPos + localOffset
                                    )
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    latestDragDelta(dragAmount)
                                },
                                onDragEnd = { latestEndDrag() },
                                onDragCancel = { latestCancelDrag() }
                            )
                        }
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(R.drawable.ic_drag_handle),
                            contentDescription = "Drag to move",
                            tint = palette.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${HomeGridConfig.formatSubSpan(item.colSpan)}×${HomeGridConfig.formatSubSpan(item.rowSpan)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SubGridNudgePill("W−") { onResizeSpan(item.colSpan - 1, item.rowSpan) }
                        SubGridNudgePill("W+") { onResizeSpan(item.colSpan + 1, item.rowSpan) }
                        SubGridNudgePill("H−") { onResizeSpan(item.colSpan, item.rowSpan - 1) }
                        SubGridNudgePill("H+") { onResizeSpan(item.colSpan, item.rowSpan + 1) }
                        IconButton(onClick = onRemoveCard, modifier = Modifier.size(26.dp)) {
                            Icon(
                                painter = painterResource(R.drawable.ic_delete),
                                contentDescription = "Remove notification widget",
                                tint = palette.danger,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(onClick = onFinishResize, modifier = Modifier.size(28.dp)) {
                            Icon(
                                painter = painterResource(R.drawable.ic_check),
                                contentDescription = "Done",
                                tint = palette.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            // Unified scrollable body: Weather (Google Weather API) + Upcoming Calendar Events + Collapsible Active Notifications
            if (useDynamicSizing) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (hasTopSections) {
                        WeatherCalendarCombinedCard(
                            showWeather = showWeather,
                            weatherState = weatherState,
                            showCalendar = showCalendar,
                            hasCalendarPermission = hasCalendarPermission,
                            upcomingEvents = upcomingEvents,
                            onRefreshWeather = onRefreshWeather,
                            onConfigureWeather = onConfigureWeather,
                            onRequestLocationPermission = onRequestLocationPermission,
                            onOpenWeatherDetails = onOpenWeatherDetails,
                            onRequestCalendarPermission = onRequestCalendarPermission,
                            onOpenCalendarEvent = onOpenCalendarEvent,
                            onOpenCalendarApp = onOpenCalendarApp,
                            cardCornerRadius = innerRadius,
                            onLongPress = onLongPressCard
                        )
                    }

                    NotificationsSectionHeader(
                        count = notifications.size,
                        clearableCount = clearableCount,
                        hasAccess = hasNotificationAccess,
                        expanded = notificationsExpanded,
                        onToggleExpanded = { NotificationUiRuntimeStore.setCardExpanded(cardContext, item.id, !notificationsExpanded) },
                        badgeCornerRadius = (innerRadius * 0.75f).coerceAtLeast(0.dp),
                        onClearAll = onClearAllClearable,
                        onLongPress = onLongPressCard
                    )

                    if (notificationsExpanded) {
                        when {
                            !hasNotificationAccess -> {
                                NotificationAccessPromptRow(
                                    compact = hasTopSections,
                                    cardCornerRadius = innerRadius,
                                    onRequestAccess = onRequestNotificationAccess,
                                    onLongPress = onLongPressCard
                                )
                            }
                            notifications.isEmpty() -> {
                                EmptyNotificationsRow(
                                    hiddenOngoingCount = hiddenOngoingCount,
                                    onLongPress = onLongPressCard
                                )
                            }
                            else -> {
                                notifications.forEach { notif ->
                                    key(notif.key) {
                                        SwipeableNotificationRow(
                                            notification = notif,
                                            swipeToCancelEnabled = swipeToCancelEnabled,
                                            showCloseButton = showCloseButton,
                                            closeButtonOnLeft = closeButtonOnLeft,
                                            cardCornerRadius = innerRadius,
                                            onOpen = { onOpenNotification(notif) },
                                            onTriggerAction = { action -> onTriggerAction(notif, action) },
                                            onSendDirectReply = { action, replyText, fromChoice ->
                                                onSendDirectReply(notif, action, replyText, fromChoice)
                                            },
                                            onDismiss = { onDismissNotification(notif.key) },
                                            onLongPress = { menuNotification = notif }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(bottom = 4.dp)
                ) {
                    if (hasTopSections) {
                        item(key = "weather_calendar_combined") {
                            WeatherCalendarCombinedCard(
                                showWeather = showWeather,
                                weatherState = weatherState,
                                showCalendar = showCalendar,
                                hasCalendarPermission = hasCalendarPermission,
                                upcomingEvents = upcomingEvents,
                                onRefreshWeather = onRefreshWeather,
                                onConfigureWeather = onConfigureWeather,
                                onRequestLocationPermission = onRequestLocationPermission,
                                onOpenWeatherDetails = onOpenWeatherDetails,
                                onRequestCalendarPermission = onRequestCalendarPermission,
                                onOpenCalendarEvent = onOpenCalendarEvent,
                                onOpenCalendarApp = onOpenCalendarApp,
                                cardCornerRadius = innerRadius,
                                onLongPress = onLongPressCard
                            )
                        }
                    }

                    item(key = "notifications_divider") {
                        NotificationsSectionHeader(
                            count = notifications.size,
                            clearableCount = clearableCount,
                            hasAccess = hasNotificationAccess,
                            expanded = notificationsExpanded,
                            onToggleExpanded = { NotificationUiRuntimeStore.setCardExpanded(cardContext, item.id, !notificationsExpanded) },
                            badgeCornerRadius = (innerRadius * 0.75f).coerceAtLeast(0.dp),
                            onClearAll = onClearAllClearable,
                            onLongPress = onLongPressCard
                        )
                    }

                    if (notificationsExpanded) {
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
                            notifications.isEmpty() -> {
                                item(key = "notif_empty") {
                                    EmptyNotificationsRow(
                                        hiddenOngoingCount = hiddenOngoingCount,
                                        onLongPress = onLongPressCard
                                    )
                                }
                            }
                            else -> {
                                items(
                                    items = notifications,
                                    key = { it.key }
                                ) { notif ->
                                    SwipeableNotificationRow(
                                        notification = notif,
                                        swipeToCancelEnabled = swipeToCancelEnabled,
                                        showCloseButton = showCloseButton,
                                        closeButtonOnLeft = closeButtonOnLeft,
                                        cardCornerRadius = innerRadius,
                                        onOpen = { onOpenNotification(notif) },
                                        onTriggerAction = { action -> onTriggerAction(notif, action) },
                                        onSendDirectReply = { action, replyText, fromChoice ->
                                            onSendDirectReply(notif, action, replyText, fromChoice)
                                        },
                                        onDismiss = { onDismissNotification(notif.key) },
                                        onLongPress = { menuNotification = notif }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            menuNotification?.let { selected ->
                val liveSelected = notifications.firstOrNull { it.key == selected.key } ?: selected
                NotificationItemOptionsDialog(
                    notification = liveSelected,
                    onDismiss = { menuNotification = null },
                    onOpenNotification = {
                        menuNotification = null
                        onOpenNotification(liveSelected)
                    },
                    onDismissNotification = {
                        menuNotification = null
                        onDismissNotification(liveSelected.key)
                    },
                    onCreateRule = {
                        menuNotification = null
                        onCreateRuleFromNotification(liveSelected)
                    },
                    onResizeWidget = {
                        menuNotification = null
                        onLongPressCard()
                    }
                )
            }
        }

        // 8-direction resize handles (all 4 corners + all 4 edges) straddling the active frame
        if (isResizing) {
            WidgetResizeHandlesOverlay(
                itemId = item.id,
                currentRect = item.gridRect(),
                minColSpan = 3,
                minRowSpan = 2,
                maxSubColumns = maxSubColumns,
                maxSubRows = maxSubRows,
                subCellWidthPx = subCellWidthPx,
                subCellHeightPx = subCellHeightPx,
                onResizeRect = onResizeRect
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SwipeableNotificationRow(
    notification: ActiveNotificationItem,
    swipeToCancelEnabled: Boolean,
    showCloseButton: Boolean = true,
    closeButtonOnLeft: Boolean,
    cardCornerRadius: Dp = 14.dp,
    onOpen: () -> Unit,
    onTriggerAction: (NotificationActionItem) -> Unit,
    onSendDirectReply: (NotificationActionItem, String, Boolean) -> Unit,
    onDismiss: () -> Unit,
    onLongPress: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val offsetX = remember(notification.key) { Animatable(0f) }
    var rowWidthPx by remember { mutableFloatStateOf(300f) }
    val latestOnDismiss by rememberUpdatedState(onDismiss)

    var activeReplyActionIndex by remember(notification.key) { mutableStateOf<Int?>(null) }
    var replyDraft by remember(notification.key) { mutableStateOf("") }

    val timeLabel = remember(notification.postTime) {
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(notification.postTime))
    }

    val allowSwipe = swipeToCancelEnabled && notification.isClearable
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

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { rowWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .clip(cardShape)
            .background(
                if (allowSwipe && abs(offsetX.value) > 4f) {
                    Color(0xCCDC2626).copy(alpha = 0.25f + 0.65f * swipeProgress)
                } else {
                    Color.Transparent
                }
            )
    ) {
        if (allowSwipe && abs(offsetX.value) > 12f) {
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (offsetX.value > 0f) Arrangement.Start else Arrangement.End
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_delete),
                    contentDescription = "Dismiss",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(if (allowSwipe) offsetX.value.roundToInt() else 0, 0) }
                .alpha(1f - 0.35f * swipeProgress)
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
                        Modifier.pointerInput(notification.key, allowSwipe) {
                            detectHorizontalDragGestures(
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    scope.launch {
                                        offsetX.snapTo(offsetX.value + dragAmount)
                                    }
                                },
                                onDragEnd = {
                                    val threshold = (rowWidthPx * 0.32f).coerceAtLeast(90f)
                                    if (abs(offsetX.value) >= threshold) {
                                        scope.launch {
                                            val target = if (offsetX.value > 0f) rowWidthPx else -rowWidthPx
                                            offsetX.animateTo(target, tween(140))
                                            latestOnDismiss()
                                        }
                                    } else {
                                        scope.launch {
                                            offsetX.animateTo(0f, tween(160))
                                        }
                                    }
                                },
                                onDragCancel = {
                                    scope.launch { offsetX.animateTo(0f, tween(160)) }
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showCloseButton && notification.isClearable && closeButtonOnLeft) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(22.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = "Cancel notification",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }

                if (notification.conversationAvatar != null) {
                    Box(modifier = Modifier.size(26.dp)) {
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
                                    .size(12.dp)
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
                            .size(20.dp)
                            .clip(RoundedCornerShape(5.dp))
                    )
                } else {
                    Icon(
                        painter = painterResource(R.drawable.ic_notifications),
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = notification.appName,
                    style = MaterialTheme.typography.labelSmall,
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
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.warning
                        )
                    }
                }

                if (notification.isMedia) {
                    Box(
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .clip(badgeShape)
                            .background(palette.primaryContainer)
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "Media",
                            style = MaterialTheme.typography.labelSmall,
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
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.onPrimaryContainer
                            )
                        }
                    }
                }

                Text(
                    text = timeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textHint
                )

                if (showCloseButton && notification.isClearable && !closeButtonOnLeft) {
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(22.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = "Cancel notification",
                            tint = palette.textMuted,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(3.dp))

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
                    onLongPress = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPress()
                    },
                    onInflateFailed = { customViewFailed = true }
                )
            } else {
                // Complete title & either structured MessagingStyle thread or plain text body
                Text(
                    text = notification.title,
                    style = MaterialTheme.typography.labelLarge,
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
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }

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

            if (notification.actions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                if (notification.isMedia) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                                        .size(if (isPrimaryControl) 38.dp else 34.dp)
                                        .clip(mediaBtnShape)
                                        .background(bgColor)
                                        .border(0.75.dp, borderColor, mediaBtnShape)
                                        .clickable {
                                            if (action.hasRemoteInput) {
                                                activeReplyActionIndex = if (isReplyOpen) null else idx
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
                                            modifier = Modifier.size(if (isPrimaryControl) 22.dp else 19.dp)
                                        )
                                    } else if (action.icon != null) {
                                        Image(
                                            bitmap = action.icon,
                                            contentDescription = action.title.ifEmpty { "Media action" },
                                            colorFilter = ColorFilter.tint(fgColor),
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            } else if (action.title.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .clip(actionShape)
                                        .background(bgColor)
                                        .border(0.75.dp, borderColor, actionShape)
                                        .clickable {
                                            if (action.hasRemoteInput) {
                                                activeReplyActionIndex = if (isReplyOpen) null else idx
                                            } else {
                                                onTriggerAction(action)
                                            }
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = action.title,
                                        style = MaterialTheme.typography.labelSmall,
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
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        notification.actions.forEachIndexed { idx, action ->
                            val isReplyOpen = activeReplyActionIndex == idx
                            Row(
                                modifier = Modifier
                                    .clip(actionShape)
                                    .background(if (isReplyOpen) palette.primary else palette.primaryContainer)
                                    .border(
                                        0.75.dp,
                                        if (isReplyOpen) palette.primary else palette.primary.copy(alpha = 0.45f),
                                        actionShape
                                    )
                                    .clickable {
                                        if (action.hasRemoteInput) {
                                            activeReplyActionIndex = if (isReplyOpen) null else idx
                                        } else {
                                            onTriggerAction(action)
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (action.icon != null) {
                                    Image(
                                        bitmap = action.icon,
                                        contentDescription = action.title.ifEmpty { "Action" },
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                if (action.title.isNotEmpty()) {
                                    Text(
                                        text = action.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isReplyOpen) palette.onPrimary else palette.onPrimaryContainer,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Inline Direct Reply composer when user taps a reply action
            val replyAction = activeReplyActionIndex?.let { notification.actions.getOrNull(it) }
            if (replyAction != null && replyAction.hasRemoteInput) {
                Spacer(modifier = Modifier.height(8.dp))

                if (replyAction.replyChoices.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        replyAction.replyChoices.forEach { choice ->
                            Box(
                                modifier = Modifier
                                    .clip(actionShape)
                                    .background(palette.cardSurfaceSubtle)
                                    .border(0.75.dp, palette.primary.copy(alpha = 0.45f), actionShape)
                                    .clickable {
                                        activeReplyActionIndex = null
                                        replyDraft = ""
                                        onSendDirectReply(replyAction, choice, true)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = choice,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                val submitReply = {
                    val trimmed = replyDraft.trim()
                    if (trimmed.isNotEmpty()) {
                        activeReplyActionIndex = null
                        replyDraft = ""
                        onSendDirectReply(replyAction, trimmed, false)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = replyDraft,
                        onValueChange = { replyDraft = it },
                        modifier = Modifier.weight(1f),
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
                        onClick = {
                            activeReplyActionIndex = null
                            replyDraft = ""
                        },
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
        }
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
    val latestOnOpen by rememberUpdatedState(onOpen)
    val latestOnLongPress by rememberUpdatedState(onLongPress)
    val latestOnFailed by rememberUpdatedState(onInflateFailed)
    var lastAppliedRef by remember(notificationKey) { mutableStateOf<RemoteViews?>(null) }
    var lastAppliedLayoutId by remember(notificationKey) { mutableIntStateOf(0) }
    val clipShape = RoundedCornerShape(cornerRadius)

    key(notificationKey) {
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
                if (lastAppliedRef === primaryRemoteViews && container.childCount > 0) {
                    return@AndroidView
                }

                // Fast in-place reapply when layout resource ID is unchanged (prevents flicker on live updates)
                val existingChild = container.getChildAt(0)
                val reapplied = existingChild != null &&
                    lastAppliedLayoutId != 0 &&
                    lastAppliedLayoutId == primaryRemoteViews.layoutId &&
                    runCatching {
                        primaryRemoteViews.reapply(container.context, existingChild)
                    }.isSuccess

                if (reapplied) {
                    lastAppliedRef = primaryRemoteViews
                    return@AndroidView
                }

                var appliedLayoutId = primaryRemoteViews.layoutId
                val inflated = runCatching {
                    primaryRemoteViews.apply(container.context, container)
                }.getOrNull() ?: fallbackRemoteViews?.let { fb ->
                    appliedLayoutId = fb.layoutId
                    runCatching { fb.apply(container.context, container) }.getOrNull()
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
                    container.removeAllViews()
                    container.addView(inflated)
                    lastAppliedRef = primaryRemoteViews
                    lastAppliedLayoutId = appliedLayoutId
                } else {
                    container.removeAllViews()
                    lastAppliedRef = null
                    lastAppliedLayoutId = 0
                    latestOnFailed()
                }
            },
            onRelease = { container ->
                container.setOnClickListener(null)
                container.setOnLongClickListener(null)
                container.removeAllViews()
                lastAppliedRef = null
                lastAppliedLayoutId = 0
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

    val timeFormatter = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }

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
                Text(
                    text = if (expanded) {
                        "Show fewer messages"
                    } else {
                        "Show $hiddenCount earlier message${if (hiddenCount == 1) "" else "s"}"
                    },
                    style = MaterialTheme.typography.labelSmall,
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

                val msgTimeText = remember(msg.timestamp) {
                    if (msg.timestamp > 0L) timeFormatter.format(Date(msg.timestamp)) else ""
                }
                val nextTimeText = remember(next?.timestamp) {
                    val ts = next?.timestamp ?: 0L
                    if (ts > 0L) timeFormatter.format(Date(ts)) else ""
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
                                Text(
                                    text = "You",
                                    style = MaterialTheme.typography.labelSmall,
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
                    val accent = remember(msg.senderName, palette.isDark) {
                        senderAccentColor(msg.senderName, palette.isDark)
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
                        if (isGroupConversation) {
                            if (!isContinuation) {
                                if (msg.senderAvatar != null) {
                                    Image(
                                        bitmap = msg.senderAvatar,
                                        contentDescription = msg.senderName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(18.dp)
                                            .clip(CircleShape)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(accent.copy(alpha = 0.20f))
                                            .border(0.75.dp, accent.copy(alpha = 0.7f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = msg.senderName.take(1).uppercase().ifEmpty { "?" },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accent,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.width(18.dp))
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
                                    style = MaterialTheme.typography.labelSmall,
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
    val attachShape = RoundedCornerShape(attachmentCornerRadius)
    Column(
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start
    ) {
        if (message.attachmentPreview != null) {
            Image(
                bitmap = message.attachmentPreview,
                contentDescription = message.attachmentLabel ?: "Attachment",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp, max = 128.dp)
                    .clip(attachShape)
            )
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
                    style = MaterialTheme.typography.labelSmall,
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
                style = MaterialTheme.typography.bodySmall,
                color = textColor.copy(alpha = 0.94f)
            )
        }

        if (!timestampText.isNullOrEmpty()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = timestampText,
                style = MaterialTheme.typography.labelSmall,
                color = textColor.copy(alpha = 0.56f)
            )
        }
    }
}
@Composable
private fun WeatherCalendarCombinedCard(
    showWeather: Boolean,
    weatherState: WeatherUiState,
    showCalendar: Boolean,
    hasCalendarPermission: Boolean,
    upcomingEvents: List<UpcomingCalendarEvent>,
    onRefreshWeather: () -> Unit,
    onConfigureWeather: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onOpenWeatherDetails: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onOpenCalendarEvent: (UpcomingCalendarEvent) -> Unit,
    onOpenCalendarApp: () -> Unit,
    cardCornerRadius: Dp = 14.dp,
    onLongPress: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val combinedShape = RoundedCornerShape(cardCornerRadius)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .clip(combinedShape)
            .background(palette.cardSurfaceElevated)
            .border(0.75.dp, palette.borderSubtle, combinedShape)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        val sideBySide = showWeather && showCalendar && maxWidth >= 220.dp

        when {
            sideBySide -> {
                val dividerColor = palette.divider
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            val x = size.width * 0.5f
                            val inset = 3.dp.toPx()
                            drawLine(
                                color = dividerColor,
                                start = Offset(x, inset),
                                end = Offset(x, (size.height - inset).coerceAtLeast(inset)),
                                strokeWidth = 1.dp.toPx()
                            )
                        },
                    verticalAlignment = Alignment.Top
                ) {
                    // Left side (50%): Weather (Google Weather API)
                    WeatherSidePane(
                        weatherState = weatherState,
                        compact = true,
                        cardCornerRadius = cardCornerRadius,
                        onRefresh = onRefreshWeather,
                        onConfigure = onConfigureWeather,
                        onRequestLocation = onRequestLocationPermission,
                        onOpenDetails = onOpenWeatherDetails,
                        onLongPress = onLongPress,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 6.dp)
                    )

                    // Right side (50%): Upcoming Calendar Events
                    CalendarSidePane(
                        hasCalendarPermission = hasCalendarPermission,
                        events = upcomingEvents,
                        compact = true,
                        onRequestPermission = onRequestCalendarPermission,
                        onOpenEvent = onOpenCalendarEvent,
                        onOpenCalendarApp = onOpenCalendarApp,
                        cardCornerRadius = cardCornerRadius,
                        onLongPress = onLongPress,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 8.dp)
                    )
                }
            }

            showWeather && showCalendar -> {
                // Very narrow card fallback: keep both inside the single card stacked cleanly
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WeatherSidePane(
                        weatherState = weatherState,
                        compact = false,
                        cardCornerRadius = cardCornerRadius,
                        onRefresh = onRefreshWeather,
                        onConfigure = onConfigureWeather,
                        onRequestLocation = onRequestLocationPermission,
                        onOpenDetails = onOpenWeatherDetails,
                        onLongPress = onLongPress,
                        modifier = Modifier.fillMaxWidth()
                    )
                    HorizontalDivider(color = palette.divider)
                    CalendarSidePane(
                        hasCalendarPermission = hasCalendarPermission,
                        events = upcomingEvents,
                        compact = false,
                        onRequestPermission = onRequestCalendarPermission,
                        onOpenEvent = onOpenCalendarEvent,
                        onOpenCalendarApp = onOpenCalendarApp,
                        cardCornerRadius = cardCornerRadius,
                        onLongPress = onLongPress,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            showWeather -> {
                WeatherSidePane(
                    weatherState = weatherState,
                    compact = false,
                    cardCornerRadius = cardCornerRadius,
                    onRefresh = onRefreshWeather,
                    onConfigure = onConfigureWeather,
                    onRequestLocation = onRequestLocationPermission,
                    onOpenDetails = onOpenWeatherDetails,
                    onLongPress = onLongPress,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            showCalendar -> {
                CalendarSidePane(
                    hasCalendarPermission = hasCalendarPermission,
                    events = upcomingEvents,
                    compact = false,
                    onRequestPermission = onRequestCalendarPermission,
                    onOpenEvent = onOpenCalendarEvent,
                    onOpenCalendarApp = onOpenCalendarApp,
                    cardCornerRadius = cardCornerRadius,
                    onLongPress = onLongPress,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WeatherSidePane(
    weatherState: WeatherUiState,
    compact: Boolean,
    cardCornerRadius: Dp = 14.dp,
    onRefresh: () -> Unit,
    onConfigure: () -> Unit,
    onRequestLocation: () -> Unit,
    onOpenDetails: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val rippleShape = RoundedCornerShape((cardCornerRadius * 0.45f).coerceIn(0.dp, 6.dp))

    Column(
        modifier = modifier
            .clip(rippleShape)
            .combinedClickable(
                onClick = {
                    when (weatherState) {
                        is WeatherUiState.MissingApiKey -> onConfigure()
                        is WeatherUiState.NeedsLocation -> onRequestLocation()
                        is WeatherUiState.Loaded -> onOpenDetails()
                        is WeatherUiState.Error -> onRefresh()
                        is WeatherUiState.Loading -> Unit
                    }
                },
                onLongClick = onLongPress
            )
            .padding(horizontal = 4.dp, vertical = 2.dp)
    ) {
        when (weatherState) {
            is WeatherUiState.MissingApiKey -> {
                if (compact) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(R.drawable.ic_weather),
                            contentDescription = null,
                            tint = palette.tertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Weather",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Add Google Weather API key",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.pillBackground)
                            .clickable(onClick = onConfigure)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Setup",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                } else {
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
                                painter = painterResource(R.drawable.ic_weather),
                                contentDescription = null,
                                tint = palette.tertiary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Google Weather",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Tap to add your Google Weather API key",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        TextButton(
                            onClick = onConfigure,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Text("Setup", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                        }
                    }
                }
            }

            is WeatherUiState.NeedsLocation -> {
                if (compact) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(R.drawable.ic_weather),
                            contentDescription = null,
                            tint = palette.tertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Weather",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = "Allow location or set a city",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(palette.pillBackground)
                                .clickable(onClick = onRequestLocation)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text("Allow", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(palette.cardSurfaceSubtle)
                                .clickable(onClick = onConfigure)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text("City", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        }
                    }
                } else {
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
                                painter = painterResource(R.drawable.ic_weather),
                                contentDescription = null,
                                tint = palette.tertiary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Weather location needed",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Allow location or enter a city",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = onRequestLocation,
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text("Allow", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                            }
                            TextButton(
                                onClick = onConfigure,
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text("City", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                            }
                        }
                    }
                }
            }

            is WeatherUiState.Loading -> {
                val prev = weatherState.previous
                if (prev != null) {
                    WeatherLoadedContent(
                        snapshot = prev,
                        compact = compact,
                        isRefreshing = true,
                        onRefresh = onRefresh,
                        onConfigure = onConfigure
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_weather),
                            contentDescription = null,
                            tint = palette.tertiary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Updating…",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }
            }

            is WeatherUiState.Loaded -> {
                WeatherLoadedContent(
                    snapshot = weatherState.snapshot,
                    compact = compact,
                    isRefreshing = false,
                    onRefresh = onRefresh,
                    onConfigure = onConfigure
                )
            }

            is WeatherUiState.Error -> {
                val prev = weatherState.previous
                if (prev != null) {
                    WeatherLoadedContent(
                        snapshot = prev,
                        compact = compact,
                        isRefreshing = false,
                        onRefresh = onRefresh,
                        onConfigure = onConfigure
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = weatherState.message,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.danger,
                        maxLines = if (compact) 2 else 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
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
                                painter = painterResource(R.drawable.ic_weather),
                                contentDescription = null,
                                tint = palette.danger,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Weather error",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.danger,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onRefresh, modifier = Modifier.size(24.dp)) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_refresh),
                                    contentDescription = "Retry weather",
                                    tint = palette.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            IconButton(onClick = onConfigure, modifier = Modifier.size(22.dp)) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_settings),
                                    contentDescription = "Weather settings",
                                    tint = palette.textMuted,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = weatherState.message,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.danger.copy(alpha = 0.9f),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun WeatherLoadedContent(
    snapshot: WeatherSnapshot,
    compact: Boolean,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onConfigure: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val tempDisplay = "${snapshot.temperatureDegrees.roundToInt()}${snapshot.unitSymbol}"

    if (compact) {
        // Left-side stacked layout designed for the equal-width (50%) Weather pane
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = snapshot.locationName.ifBlank { "Weather" },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.size(22.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_refresh),
                        contentDescription = "Refresh weather",
                        tint = if (isRefreshing) palette.primary else palette.textMuted,
                        modifier = Modifier.size(13.dp)
                    )
                }
                IconButton(
                    onClick = onConfigure,
                    modifier = Modifier.size(20.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_settings),
                        contentDescription = "Weather settings",
                        tint = palette.textHint,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (snapshot.iconBitmap != null) {
                    Image(
                        bitmap = snapshot.iconBitmap,
                        contentDescription = snapshot.conditionText,
                        modifier = Modifier.size(30.dp)
                    )
                } else {
                    Icon(
                        painter = painterResource(R.drawable.ic_weather),
                        contentDescription = snapshot.conditionText,
                        tint = palette.tertiary,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = tempDisplay,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = snapshot.conditionText,
                style = MaterialTheme.typography.labelMedium,
                color = palette.textPrimary,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            val feelsLikeLine = remember(snapshot) {
                snapshot.feelsLikeDegrees?.let { "Feels like ${it.roundToInt()}°" }.orEmpty()
            }

            val highLowLine = remember(snapshot) {
                if (snapshot.maxTempDegrees != null && snapshot.minTempDegrees != null) {
                    "H:${snapshot.maxTempDegrees.roundToInt()}° L:${snapshot.minTempDegrees.roundToInt()}°"
                } else {
                    ""
                }
            }

            val extraLine = remember(snapshot) {
                buildList {
                    snapshot.rainProbabilityPercent?.let { if (it > 0) add("Rain $it%") }
                    snapshot.humidityPercent?.let { add("$it% RH") }
                    if (isEmpty()) {
                        snapshot.windSpeedText?.let { add(it) }
                    }
                }.joinToString(" • ")
            }

            if (feelsLikeLine.isNotEmpty()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = feelsLikeLine,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (highLowLine.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = highLowLine,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (extraLine.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = extraLine,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    } else {
        // Full-width horizontal layout when Calendar is hidden or stacked
        val detailsLine = remember(snapshot) {
            buildList {
                snapshot.feelsLikeDegrees?.let { add("Feels like ${it.roundToInt()}°") }
                if (snapshot.maxTempDegrees != null && snapshot.minTempDegrees != null) {
                    add("H:${snapshot.maxTempDegrees.roundToInt()}° L:${snapshot.minTempDegrees.roundToInt()}°")
                }
                snapshot.rainProbabilityPercent?.let { if (it > 0) add("Rain $it%") }
                snapshot.humidityPercent?.let { add("$it% RH") }
            }.joinToString(" • ")
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (snapshot.iconBitmap != null) {
                Image(
                    bitmap = snapshot.iconBitmap,
                    contentDescription = snapshot.conditionText,
                    modifier = Modifier.size(32.dp)
                )
            } else {
                Icon(
                    painter = painterResource(R.drawable.ic_weather),
                    contentDescription = snapshot.conditionText,
                    tint = palette.tertiary,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = tempDisplay,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = snapshot.conditionText,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (snapshot.locationName.isNotBlank()) {
                        Text(
                            text = " • ${snapshot.locationName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (detailsLine.isNotEmpty()) {
                    Text(
                        text = detailsLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onRefresh,
                modifier = Modifier.size(26.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_refresh),
                    contentDescription = "Refresh weather",
                    tint = if (isRefreshing) palette.primary else palette.textMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
            IconButton(
                onClick = onConfigure,
                modifier = Modifier.size(24.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_settings),
                    contentDescription = "Weather settings",
                    tint = palette.textHint,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CalendarSidePane(
    hasCalendarPermission: Boolean,
    events: List<UpcomingCalendarEvent>,
    compact: Boolean,
    onRequestPermission: () -> Unit,
    onOpenEvent: (UpcomingCalendarEvent) -> Unit,
    onOpenCalendarApp: () -> Unit,
    cardCornerRadius: Dp = 14.dp,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val rippleShape = RoundedCornerShape((cardCornerRadius * 0.45f).coerceIn(0.dp, 6.dp))

    Column(
        modifier = modifier.padding(vertical = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(rippleShape)
                .combinedClickable(
                    onClick = {
                        if (hasCalendarPermission) onOpenCalendarApp() else onRequestPermission()
                    },
                    onLongClick = onLongPress
                )
                .padding(horizontal = 2.dp, vertical = 1.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_calendar),
                contentDescription = null,
                tint = palette.secondary,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = if (hasCalendarPermission && events.isNotEmpty()) {
                    "Upcoming (${events.size})"
                } else {
                    "Calendar"
                },
                style = MaterialTheme.typography.labelMedium,
                color = palette.textPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(5.dp))

        when {
            !hasCalendarPermission -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(rippleShape)
                        .clickable(onClick = onRequestPermission)
                        .padding(horizontal = 2.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "Grant Calendar access for upcoming events",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.pillBackground)
                            .clickable(onClick = onRequestPermission)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Enable",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            events.isEmpty() -> {
                Text(
                    text = "No upcoming events",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    modifier = Modifier
                        .clip(rippleShape)
                        .clickable(onClick = onOpenCalendarApp)
                        .padding(horizontal = 3.dp, vertical = 3.dp)
                )
            }

            else -> {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    events.forEach { event ->
                        key("${event.eventId}_${event.beginMillis}") {
                            val scheduleText = remember(event, compact) {
                                if (compact) {
                                    CalendarRepository.formatCompactEventSchedule(event)
                                } else {
                                    CalendarRepository.formatEventSchedule(event)
                                }
                            }
                            val barColor = if (event.displayColor != 0) {
                                Color(event.displayColor or (0xFF shl 24))
                            } else {
                                palette.primary
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape((cardCornerRadius * 0.55f).coerceIn(0.dp, 12.dp)))
                                    .background(palette.cardSurfaceSubtle.copy(alpha = 0.65f))
                                    .clickable { onOpenEvent(event) }
                                    .padding(
                                        horizontal = if (compact) 6.dp else 8.dp,
                                        vertical = if (compact) 4.dp else 5.dp
                                    ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(13.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(barColor)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = event.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = scheduleText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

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
    var nowElapsedMs by remember(
        notificationKey,
        progress.positionMs,
        progress.updateTimeElapsedMs,
        progress.durationMs
    ) {
        mutableLongStateOf(SystemClock.elapsedRealtime())
    }

    LaunchedEffect(
        notificationKey,
        progress.isPlaying,
        progress.positionMs,
        progress.updateTimeElapsedMs,
        progress.durationMs,
        progress.playbackSpeed
    ) {
        nowElapsedMs = SystemClock.elapsedRealtime()
        if (progress.isTimeBased && progress.isPlaying && progress.playbackSpeed > 0f && progress.durationMs > 0L) {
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

    Column(modifier = Modifier.fillMaxWidth()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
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
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.5.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.borderSubtle)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(3.5.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.primary)
                )
            }

            if (progress.canSeek) {
                val thumbSize = 9.dp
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NotificationsSectionHeader(
    count: Int,
    clearableCount: Int,
    hasAccess: Boolean,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    badgeCornerRadius: Dp = 10.dp,
    onClearAll: () -> Unit,
    onLongPress: () -> Unit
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

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .combinedClickable(
                onClick = {
                    pendingClearConfirm = false
                    onToggleExpanded()
                },
                onLongClick = onLongPress
            )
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
                text = if (hasAccess && count > 0) {
                    "${stringResource(R.string.notifications_title)} ($count)"
                } else {
                    stringResource(R.string.notifications_title)
                },
                style = MaterialTheme.typography.labelMedium,
                color = palette.textPrimary,
                fontWeight = FontWeight.SemiBold
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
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
                Spacer(modifier = Modifier.width(6.dp))
            }
            Icon(
                painter = painterResource(if (expanded) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                contentDescription = if (expanded) "Collapse notifications" else "Expand notifications",
                tint = palette.textMuted,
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
    onLongPress: () -> Unit
) {
    val palette = LocalLauncherPalette.current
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
            color = palette.textMuted
        )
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

private fun resolveNotificationBorderColor(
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

private val OTP_KEYWORD_REGEX = Regex(
    "(?i)(?:otp|code|passcode|pin|verification|verify|security|login|sign[ -]?in|2fa|auth|one[- ]?time)"
)
private val OTP_DIGITS_REGEX = Regex("\\b(\\d{4,8})\\b")

private fun extractVerificationCode(title: String, body: String): String? {
    val combined = "$title\n$body"
    if (!OTP_KEYWORD_REGEX.containsMatchIn(combined)) return null
    return OTP_DIGITS_REGEX.find(combined)?.groupValues?.getOrNull(1)
}

private fun copyToClipboard(context: Context, label: String, text: String, toastMessage: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
}

private fun shareNotificationText(context: Context, title: String, text: String) {
    val combined = when {
        title.isNotBlank() && text.isNotBlank() && !text.equals(title, ignoreCase = true) -> "$title\n$text"
        text.isNotBlank() -> text
        else -> title
    }
    if (combined.isBlank()) return
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, combined)
    }
    val chooser = Intent.createChooser(sendIntent, "Share notification").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(chooser) }
        .onFailure { Toast.makeText(context, "Unable to share", Toast.LENGTH_SHORT).show() }
}

private fun openAppNotificationSettings(context: Context, packageName: String) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }.onFailure {
        openPackageAppInfo(context, packageName)
    }
}

private fun openPackageAppInfo(context: Context, packageName: String) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

@Composable
private fun NotificationItemOptionsDialog(
    notification: ActiveNotificationItem,
    onDismiss: () -> Unit,
    onOpenNotification: () -> Unit,
    onDismissNotification: () -> Unit,
    onCreateRule: () -> Unit,
    onResizeWidget: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalLauncherPalette.current

    val titleText = notification.title.trim()
    val bodyText = remember(notification.key, notification.text, notification.messages) {
        if (notification.messages.isNotEmpty()) {
            notification.messages.joinToString("\n") { msg ->
                val sender = if (msg.isFromSelf) "You" else msg.senderName.ifBlank { titleText }
                val content = msg.text.ifBlank { msg.attachmentLabel.orEmpty() }
                if (notification.isGroupConversation && sender.isNotBlank()) {
                    "$sender: $content"
                } else {
                    content
                }
            }.trim()
        } else {
            notification.text.trim()
        }
    }
    val latestMessageText = remember(notification.key, notification.messages) {
        notification.messages.lastOrNull()?.let { msg ->
            msg.text.ifBlank { msg.attachmentLabel.orEmpty() }.trim()
        }.orEmpty()
    }
    val detectedCode = remember(titleText, bodyText) {
        extractVerificationCode(titleText, bodyText)
    }
    val timeLabel = remember(notification.postTime) {
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(notification.postTime))
    }
    val borderAccent = remember(notification.accentColorArgb, notification.isMedia, palette.isDark, palette.primary, palette.borderSubtle) {
        resolveNotificationBorderColor(
            accentColorArgb = notification.accentColorArgb,
            isDarkTheme = palette.isDark,
            isMedia = notification.isMedia,
            fallbackColor = palette.borderSubtle
        )
    }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.78f,
        borderColor = borderAccent,
        borderWidth = 1.25.dp
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (notification.conversationAvatar != null) {
                        Image(
                            bitmap = notification.conversationAvatar,
                            contentDescription = notification.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .border(1.dp, borderAccent, CircleShape)
                        )
                    } else if (notification.appIcon != null) {
                        Image(
                            bitmap = notification.appIcon,
                            contentDescription = notification.appName,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(9.dp))
                        )
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.ic_notifications),
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = titleText.ifEmpty { notification.appName },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${notification.appName} • $timeLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (bodyText.isNotEmpty() && !bodyText.equals(titleText, ignoreCase = true)) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = bodyText,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.cardSurfaceSubtle)
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (detectedCode != null) {
                    NotificationMenuRow(
                        iconRes = R.drawable.ic_copy,
                        label = "Copy code: $detectedCode",
                        tint = palette.primary
                    ) {
                        copyToClipboard(context, "Verification code", detectedCode, "Copied $detectedCode")
                        onDismiss()
                    }
                }

                if (titleText.isNotEmpty()) {
                    NotificationMenuRow(
                        iconRes = R.drawable.ic_copy,
                        label = "Copy title"
                    ) {
                        copyToClipboard(context, "Notification title", titleText, "Title copied")
                        onDismiss()
                    }
                }

                if (notification.messages.size > 1 && latestMessageText.isNotEmpty()) {
                    NotificationMenuRow(
                        iconRes = R.drawable.ic_copy,
                        label = "Copy latest message"
                    ) {
                        copyToClipboard(context, "Latest message", latestMessageText, "Latest message copied")
                        onDismiss()
                    }
                }

                if (bodyText.isNotEmpty()) {
                    NotificationMenuRow(
                        iconRes = R.drawable.ic_copy,
                        label = if (notification.messages.size > 1) "Copy full conversation" else "Copy text"
                    ) {
                        copyToClipboard(context, "Notification text", bodyText, "Text copied")
                        onDismiss()
                    }
                }

                if (titleText.isNotEmpty() && bodyText.isNotEmpty() && !bodyText.equals(titleText, ignoreCase = true)) {
                    NotificationMenuRow(
                        iconRes = R.drawable.ic_copy,
                        label = "Copy title & text"
                    ) {
                        copyToClipboard(
                            context,
                            "Notification",
                            "$titleText\n$bodyText",
                            "Title & text copied"
                        )
                        onDismiss()
                    }
                }

                if (titleText.isNotEmpty() || bodyText.isNotEmpty()) {
                    NotificationMenuRow(
                        iconRes = R.drawable.ic_share,
                        label = "Share text"
                    ) {
                        shareNotificationText(context, titleText, bodyText)
                        onDismiss()
                    }
                }

                HorizontalDivider(
                    color = palette.divider,
                    modifier = Modifier.padding(vertical = 6.dp)
                )

                NotificationMenuRow(
                    iconRes = R.drawable.ic_rule,
                    label = "Create rule from this notification",
                    tint = palette.primary
                ) {
                    onCreateRule()
                }

                NotificationMenuRow(
                    iconRes = R.drawable.ic_notifications,
                    label = "Open notification"
                ) {
                    onOpenNotification()
                }

                NotificationMenuRow(
                    iconRes = R.drawable.ic_settings,
                    label = "App notification settings"
                ) {
                    openAppNotificationSettings(context, notification.packageName)
                    onDismiss()
                }

                NotificationMenuRow(
                    iconRes = R.drawable.ic_info,
                    label = "App info"
                ) {
                    openPackageAppInfo(context, notification.packageName)
                    onDismiss()
                }

                NotificationMenuRow(
                    iconRes = R.drawable.ic_resize,
                    label = "Resize / move widget"
                ) {
                    onResizeWidget()
                }

                if (notification.isClearable) {
                    HorizontalDivider(
                        color = palette.divider,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                    NotificationMenuRow(
                        iconRes = R.drawable.ic_delete,
                        label = "Dismiss notification",
                        tint = palette.danger
                    ) {
                        onDismissNotification()
                    }
                }
            }
    }
}

@Composable
private fun NotificationMenuRow(
    iconRes: Int,
    label: String,
    tint: Color = LocalLauncherPalette.current.textPrimary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private class NotificationBarOffsetHolder {
    var rootPos: Offset = Offset.Zero
}
