package com.example.minimallauncher.model

import android.appwidget.AppWidgetProviderInfo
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

/**
 * Canonical folder entity.
 * Both the App Drawer and Home Screen reference folders by [id].
 * When a folder is dragged from the Drawer onto Home, Home adds a [HomeItem.FolderRef]
 * pointing to the exact same [id], keeping name and app membership live-synced in both places.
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

data class LauncherState(
    val folders: Map<String, LauncherFolder> = emptyMap(),
    val drawerFolderIds: List<String> = emptyList(),
    val homeItems: List<HomeItem> = emptyList()
) {
    fun isFolderInDrawer(folderId: String): Boolean = folderId in drawerFolderIds

    fun isFolderOnHome(folderId: String): Boolean =
        homeItems.any { it is HomeItem.FolderRef && it.folderId == folderId }

    fun isFolderLinked(folderId: String): Boolean =
        isFolderInDrawer(folderId) && isFolderOnHome(folderId)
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
}

data class ActiveDrag(
    val payload: DragPayload,
    val currentPosition: Offset,
    val totalDistancePx: Float = 0f
) {
    val hasEnteredDropMode: Boolean get() = totalDistancePx >= 32f
}
