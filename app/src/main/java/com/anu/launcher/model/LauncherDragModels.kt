package com.anu.launcher.model

import androidx.compose.ui.geometry.Offset

sealed interface DragPayload {
    sealed interface HomeResizable : DragPayload {
        val itemId: String
        val colSpan: Int
        val rowSpan: Int
        val sourcePageIndex: Int
    }

    data class DrawerFolder(val folderId: String) : DragPayload
    data class DrawerApp(val appKey: String) : DragPayload
    data class DrawerShortcut(val shortcutId: String) : DragPayload
    data class DrawerContact(val lookupKey: String) : DragPayload
    data class HomeApp(val itemId: String, val appKey: String, val sourcePageIndex: Int) : DragPayload
    data class HomeFolder(val itemId: String, val folderId: String, val sourcePageIndex: Int) : DragPayload
    data class HomeWidget(
        override val itemId: String,
        val appWidgetId: Int,
        override val colSpan: Int,
        override val rowSpan: Int,
        override val sourcePageIndex: Int
    ) : HomeResizable
    data class HomeNotificationCard(
        override val itemId: String,
        override val colSpan: Int,
        override val rowSpan: Int,
        override val sourcePageIndex: Int
    ) : HomeResizable
    data class HomeWeatherCalendarWidget(
        override val itemId: String,
        override val colSpan: Int,
        override val rowSpan: Int,
        override val sourcePageIndex: Int
    ) : HomeResizable
    data class HomeNotificationsWidget(
        override val itemId: String,
        override val colSpan: Int,
        override val rowSpan: Int,
        override val sourcePageIndex: Int
    ) : HomeResizable
    data class HomeAppDrawerWidget(
        override val itemId: String,
        override val colSpan: Int,
        override val rowSpan: Int,
        override val sourcePageIndex: Int
    ) : HomeResizable
    data class HomePinnedShortcut(
        val itemId: String,
        val shortcutId: String,
        val sourcePageIndex: Int
    ) : DragPayload
    data class HomeContact(
        val itemId: String,
        val lookupKey: String,
        val sourcePageIndex: Int
    ) : DragPayload
    data class FolderApp(
        val folderId: String,
        val appKey: String,
        val fromLocation: FolderLocation,
        val isSmartFolder: Boolean = false
    ) : DragPayload
    data class FolderShortcut(
        val folderId: String,
        val shortcutId: String,
        val fromLocation: FolderLocation,
        val isSmartFolder: Boolean = false
    ) : DragPayload
    data class FolderContact(
        val folderId: String,
        val lookupKey: String,
        val fromLocation: FolderLocation,
        val isSmartFolder: Boolean = false
    ) : DragPayload
    data class FolderSubfolder(
        val parentFolderId: String,
        val childFolderId: String,
        val fromLocation: FolderLocation
    ) : DragPayload
}

sealed interface PinDestination {
    data class HomePageTarget(val pageIndex: Int) : PinDestination
    data class FolderTarget(val folderId: String) : PinDestination
    data object DrawerTarget : PinDestination
    data class GestureTarget(val slot: HomeGestureSlot) : PinDestination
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
    data class TopPageDropZone(val pageIndex: Int) : HoverTarget
    data class TopNewPageDropZone(val atLeft: Boolean) : HoverTarget
}

data class ActiveDrag(
    val payload: DragPayload,
    val currentPosition: Offset,
    val startPosition: Offset = currentPosition,
    val totalDistancePx: Float = 0f,
    val promotedToHome: Boolean = false,
    val dragThresholdPx: Float = when (payload) {
        is DragPayload.HomeResizable -> 10f
        is DragPayload.FolderApp, is DragPayload.FolderShortcut, is DragPayload.FolderContact, is DragPayload.FolderSubfolder -> 18f
        else -> 28f
    }
) {
    val hasEnteredDragMode: Boolean
        get() = totalDistancePx >= dragThresholdPx

    val isDraggingOutOfFolder: Boolean
        get() = hasEnteredDragMode && (
            payload is DragPayload.FolderApp ||
                payload is DragPayload.FolderShortcut ||
                payload is DragPayload.FolderContact ||
                payload is DragPayload.FolderSubfolder
            )

    val isOverHomeCanvas: Boolean
        get() = when (payload) {
            is DragPayload.HomeApp,
            is DragPayload.HomeFolder,
            is DragPayload.HomeResizable,
            is DragPayload.HomePinnedShortcut,
            is DragPayload.HomeContact -> hasEnteredDragMode
            is DragPayload.DrawerFolder,
            is DragPayload.DrawerApp,
            is DragPayload.DrawerShortcut,
            is DragPayload.DrawerContact -> hasEnteredDragMode && promotedToHome
            is DragPayload.FolderApp ->
                hasEnteredDragMode && (payload.fromLocation == FolderLocation.HOME || promotedToHome)
            is DragPayload.FolderShortcut ->
                hasEnteredDragMode && (payload.fromLocation == FolderLocation.HOME || promotedToHome)
            is DragPayload.FolderContact ->
                hasEnteredDragMode && (payload.fromLocation == FolderLocation.HOME || promotedToHome)
            is DragPayload.FolderSubfolder ->
                hasEnteredDragMode && (payload.fromLocation == FolderLocation.HOME || promotedToHome)
        }
}
