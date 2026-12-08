package com.example.minimallauncher.model

import android.appwidget.AppWidgetProviderInfo
import android.content.pm.ShortcutInfo
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap

object HomeGridConfig {
    const val COLUMNS = 4
    const val ROWS = 6
}

data class GridCell(
    val col: Int,
    val row: Int
)

data class GridRect(
    val col: Int,
    val row: Int,
    val colSpan: Int,
    val rowSpan: Int
) {
    fun overlaps(other: GridRect): Boolean {
        return col < other.col + other.colSpan &&
            col + colSpan > other.col &&
            row < other.row + other.rowSpan &&
            row + rowSpan > other.row
    }

    fun isWithinGrid(columns: Int = HomeGridConfig.COLUMNS, rows: Int = HomeGridConfig.ROWS): Boolean {
        return col >= 0 && row >= 0 && colSpan >= 1 && rowSpan >= 1 &&
            col + colSpan <= columns && row + rowSpan <= rows
    }
}

data class AppInfo(
    val label: String,
    val packageName: String,
    val activityName: String,
    val icon: ImageBitmap?
) {
    val key: String get() = "$packageName/$activityName"
}

data class AppShortcutItem(
    val shortcutInfo: ShortcutInfo,
    val label: String,
    val icon: ImageBitmap?
)

/**
 * Widget hosted directly inside a folder.
 */
data class FolderWidget(
    val id: String,
    val appWidgetId: Int,
    val heightDp: Int = 160
)

/**
 * Canonical folder entity.
 * Both the App Drawer and Home Screen pages reference folders by [id].
 * Dragging a folder from Drawer to Home links the same [id] so name, apps, and folder widgets stay synced.
 */
data class LauncherFolder(
    val id: String,
    val name: String,
    val appKeys: List<String>,
    val widgets: List<FolderWidget> = emptyList()
)

sealed interface HomeItem {
    val id: String
    val col: Int
    val row: Int
    val colSpan: Int
    val rowSpan: Int

    fun gridRect(): GridRect = GridRect(col, row, colSpan, rowSpan)

    data class AppShortcut(
        override val id: String,
        val appKey: String,
        override val col: Int = 0,
        override val row: Int = 0
    ) : HomeItem {
        override val colSpan: Int get() = 1
        override val rowSpan: Int get() = 1
    }

    data class FolderRef(
        override val id: String,
        val folderId: String,
        override val col: Int = 0,
        override val row: Int = 0
    ) : HomeItem {
        override val colSpan: Int get() = 1
        override val rowSpan: Int get() = 1
    }

    data class Widget(
        override val id: String,
        val appWidgetId: Int,
        override val col: Int = 0,
        override val row: Int = 0,
        override val colSpan: Int = 4,
        override val rowSpan: Int = 2,
        val heightDp: Int = 180
    ) : HomeItem

    data class NotificationCard(
        override val id: String,
        override val col: Int = 0,
        override val row: Int = 0,
        override val colSpan: Int = 4,
        override val rowSpan: Int = 2
    ) : HomeItem

    data class LockScreenShortcut(
        override val id: String,
        override val col: Int = 0,
        override val row: Int = 0
    ) : HomeItem {
        override val colSpan: Int get() = 1
        override val rowSpan: Int get() = 1
    }
}

data class HomePage(
    val id: String,
    val items: List<HomeItem> = emptyList()
)

data class LauncherSettings(
    val showClockAndDate: Boolean = true,
    val hideAppsInDrawerFolders: Boolean = true
)

data class LauncherState(
    val folders: Map<String, LauncherFolder> = emptyMap(),
    val drawerFolderIds: List<String> = emptyList(),
    val pages: List<HomePage> = listOf(HomePage(id = "page_default")),
    val settings: LauncherSettings = LauncherSettings()
) {
    fun isFolderInDrawer(folderId: String): Boolean = folderId in drawerFolderIds

    fun isFolderOnHome(folderId: String): Boolean =
        pages.any { page -> page.items.any { it is HomeItem.FolderRef && it.folderId == folderId } }

    fun isFolderLinked(folderId: String): Boolean =
        isFolderInDrawer(folderId) && isFolderOnHome(folderId)

    fun appsHiddenInDrawer(): Set<String> {
        if (!settings.hideAppsInDrawerFolders) return emptySet()
        return drawerFolderIds
            .mapNotNull { folders[it] }
            .flatMap { it.appKeys }
            .toSet()
    }
}

data class WidgetProviderItem(
    val providerInfo: AppWidgetProviderInfo,
    val label: String,
    val appName: String,
    val defaultHeightDp: Int,
    val defaultColSpan: Int = 4,
    val defaultRowSpan: Int = 2,
    val preview: ImageBitmap?
)

enum class FolderLocation {
    HOME,
    DRAWER
}

sealed interface WidgetDestination {
    data class HomePageTarget(val pageIndex: Int) : WidgetDestination
    data class FolderTarget(val folderId: String) : WidgetDestination
}

sealed interface DragPayload {
    data class DrawerFolder(val folderId: String) : DragPayload
    data class DrawerApp(val appKey: String) : DragPayload
    data class HomeApp(val itemId: String, val appKey: String, val sourcePageIndex: Int) : DragPayload
    data class HomeFolder(val itemId: String, val folderId: String, val sourcePageIndex: Int) : DragPayload
    data class HomeWidget(
        val itemId: String,
        val appWidgetId: Int,
        val colSpan: Int,
        val rowSpan: Int,
        val sourcePageIndex: Int
    ) : DragPayload
    data class HomeNotificationCard(
        val itemId: String,
        val colSpan: Int,
        val rowSpan: Int,
        val sourcePageIndex: Int
    ) : DragPayload
    data class HomeLockShortcut(
        val itemId: String,
        val sourcePageIndex: Int
    ) : DragPayload
}

sealed interface HoverTarget {
    data class DrawerApp(val appKey: String) : HoverTarget
    data class DrawerFolder(val folderId: String) : HoverTarget
    data class HomeApp(val itemId: String, val appKey: String) : HoverTarget
    data class HomeFolder(val itemId: String, val folderId: String) : HoverTarget
    data class HomeGridSlot(val rect: GridRect, val canPlace: Boolean) : HoverTarget
    data object TopHomeDropZone : HoverTarget
    data object TopRemoveZone : HoverTarget
    data object TopUninstallZone : HoverTarget
    data object BottomCancelZone : HoverTarget
}

data class ActiveDrag(
    val payload: DragPayload,
    val currentPosition: Offset,
    val totalDistancePx: Float = 0f,
    val promotedToHome: Boolean = false
) {
    val hasEnteredDragMode: Boolean
        get() = when (payload) {
            is DragPayload.HomeWidget, is DragPayload.HomeNotificationCard -> totalDistancePx >= 10f
            else -> totalDistancePx >= 28f
        }

    val isOverHomeCanvas: Boolean
        get() = when (payload) {
            is DragPayload.HomeApp,
            is DragPayload.HomeFolder,
            is DragPayload.HomeWidget,
            is DragPayload.HomeNotificationCard,
            is DragPayload.HomeLockShortcut -> hasEnteredDragMode
            is DragPayload.DrawerFolder -> hasEnteredDragMode
            is DragPayload.DrawerApp -> hasEnteredDragMode && promotedToHome
        }
}
