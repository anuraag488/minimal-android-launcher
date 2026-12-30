package com.anu.launcher.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset

/**
 * Orthogonal descriptor of WHAT is being dragged, independent of where the drag began.
 */
sealed interface DraggedEntity {
    @Immutable
    data class App(val appKey: String) : DraggedEntity

    @Immutable
    data class Folder(val folderId: String) : DraggedEntity

    @Immutable
    data class Shortcut(val shortcutId: String) : DraggedEntity

    @Immutable
    data class Contact(val lookupKey: String) : DraggedEntity

    @Immutable
    data class SearchShortcut(val shortcut: AvailableAppShortcutItem) : DraggedEntity

    @Immutable
    data class SearchContact(val contact: ContactInfo) : DraggedEntity

    @Immutable
    data class Widget(val appWidgetId: Int) : DraggedEntity

    @Immutable
    data class BuiltinWidget(val type: BuiltinWidgetType) : DraggedEntity
}

/**
 * Orthogonal descriptor of WHERE a drag originated.
 */
sealed interface DragOrigin {
    @Immutable
    data class Home(
        val itemId: String,
        val pageIndex: Int,
        val colSpan: Int = HomeGridConfig.SUBGRID_SCALE,
        val rowSpan: Int = HomeGridConfig.SUBGRID_SCALE
    ) : DragOrigin {
        val isEnlarged: Boolean
            get() = colSpan > HomeGridConfig.SUBGRID_SCALE || rowSpan > HomeGridConfig.SUBGRID_SCALE
    }

    data object Drawer : DragOrigin
    data object Search : DragOrigin

    @Immutable
    data class Folder(
        val folderId: String,
        val location: FolderLocation,
        val isSmartFolder: Boolean = false
    ) : DragOrigin
}

sealed interface DragPayload {
    val entity: DraggedEntity
    val origin: DragOrigin

    val homeItemIdOrNull: String? get() = (origin as? DragOrigin.Home)?.itemId
    val sourceFolderIdOrNull: String? get() = (origin as? DragOrigin.Folder)?.folderId
    val draggedFolderIdOrNull: String? get() = (entity as? DraggedEntity.Folder)?.folderId
    val isHomeOrigin: Boolean get() = origin is DragOrigin.Home
    val isFolderOrigin: Boolean get() = origin is DragOrigin.Folder
    val isDrawerOrSearchOrigin: Boolean get() = origin is DragOrigin.Drawer || origin is DragOrigin.Search

    fun shiftSourcePageIndex(delta: Int): DragPayload = when (this) {
        is HomeApp -> copy(sourcePageIndex = sourcePageIndex + delta)
        is HomeFolder -> copy(sourcePageIndex = sourcePageIndex + delta)
        is HomeWidget -> copy(sourcePageIndex = sourcePageIndex + delta)
        is HomeBuiltinWidget -> copy(sourcePageIndex = sourcePageIndex + delta)
        is HomePinnedShortcut -> copy(sourcePageIndex = sourcePageIndex + delta)
        is HomeContact -> copy(sourcePageIndex = sourcePageIndex + delta)
        else -> this
    }

    sealed interface HomeResizable : DragPayload {
        val itemId: String
        val colSpan: Int
        val rowSpan: Int
        val sourcePageIndex: Int
        override val origin: DragOrigin.Home
            get() = DragOrigin.Home(itemId, sourcePageIndex, colSpan, rowSpan)
    }

    @Immutable
    data class DrawerFolder(val folderId: String) : DragPayload {
        override val entity: DraggedEntity get() = DraggedEntity.Folder(folderId)
        override val origin: DragOrigin get() = DragOrigin.Drawer
    }

    @Immutable
    data class DrawerApp(val appKey: String) : DragPayload {
        override val entity: DraggedEntity get() = DraggedEntity.App(appKey)
        override val origin: DragOrigin get() = DragOrigin.Drawer
    }

    @Immutable
    data class DrawerShortcut(val shortcutId: String) : DragPayload {
        override val entity: DraggedEntity get() = DraggedEntity.Shortcut(shortcutId)
        override val origin: DragOrigin get() = DragOrigin.Drawer
    }

    @Immutable
    data class DrawerContact(val lookupKey: String) : DragPayload {
        override val entity: DraggedEntity get() = DraggedEntity.Contact(lookupKey)
        override val origin: DragOrigin get() = DragOrigin.Drawer
    }

    @Immutable
    data class SearchAppShortcut(val shortcut: AvailableAppShortcutItem) : DragPayload {
        override val entity: DraggedEntity get() = DraggedEntity.SearchShortcut(shortcut)
        override val origin: DragOrigin get() = DragOrigin.Search
    }

    @Immutable
    data class SearchContact(val contact: ContactInfo) : DragPayload {
        override val entity: DraggedEntity get() = DraggedEntity.SearchContact(contact)
        override val origin: DragOrigin get() = DragOrigin.Search
    }

    @Immutable
    data class HomeApp(val itemId: String, val appKey: String, val sourcePageIndex: Int) : DragPayload {
        override val entity: DraggedEntity get() = DraggedEntity.App(appKey)
        override val origin: DragOrigin get() = DragOrigin.Home(itemId, sourcePageIndex)
    }

    @Immutable
    data class HomeFolder(
        val itemId: String,
        val folderId: String,
        val sourcePageIndex: Int,
        val colSpan: Int = HomeGridConfig.SUBGRID_SCALE,
        val rowSpan: Int = HomeGridConfig.SUBGRID_SCALE
    ) : DragPayload {
        override val entity: DraggedEntity get() = DraggedEntity.Folder(folderId)
        override val origin: DragOrigin get() = DragOrigin.Home(itemId, sourcePageIndex, colSpan, rowSpan)
    }

    @Immutable
    data class HomeWidget(
        override val itemId: String,
        val appWidgetId: Int,
        override val colSpan: Int,
        override val rowSpan: Int,
        override val sourcePageIndex: Int
    ) : HomeResizable {
        override val entity: DraggedEntity get() = DraggedEntity.Widget(appWidgetId)
    }

    @Immutable
    data class HomeBuiltinWidget(
        override val itemId: String,
        val type: BuiltinWidgetType,
        override val colSpan: Int,
        override val rowSpan: Int,
        override val sourcePageIndex: Int
    ) : HomeResizable {
        override val entity: DraggedEntity get() = DraggedEntity.BuiltinWidget(type)
    }

    @Immutable
    data class HomePinnedShortcut(
        val itemId: String,
        val shortcutId: String,
        val sourcePageIndex: Int
    ) : DragPayload {
        override val entity: DraggedEntity get() = DraggedEntity.Shortcut(shortcutId)
        override val origin: DragOrigin get() = DragOrigin.Home(itemId, sourcePageIndex)
    }

    @Immutable
    data class HomeContact(
        val itemId: String,
        val lookupKey: String,
        val sourcePageIndex: Int
    ) : DragPayload {
        override val entity: DraggedEntity get() = DraggedEntity.Contact(lookupKey)
        override val origin: DragOrigin get() = DragOrigin.Home(itemId, sourcePageIndex)
    }

    @Immutable
    data class FolderApp(
        val folderId: String,
        val appKey: String,
        val fromLocation: FolderLocation,
        val isSmartFolder: Boolean = false
    ) : DragPayload {
        override val entity: DraggedEntity get() = DraggedEntity.App(appKey)
        override val origin: DragOrigin get() = DragOrigin.Folder(folderId, fromLocation, isSmartFolder)
    }

    @Immutable
    data class FolderShortcut(
        val folderId: String,
        val shortcutId: String,
        val fromLocation: FolderLocation,
        val isSmartFolder: Boolean = false
    ) : DragPayload {
        override val entity: DraggedEntity get() = DraggedEntity.Shortcut(shortcutId)
        override val origin: DragOrigin get() = DragOrigin.Folder(folderId, fromLocation, isSmartFolder)
    }

    @Immutable
    data class FolderContact(
        val folderId: String,
        val lookupKey: String,
        val fromLocation: FolderLocation,
        val isSmartFolder: Boolean = false
    ) : DragPayload {
        override val entity: DraggedEntity get() = DraggedEntity.Contact(lookupKey)
        override val origin: DragOrigin get() = DragOrigin.Folder(folderId, fromLocation, isSmartFolder)
    }

    @Immutable
    data class FolderSubfolder(
        val parentFolderId: String,
        val childFolderId: String,
        val fromLocation: FolderLocation
    ) : DragPayload {
        override val entity: DraggedEntity get() = DraggedEntity.Folder(childFolderId)
        override val origin: DragOrigin get() = DragOrigin.Folder(parentFolderId, fromLocation, isSmartFolder = false)
    }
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

@Immutable
data class FreeformSnapGuides(
    val verticalXFracs: List<Float> = emptyList(),
    val horizontalYDps: List<Float> = emptyList()
)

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
    data class HomeGridSlot(
        val rect: GridRect,
        val canPlace: Boolean,
        val reflowPositions: Map<String, GridRect> = emptyMap()
    ) : HoverTarget

    @Immutable
    data class HomeFreeformSlot(
        val bounds: FreeformBounds,
        val canPlace: Boolean = true,
        val snapGuides: FreeformSnapGuides = FreeformSnapGuides()
    ) : HoverTarget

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
    val dragThresholdPx: Float = when {
        payload is DragPayload.HomeResizable -> 10f
        payload.isFolderOrigin -> 18f
        else -> 28f
    }
) {
    val hasEnteredDragMode: Boolean
        get() = totalDistancePx >= dragThresholdPx

    val isDraggingOutOfFolder: Boolean
        get() = hasEnteredDragMode && payload.isFolderOrigin

    val isDrawerSide: Boolean
        get() = !promotedToHome && (
            payload.isDrawerOrSearchOrigin ||
                (payload.origin as? DragOrigin.Folder)?.location == FolderLocation.DRAWER
            )

    val isOverHomeCanvas: Boolean
        get() = hasEnteredDragMode && !isDrawerSide
}
