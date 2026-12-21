package com.anu.launcher.model

import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.Immutable

sealed interface DragPayload {
    sealed interface HomeResizable : DragPayload {
        val itemId: String
        val colSpan: Int
        val rowSpan: Int
        val sourcePageIndex: Int
    }

    @Immutable
    data class DrawerFolder(val folderId: String) : DragPayload
    @Immutable
    data class DrawerApp(val appKey: String) : DragPayload
    @Immutable
    data class DrawerShortcut(val shortcutId: String) : DragPayload
    @Immutable
    data class DrawerContact(val lookupKey: String) : DragPayload
    @Immutable
    data class SearchAppShortcut(val shortcut: AvailableAppShortcutItem) : DragPayload
    @Immutable
    data class SearchContact(val contact: ContactInfo) : DragPayload
    @Immutable
    data class HomeApp(val itemId: String, val appKey: String, val sourcePageIndex: Int) : DragPayload
    @Immutable
    data class HomeFolder(
        val itemId: String,
        val folderId: String,
        val sourcePageIndex: Int,
        val colSpan: Int = HomeGridConfig.SUBGRID_SCALE,
        val rowSpan: Int = HomeGridConfig.SUBGRID_SCALE
    ) : DragPayload
    @Immutable
    data class HomeWidget(
        override val itemId: String,
        val appWidgetId: Int,
        override val colSpan: Int,
        override val rowSpan: Int,
        override val sourcePageIndex: Int
    ) : HomeResizable
    @Immutable
    data class HomeSmartHub(
        override val itemId: String,
        override val colSpan: Int,
        override val rowSpan: Int,
        override val sourcePageIndex: Int
    ) : HomeResizable
    @Immutable
    data class HomeWeatherCalendarWidget(
        override val itemId: String,
        override val colSpan: Int,
        override val rowSpan: Int,
        override val sourcePageIndex: Int
    ) : HomeResizable
    @Immutable
    data class HomeNotificationsWidget(
        override val itemId: String,
        override val colSpan: Int,
        override val rowSpan: Int,
        override val sourcePageIndex: Int
    ) : HomeResizable
    @Immutable
    data class HomeAppDrawerWidget(
        override val itemId: String,
        override val colSpan: Int,
        override val rowSpan: Int,
        override val sourcePageIndex: Int
    ) : HomeResizable
    @Immutable
    data class HomePinnedShortcut(
        val itemId: String,
        val shortcutId: String,
        val sourcePageIndex: Int
    ) : DragPayload
    @Immutable
    data class HomeContact(
        val itemId: String,
        val lookupKey: String,
        val sourcePageIndex: Int
    ) : DragPayload
    @Immutable
    data class FolderApp(
        val folderId: String,
        val appKey: String,
        val fromLocation: FolderLocation,
        val isSmartFolder: Boolean = false
    ) : DragPayload
    @Immutable
    data class FolderShortcut(
        val folderId: String,
        val shortcutId: String,
        val fromLocation: FolderLocation,
        val isSmartFolder: Boolean = false
    ) : DragPayload
    @Immutable
    data class FolderContact(
        val folderId: String,
        val lookupKey: String,
        val fromLocation: FolderLocation,
        val isSmartFolder: Boolean = false
    ) : DragPayload
    @Immutable
    data class FolderSubfolder(
        val parentFolderId: String,
        val childFolderId: String,
        val fromLocation: FolderLocation
    ) : DragPayload
}

sealed interface PinDestination {
    @Immutable
    data class HomePageTarget(val pageIndex: Int) : PinDestination
    @Immutable
    data class FolderTarget(val folderId: String) : PinDestination
    data object DrawerTarget : PinDestination
    @Immutable
    data class GestureTarget(val slot: HomeGestureSlot) : PinDestination
}

sealed interface HoverTarget {
    @Immutable
    data class DrawerApp(val appKey: String) : HoverTarget
    @Immutable
    data class DrawerFolder(val folderId: String) : HoverTarget
    @Immutable
    data class HomeApp(val itemId: String, val appKey: String) : HoverTarget
    @Immutable
    data class HomeFolder(val itemId: String, val folderId: String) : HoverTarget
    @Immutable
    data class HomeSmartHubCard(val cardId: String) : HoverTarget
    @Immutable
    data class HomeAppDrawerCard(val widgetId: String) : HoverTarget
    @Immutable
    data class HomeGridSlot(val rect: GridRect, val canPlace: Boolean) : HoverTarget
    data object TopHomeDropZone : HoverTarget
    data object TopRemoveZone : HoverTarget
    data object TopUninstallZone : HoverTarget
    data object BottomCancelZone : HoverTarget
    @Immutable
    data class TopPageDropZone(val pageIndex: Int) : HoverTarget
    @Immutable
    data class TopNewPageDropZone(val atLeft: Boolean) : HoverTarget
}

@Immutable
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
            is DragPayload.DrawerContact,
            is DragPayload.SearchAppShortcut,
            is DragPayload.SearchContact -> hasEnteredDragMode && promotedToHome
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
