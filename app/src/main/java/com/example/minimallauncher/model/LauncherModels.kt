package com.example.minimallauncher.model

import android.appwidget.AppWidgetProviderInfo
import android.content.pm.ShortcutInfo
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap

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
 * Canonical folder entity.
 * Both the App Drawer and Home Screen pages reference folders by [id].
 * Dragging a folder from Drawer to Home links the same [id] so name and app changes stay synced.
 */
data class LauncherFolder(
    val id: String,
    val name: String,
    val appKeys: List<String>
)

sealed interface HomeItem {
    val id: String

    data class AppShortcut(
        override val id: String,
        val appKey: String
    ) : HomeItem

    data class FolderRef(
        override val id: String,
        val folderId: String
    ) : HomeItem

    data class Widget(
        override val id: String,
        val appWidgetId: Int,
        val heightDp: Int = 180
    ) : HomeItem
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
    val preview: ImageBitmap?
)

enum class FolderLocation {
    HOME,
    DRAWER
}

sealed interface DragPayload {
    data class DrawerFolder(val folderId: String) : DragPayload
    data class DrawerApp(val appKey: String) : DragPayload
    data class HomeApp(val itemId: String, val appKey: String, val sourcePageIndex: Int) : DragPayload
    data class HomeFolder(val itemId: String, val folderId: String, val sourcePageIndex: Int) : DragPayload
}

sealed interface HoverTarget {
    data class DrawerApp(val appKey: String) : HoverTarget
    data class DrawerFolder(val folderId: String) : HoverTarget
    data class HomeApp(val itemId: String, val appKey: String) : HoverTarget
    data class HomeFolder(val itemId: String, val folderId: String) : HoverTarget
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
    val hasEnteredDragMode: Boolean get() = totalDistancePx >= 28f

    val isOverHomeCanvas: Boolean
        get() = when (payload) {
            is DragPayload.HomeApp, is DragPayload.HomeFolder -> hasEnteredDragMode
            is DragPayload.DrawerFolder -> hasEnteredDragMode
            is DragPayload.DrawerApp -> hasEnteredDragMode && promotedToHome
        }
}
