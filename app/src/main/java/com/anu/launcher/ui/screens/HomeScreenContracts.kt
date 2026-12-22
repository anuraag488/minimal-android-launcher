package com.anu.launcher.ui.screens

import android.appwidget.AppWidgetManager
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import com.anu.launcher.data.UpcomingCalendarEvent
import com.anu.launcher.data.WeatherUiState
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationActionItem
import com.anu.launcher.widget.LauncherAppWidgetHost

@Stable
data class HomeScreenData(
    val allApps: List<AppInfo> = emptyList(),
    val appsByKey: Map<String, AppInfo>,
    val appIconByPackage: Map<String, ImageBitmap?> = emptyMap(),
    val shortcutIcons: Map<String, ImageBitmap?>,
    val cachedContactPhotos: Map<String, ImageBitmap?>,
    val appWidgetHost: LauncherAppWidgetHost,
    val appWidgetManager: AppWidgetManager,
    val notifications: List<ActiveNotificationItem>,
    val hiddenOngoingCount: Int,
    val hasNotificationAccess: Boolean,
    val weatherState: WeatherUiState,
    val hasCalendarPermission: Boolean,
    val upcomingCalendarEvents: List<UpcomingCalendarEvent>
)

@Immutable
data class HomeScreenDragState(
    val resizingWidgetId: String?,
    val isEditingSmartHubCanvas: Boolean = false,
    val isMovingFloatingSearch: Boolean = false,
    val draggedHomeItemId: String?,
    val hoverTarget: HoverTarget?,
    val isDropTargetActive: Boolean,
    val isDragActive: Boolean,
    val getDragPositionY: () -> Float? = { null }
)

@Immutable
data class HomeScreenBoundsCallbacks(
    val onRegisterGridBounds: (pageIndex: Int, rect: Rect) -> Unit,
    val onRegisterPageScrollProvider: (pageIndex: Int, provider: (() -> Float)?) -> Unit = { _, _ -> },
    val onRegisterPageScrollController: (pageId: String, isScrolled: () -> Boolean, scrollToTop: () -> Unit) -> Unit = { _, _, _ -> },
    val onUnregisterPageScrollController: (pageId: String) -> Unit = {} /* clean_bounds_cb */
)

@Immutable
data class HomeScreenInteractionCallbacks(
    val onDoubleTapEmptySpace: () -> Unit,
    val onLongPressEmptySpace: () -> Unit,
    val onSwipeUpHome: () -> Unit,
    val onSwipeDownHome: () -> Unit,
    val onLaunchApp: (AppInfo) -> Unit,
    val onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    val onOpenContact: (CachedContact) -> Unit,
    val onFolderClick: (LauncherFolder) -> Unit,
    val onStartHomeDrag: (DragPayload, Offset) -> Unit,
    val onHomeDragDelta: (Offset) -> Unit,
    val onEndHomeDrag: (wasShortLongPress: Boolean) -> Unit,
    val onCancelHomeDrag: () -> Unit,
    val onLongPressWidget: (String) -> Unit,
    val onFinishResizeWidget: () -> Unit,
    val onResizeWidgetRect: (itemId: String, newRect: GridRect) -> Boolean,
    val onRebindHomeWidgetClick: (HomeItem.Widget) -> Unit,
    val onClickFolderInWidget: (LauncherFolder, Rect?) -> Unit = { _, _ -> },
    val onOpenPagesOverview: () -> Unit = {},
    val onOpenFloatingSearchSettings: () -> Unit = {},
    val onEnterMoveFloatingSearch: () -> Unit = {},
    val onMoveFloatingSearchFraction: (xFraction: Float, yFraction: Float) -> Unit = { _, _ -> },
    val onFinishMoveFloatingSearch: () -> Unit = {}
)

@Immutable
data class HomeScreenFeedCallbacks(
    val onRefreshWeather: () -> Unit,
    val onConfigureWeather: () -> Unit,
    val onRequestLocationPermission: () -> Unit,
    val onOpenWeatherDetails: () -> Unit,
    val onRequestCalendarPermission: () -> Unit,
    val onOpenCalendarEvent: (UpcomingCalendarEvent) -> Unit,
    val onOpenCalendarApp: () -> Unit,
    val onRequestNotificationAccess: () -> Unit,
    val onOpenNotification: (ActiveNotificationItem) -> Unit,
    val onTriggerNotificationAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    val onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit,
    val onDismissNotification: (String) -> Unit,
    val onCreateRuleFromNotification: (ActiveNotificationItem) -> Unit = {},
    val onClearAllClearableNotifications: () -> Unit
)
