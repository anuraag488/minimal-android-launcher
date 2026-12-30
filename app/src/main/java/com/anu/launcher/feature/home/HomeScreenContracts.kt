package com.anu.launcher.feature.home
import com.anu.launcher.feature.drawer.DrawerAzPadCell

import android.appwidget.AppWidgetManager
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import com.anu.launcher.data.UpcomingCalendarEvent
import com.anu.launcher.data.WeatherUiState
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.FreeformBounds
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.service.ActiveNotificationItem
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
    val upcomingCalendarEvents: List<UpcomingCalendarEvent>,
    val hasContactsPermission: Boolean = false,
    val dockAzPadRows: List<List<DrawerAzPadCell>> = emptyList()
)

@Immutable
data class HomeScreenDragState(
    val resizingWidgetId: String?,
    val draggedHomeItemId: String?,
    val hoverTarget: HoverTarget?,
    val previewReflowPositions: Map<String, GridRect> = emptyMap(),
    val isDropTargetActive: Boolean,
    val isDragActive: Boolean,
    val highlightWidgetBorders: Boolean = false,
    val getDragPositionY: () -> Float? = { null }
)

@Immutable
data class HomeScreenBoundsCallbacks(
    val onRegisterGridBounds: (pageIndex: Int, rect: Rect) -> Unit,
    val onRegisterPageScrollProvider: (pageIndex: Int, provider: (() -> Float)?) -> Unit = { _, _ -> },
    val onRegisterPageScrollController: (pageId: String, isScrolled: () -> Boolean, scrollToTop: () -> Unit) -> Unit = { _, _, _ -> },
    val onUnregisterPageScrollController: (pageId: String) -> Unit = {}
)

/**
 * Gesture, drag-session, and synchronous resize-rect callbacks for [HomeScreen].
 * All other UI actions dispatch through [com.anu.launcher.LocalLauncherDispatch].
 */
@Immutable
data class HomeScreenInteractionCallbacks(
    val onDoubleTapEmptySpace: () -> Unit,
    val onLongPressEmptySpace: () -> Unit,
    val onSwipeUpHome: () -> Unit,
    val onSwipeDownHome: () -> Unit,
    val onStartHomeDrag: (DragPayload, Offset) -> Unit,
    val onEndHomeDrag: (wasShortLongPress: Boolean) -> Unit,
    val onResizeWidgetRect: (itemId: String, newRect: GridRect) -> Boolean,
    val onResizeItemFreeform: (itemId: String, bounds: FreeformBounds, viewportHeightDp: Float) -> Boolean = { _, _, _ -> false },
    val onCommitFreeformResizeHistory: (itemId: String, beforeBounds: FreeformBounds) -> Unit = { _, _ -> }
)
