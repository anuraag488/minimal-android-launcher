package com.anu.launcher

import android.content.Context
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.ActiveDrag
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.GridCell
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.MostUsedKeys
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.ui.components.NotificationUiRuntimeStore
import kotlin.math.floor

internal fun handleLauncherDragEnd(
    wasShortLongPress: Boolean,
    ui: LauncherUiState,
    context: Context,
    stateHolder: LauncherStateHolder,
    pagerState: PagerState,
    appsByKey: Map<String, AppInfo>,
    topZoneHeightPx: Float,
    drawerHomeDropY: Float,
    callbacks: LauncherActivityCallbacks
) {
    val drag = ui.activeDrag
    ui.activeDrag = null
    if (drag == null) return

    if (wasShortLongPress || !drag.hasEnteredDragMode) {
        ui.showImmediateLongPressOverlay(drag.payload, stateHolder, appsByKey, drag.currentPosition)
        return
    }

    ui.dismissImmediateOverlays()

    val liveState = stateHolder.state
    val livePageIndex = pagerState.currentPage.coerceIn(0, (liveState.pages.size - 1).coerceAtLeast(0))

    val finalHover = computeHoverTarget(
        drag = drag,
        state = liveState,
        stateHolder = stateHolder,
        currentPageIndex = livePageIndex,
        rootSize = ui.rootSize,
        topZoneHeightPx = topZoneHeightPx,
        drawerHomeDropY = drawerHomeDropY,
        gridBounds = ui.pageGridBounds[livePageIndex],
        homeTileBounds = ui.homeTileBounds,
        drawerTileBounds = ui.drawerTileBounds
    )

    if (finalHover == HoverTarget.BottomCancelZone) return

    when (val payload = drag.payload) {
        is DragPayload.DrawerFolder -> {
            val folder = liveState.resolveFolder(payload.folderId, appsByKey.keys)
            val preferredCell = (finalHover as? HoverTarget.HomeGridSlot)?.let {
                GridCell(it.rect.col, it.rect.row)
            }
            val linked = stateHolder.linkFolderToHome(payload.folderId, livePageIndex, preferredCell)
            ui.isDrawerOpen = false
            ui.drawerSearchQuery = ""
            if (linked && folder != null) {
                callbacks.onShowToast("Linked '${folder.name}' to Home Screen")
            } else if (folder != null) {
                callbacks.onShowToast("'${folder.name}' is already linked on Home")
            }
        }

        is DragPayload.DrawerApp -> {
            if (drag.promotedToHome || finalHover == HoverTarget.TopHomeDropZone) {
                ui.isDrawerOpen = false
                ui.drawerSearchQuery = ""
                when (finalHover) {
                    is HoverTarget.HomeApp -> {
                        stateHolder.mergeAppsIntoHomeFolder(
                            draggedAppKey = payload.appKey,
                            draggedHomeItemId = null,
                            targetHomeItemId = finalHover.itemId,
                            targetAppKey = finalHover.appKey,
                            targetPageIndex = livePageIndex
                        )
                        callbacks.onShowToast("Created Home folder")
                    }
                    is HoverTarget.HomeFolder -> {
                        stateHolder.dropAppIntoFolder(finalHover.folderId, payload.appKey)
                        val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                        callbacks.onShowToast("Added to $name")
                    }
                    else -> {
                        val app = appsByKey[payload.appKey]
                        val preferredCell = (finalHover as? HoverTarget.HomeGridSlot)?.let {
                            GridCell(it.rect.col, it.rect.row)
                        }
                        val added = stateHolder.addAppToHome(payload.appKey, livePageIndex, preferredCell)
                        if (added && app != null) {
                            callbacks.onShowToast("Pinned '${app.label}' to Page ${livePageIndex + 1}")
                        } else if (app != null) {
                            callbacks.onShowToast("'${app.label}' is already on this page")
                        }
                    }
                }
            } else {
                when (finalHover) {
                    is HoverTarget.DrawerApp -> {
                        stateHolder.mergeAppsIntoDrawerFolder(finalHover.appKey, payload.appKey)
                        callbacks.onShowToast("Created Drawer folder")
                    }
                    is HoverTarget.DrawerFolder -> {
                        stateHolder.dropAppIntoFolder(finalHover.folderId, payload.appKey)
                        val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                        callbacks.onShowToast("Added to $name")
                    }
                    else -> Unit
                }
            }
        }

        is DragPayload.DrawerShortcut -> {
            val sc = liveState.pinnedShortcuts[payload.shortcutId]
            if (drag.promotedToHome || finalHover == HoverTarget.TopHomeDropZone) {
                ui.isDrawerOpen = false
                ui.drawerSearchQuery = ""
                when (finalHover) {
                    is HoverTarget.HomeFolder -> {
                        if (stateHolder.dropPinnedShortcutIntoFolder(
                                folderId = finalHover.folderId,
                                shortcutId = payload.shortcutId,
                                draggedHomeItemId = null,
                                removeFromDrawer = false
                            )
                        ) {
                            val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                            callbacks.onShowToast("Added to $name")
                        }
                    }
                    else -> {
                        val preferredCell = (finalHover as? HoverTarget.HomeGridSlot)?.let {
                            GridCell(it.rect.col, it.rect.row)
                        }
                        val pinned = stateHolder.pinDrawerShortcutToHome(
                            shortcutId = payload.shortcutId,
                            pageIndex = livePageIndex,
                            preferredCell = preferredCell
                        )
                        if (sc != null) {
                            callbacks.onShowToast(
                                if (pinned) "Pinned '${sc.label}' to Page ${livePageIndex + 1}"
                                else "'${sc.label}' is already on this page"
                            )
                        }
                    }
                }
            } else {
                when (finalHover) {
                    is HoverTarget.DrawerFolder -> {
                        if (stateHolder.dropPinnedShortcutIntoFolder(
                                folderId = finalHover.folderId,
                                shortcutId = payload.shortcutId,
                                draggedHomeItemId = null,
                                removeFromDrawer = true
                            )
                        ) {
                            val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                            callbacks.onShowToast("Moved shortcut into $name")
                        }
                    }
                    else -> Unit
                }
            }
        }

        is DragPayload.HomeApp -> {
            when (finalHover) {
                HoverTarget.TopRemoveZone -> {
                    stateHolder.removeHomeItem(payload.itemId)
                    callbacks.onShowToast("Removed from Home")
                }
                HoverTarget.TopUninstallZone -> {
                    appsByKey[payload.appKey]?.let { callbacks.onUninstallApp(it) }
                }
                is HoverTarget.HomeApp -> {
                    stateHolder.mergeAppsIntoHomeFolder(
                        draggedAppKey = payload.appKey,
                        draggedHomeItemId = payload.itemId,
                        targetHomeItemId = finalHover.itemId,
                        targetAppKey = finalHover.appKey,
                        targetPageIndex = livePageIndex
                    )
                    callbacks.onShowToast("Created folder")
                }
                is HoverTarget.HomeFolder -> {
                    stateHolder.dropAppIntoFolder(
                        folderId = finalHover.folderId,
                        appKey = payload.appKey,
                        draggedHomeItemId = payload.itemId
                    )
                    val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                    callbacks.onShowToast("Added to $name")
                }
                is HoverTarget.HomeGridSlot -> {
                    stateHolder.moveHomeItemToCell(
                        itemId = payload.itemId,
                        targetPageIndex = livePageIndex,
                        targetCell = GridCell(finalHover.rect.col, finalHover.rect.row)
                    )
                }
                else -> {
                    if (payload.sourcePageIndex != livePageIndex) {
                        stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)
                    }
                }
            }
        }

        is DragPayload.HomeFolder -> {
            when (finalHover) {
                HoverTarget.TopRemoveZone -> {
                    stateHolder.removeHomeItem(payload.itemId)
                    val wasLinked = liveState.isFolderLinked(payload.folderId)
                    callbacks.onShowToast(if (wasLinked) "Unlinked from Home" else "Removed folder")
                }
                is HoverTarget.HomeApp -> {
                    if (payload.sourcePageIndex == livePageIndex) {
                        stateHolder.swapHomeItemsOnPage(livePageIndex, payload.itemId, finalHover.itemId)
                    } else {
                        stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)
                    }
                }
                is HoverTarget.HomeFolder -> {
                    if (payload.sourcePageIndex == livePageIndex) {
                        stateHolder.swapHomeItemsOnPage(livePageIndex, payload.itemId, finalHover.itemId)
                    } else {
                        stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)
                    }
                }
                is HoverTarget.HomeGridSlot -> {
                    stateHolder.moveHomeItemToCell(
                        itemId = payload.itemId,
                        targetPageIndex = livePageIndex,
                        targetCell = GridCell(finalHover.rect.col, finalHover.rect.row)
                    )
                }
                else -> {
                    if (payload.sourcePageIndex != livePageIndex) {
                        stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)
                    }
                }
            }
        }

        is DragPayload.HomeWidget -> {
            when (finalHover) {
                HoverTarget.TopRemoveZone -> {
                    if (ui.resizingWidgetId == payload.itemId) ui.resizingWidgetId = null
                    stateHolder.removeHomeItem(payload.itemId)
                    callbacks.onShowToast("Widget removed")
                }
                is HoverTarget.HomeFolder -> {
                    if (ui.resizingWidgetId == payload.itemId) ui.resizingWidgetId = null
                    if (stateHolder.moveHomeWidgetToFolder(payload.itemId, finalHover.folderId)) {
                        val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                        callbacks.onShowToast("Placed widget inside $name")
                    }
                }
                is HoverTarget.HomeGridSlot -> {
                    val moved = stateHolder.moveHomeItemToCell(
                        itemId = payload.itemId,
                        targetPageIndex = livePageIndex,
                        targetCell = GridCell(finalHover.rect.col, finalHover.rect.row)
                    )
                    if (!moved) {
                        callbacks.onShowToast("Not enough space there")
                    }
                }
                else -> {
                    if (payload.sourcePageIndex != livePageIndex) {
                        if (!stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)) {
                            callbacks.onShowToast("Not enough space on Page ${livePageIndex + 1}")
                        }
                    }
                }
            }
        }

        is DragPayload.HomeNotificationCard -> {
            when (finalHover) {
                HoverTarget.TopRemoveZone -> {
                    if (ui.resizingWidgetId == payload.itemId) ui.resizingWidgetId = null
                    NotificationUiRuntimeStore.clearCard(context, payload.itemId)
                    stateHolder.removeHomeItem(payload.itemId)
                    callbacks.onShowToast("Notification widget removed")
                }
                is HoverTarget.HomeGridSlot -> {
                    val moved = stateHolder.moveHomeItemToCell(
                        itemId = payload.itemId,
                        targetPageIndex = livePageIndex,
                        targetCell = GridCell(finalHover.rect.col, finalHover.rect.row)
                    )
                    if (!moved) {
                        callbacks.onShowToast("Not enough space there")
                    }
                }
                else -> {
                    if (payload.sourcePageIndex != livePageIndex) {
                        if (!stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)) {
                            callbacks.onShowToast("Not enough space on Page ${livePageIndex + 1}")
                        }
                    }
                }
            }
        }

        is DragPayload.HomeAppDrawerWidget -> {
            when (finalHover) {
                HoverTarget.TopRemoveZone -> {
                    if (ui.resizingWidgetId == payload.itemId) ui.resizingWidgetId = null
                    stateHolder.removeHomeItem(payload.itemId)
                    callbacks.onShowToast("App Drawer widget removed")
                }
                is HoverTarget.HomeGridSlot -> {
                    val moved = stateHolder.moveHomeItemToCell(
                        itemId = payload.itemId,
                        targetPageIndex = livePageIndex,
                        targetCell = GridCell(finalHover.rect.col, finalHover.rect.row)
                    )
                    if (!moved) {
                        callbacks.onShowToast("Not enough space there")
                    }
                }
                else -> {
                    if (payload.sourcePageIndex != livePageIndex) {
                        if (!stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)) {
                            callbacks.onShowToast("Not enough space on Page ${livePageIndex + 1}")
                        }
                    }
                }
            }
        }


        is DragPayload.HomeLockShortcut -> {
            when (finalHover) {
                HoverTarget.TopRemoveZone -> {
                    stateHolder.removeHomeItem(payload.itemId)
                    callbacks.onShowToast("Lock shortcut removed")
                }
                is HoverTarget.HomeApp -> {
                    if (payload.sourcePageIndex == livePageIndex) {
                        stateHolder.swapHomeItemsOnPage(livePageIndex, payload.itemId, finalHover.itemId)
                    } else {
                        stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)
                    }
                }
                is HoverTarget.HomeFolder -> {
                    if (payload.sourcePageIndex == livePageIndex) {
                        stateHolder.swapHomeItemsOnPage(livePageIndex, payload.itemId, finalHover.itemId)
                    } else {
                        stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)
                    }
                }
                is HoverTarget.HomeGridSlot -> {
                    stateHolder.moveHomeItemToCell(
                        itemId = payload.itemId,
                        targetPageIndex = livePageIndex,
                        targetCell = GridCell(finalHover.rect.col, finalHover.rect.row)
                    )
                }
                else -> {
                    if (payload.sourcePageIndex != livePageIndex) {
                        stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)
                    }
                }
            }
        }

        is DragPayload.HomePinnedShortcut -> {
            val pkg = liveState.pinnedShortcuts[payload.shortcutId]?.packageName.orEmpty()
            when (finalHover) {
                HoverTarget.TopRemoveZone -> {
                    stateHolder.removeHomeItem(payload.itemId)
                    syncPinnedShortcutsForPkg(context, stateHolder, pkg)
                    callbacks.onShowToast("Shortcut removed")
                }
                is HoverTarget.HomeFolder -> {
                    if (stateHolder.dropPinnedShortcutIntoFolder(
                            folderId = finalHover.folderId,
                            shortcutId = payload.shortcutId,
                            draggedHomeItemId = payload.itemId
                        )
                    ) {
                        val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                        callbacks.onShowToast("Moved shortcut into $name")
                    }
                }
                is HoverTarget.HomeApp -> {
                    if (payload.sourcePageIndex == livePageIndex) {
                        stateHolder.swapHomeItemsOnPage(livePageIndex, payload.itemId, finalHover.itemId)
                    } else {
                        stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)
                    }
                }
                is HoverTarget.HomeGridSlot -> {
                    stateHolder.moveHomeItemToCell(
                        itemId = payload.itemId,
                        targetPageIndex = livePageIndex,
                        targetCell = GridCell(finalHover.rect.col, finalHover.rect.row)
                    )
                }
                else -> {
                    if (payload.sourcePageIndex != livePageIndex) {
                        stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)
                    }
                }
            }
        }

        is DragPayload.DrawerContact -> {
            val contact = liveState.cachedContacts[payload.lookupKey]
            if (drag.promotedToHome || finalHover == HoverTarget.TopHomeDropZone) {
                ui.isDrawerOpen = false
                ui.drawerSearchQuery = ""
                when (finalHover) {
                    is HoverTarget.HomeFolder -> {
                        if (stateHolder.dropContactIntoFolder(
                                folderId = finalHover.folderId,
                                lookupKey = payload.lookupKey,
                                draggedHomeItemId = null,
                                removeFromDrawer = false
                            )
                        ) {
                            val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                            callbacks.onShowToast("Added to $name")
                        }
                    }
                    else -> {
                        val preferredCell = (finalHover as? HoverTarget.HomeGridSlot)?.let {
                            GridCell(it.rect.col, it.rect.row)
                        }
                        val pinned = stateHolder.pinCachedContactToHome(
                            lookupKey = payload.lookupKey,
                            pageIndex = livePageIndex,
                            preferredCell = preferredCell
                        )
                        if (contact != null) {
                            callbacks.onShowToast(
                                if (pinned) "Pinned '${contact.displayName}' to Page ${livePageIndex + 1}"
                                else "'${contact.displayName}' is already on this page"
                            )
                        }
                    }
                }
            } else {
                when (finalHover) {
                    is HoverTarget.DrawerFolder -> {
                        if (stateHolder.dropContactIntoFolder(
                                folderId = finalHover.folderId,
                                lookupKey = payload.lookupKey,
                                draggedHomeItemId = null,
                                removeFromDrawer = liveState.isContactInDrawer(payload.lookupKey)
                            )
                        ) {
                            val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                            callbacks.onShowToast("Moved contact into $name")
                        }
                    }
                    else -> Unit
                }
            }
        }

        is DragPayload.HomeContact -> {
            when (finalHover) {
                HoverTarget.TopRemoveZone -> {
                    stateHolder.removeHomeItem(payload.itemId)
                    callbacks.onShowToast("Contact removed from Home")
                }
                is HoverTarget.HomeFolder -> {
                    if (stateHolder.dropContactIntoFolder(
                            folderId = finalHover.folderId,
                            lookupKey = payload.lookupKey,
                            draggedHomeItemId = payload.itemId
                        )
                    ) {
                        val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                        callbacks.onShowToast("Moved contact into $name")
                    }
                }
                is HoverTarget.HomeApp -> {
                    if (payload.sourcePageIndex == livePageIndex) {
                        stateHolder.swapHomeItemsOnPage(livePageIndex, payload.itemId, finalHover.itemId)
                    } else {
                        stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)
                    }
                }
                is HoverTarget.HomeGridSlot -> {
                    stateHolder.moveHomeItemToCell(
                        itemId = payload.itemId,
                        targetPageIndex = livePageIndex,
                        targetCell = GridCell(finalHover.rect.col, finalHover.rect.row)
                    )
                }
                else -> {
                    if (payload.sourcePageIndex != livePageIndex) {
                        stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)
                    }
                }
            }
        }

        is DragPayload.FolderApp -> {
            ui.openFolderTarget = null
            val app = appsByKey[payload.appKey]
            val removeFromSrc = !payload.isSmartFolder
            val onHomeCanvas = payload.fromLocation == FolderLocation.HOME ||
                drag.promotedToHome ||
                finalHover == HoverTarget.TopHomeDropZone

            if (onHomeCanvas) {
                ui.isDrawerOpen = false
                ui.drawerSearchQuery = ""
                when (finalHover) {
                    HoverTarget.TopRemoveZone -> {
                        if (removeFromSrc) {
                            stateHolder.removeAppFromFolder(payload.folderId, payload.appKey)
                            callbacks.onShowToast("Removed from folder")
                        } else {
                            stateHolder.removeFromMostUsed(payload.appKey)
                            callbacks.onShowToast("Removed from Most Used")
                        }
                    }
                    is HoverTarget.HomeFolder -> {
                        if (stateHolder.moveFolderAppToFolder(
                                sourceFolderId = payload.folderId,
                                targetFolderId = finalHover.folderId,
                                appKey = payload.appKey,
                                removeFromSourceFolder = removeFromSrc
                            )
                        ) {
                            val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                            callbacks.onShowToast("Moved to $name")
                        }
                    }
                    is HoverTarget.HomeApp -> {
                        if (removeFromSrc) {
                            stateHolder.removeAppFromFolder(payload.folderId, payload.appKey)
                        }
                        stateHolder.mergeAppsIntoHomeFolder(
                            draggedAppKey = payload.appKey,
                            draggedHomeItemId = null,
                            targetHomeItemId = finalHover.itemId,
                            targetAppKey = finalHover.appKey,
                            targetPageIndex = livePageIndex
                        )
                        callbacks.onShowToast("Created Home folder")
                    }
                    else -> {
                        val preferredCell = (finalHover as? HoverTarget.HomeGridSlot)?.let {
                            GridCell(it.rect.col, it.rect.row)
                        }
                        val placed = stateHolder.moveFolderAppToHome(
                            sourceFolderId = payload.folderId,
                            appKey = payload.appKey,
                            targetPageIndex = livePageIndex,
                            preferredCell = preferredCell,
                            removeFromSourceFolder = removeFromSrc
                        )
                        if (app != null) {
                            callbacks.onShowToast(
                                if (placed) "Moved '${app.label}' to Page ${livePageIndex + 1}"
                                else if (removeFromSrc) "Removed '${app.label}' from folder"
                                else "'${app.label}' is already on this page"
                            )
                        }
                    }
                }
            } else {
                when (finalHover) {
                    is HoverTarget.DrawerFolder -> {
                        if (stateHolder.moveFolderAppToFolder(
                                sourceFolderId = payload.folderId,
                                targetFolderId = finalHover.folderId,
                                appKey = payload.appKey,
                                removeFromSourceFolder = removeFromSrc
                            )
                        ) {
                            val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                            callbacks.onShowToast("Moved to $name")
                        }
                    }
                    is HoverTarget.DrawerApp -> {
                        if (removeFromSrc) {
                            stateHolder.removeAppFromFolder(payload.folderId, payload.appKey)
                        }
                        stateHolder.mergeAppsIntoDrawerFolder(finalHover.appKey, payload.appKey)
                        callbacks.onShowToast("Created Drawer folder")
                    }
                    else -> {
                        if (removeFromSrc) {
                            stateHolder.removeAppFromFolder(payload.folderId, payload.appKey)
                            callbacks.onShowToast("Moved '${app?.label ?: "app"}' out of folder")
                        }
                    }
                }
            }
        }

        is DragPayload.FolderShortcut -> {
            ui.openFolderTarget = null
            val sc = liveState.pinnedShortcuts[payload.shortcutId]
            val removeFromSrc = !payload.isSmartFolder
            val onHomeCanvas = payload.fromLocation == FolderLocation.HOME ||
                drag.promotedToHome ||
                finalHover == HoverTarget.TopHomeDropZone

            if (onHomeCanvas) {
                ui.isDrawerOpen = false
                ui.drawerSearchQuery = ""
                when (finalHover) {
                    HoverTarget.TopRemoveZone -> {
                        val pkg = sc?.packageName.orEmpty()
                        if (removeFromSrc) {
                            stateHolder.removeShortcutFromFolder(payload.folderId, payload.shortcutId)
                            callbacks.onShowToast("Removed shortcut from folder")
                        } else {
                            stateHolder.removeFromMostUsed(MostUsedKeys.forShortcut(payload.shortcutId))
                            callbacks.onShowToast("Removed shortcut from Most Used")
                        }
                        syncPinnedShortcutsForPkg(context, stateHolder, pkg)
                    }
                    is HoverTarget.HomeFolder -> {
                        if (stateHolder.moveFolderShortcutToFolder(
                                sourceFolderId = payload.folderId,
                                targetFolderId = finalHover.folderId,
                                shortcutId = payload.shortcutId,
                                removeFromSourceFolder = removeFromSrc
                            )
                        ) {
                            val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                            callbacks.onShowToast("Moved shortcut into $name")
                        }
                    }
                    else -> {
                        val preferredCell = (finalHover as? HoverTarget.HomeGridSlot)?.let {
                            GridCell(it.rect.col, it.rect.row)
                        }
                        val placed = stateHolder.moveFolderShortcutToHome(
                            folderId = payload.folderId,
                            shortcutId = payload.shortcutId,
                            targetPageIndex = livePageIndex,
                            preferredCell = preferredCell,
                            removeFromSourceFolder = removeFromSrc
                        )
                        if (sc != null) {
                            syncPinnedShortcutsForPkg(context, stateHolder, sc.packageName)
                            callbacks.onShowToast(
                                if (placed) "Moved '${sc.label}' to Page ${livePageIndex + 1}"
                                else "'${sc.label}' is already on this page"
                            )
                        }
                    }
                }
            } else {
                when (finalHover) {
                    is HoverTarget.DrawerFolder -> {
                        if (stateHolder.moveFolderShortcutToFolder(
                                sourceFolderId = payload.folderId,
                                targetFolderId = finalHover.folderId,
                                shortcutId = payload.shortcutId,
                                removeFromSourceFolder = removeFromSrc
                            )
                        ) {
                            val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                            callbacks.onShowToast("Moved shortcut into $name")
                        }
                    }
                    else -> {
                        stateHolder.linkPinnedShortcutToDrawer(payload.shortcutId)
                        if (removeFromSrc) {
                            stateHolder.removeShortcutFromFolder(payload.folderId, payload.shortcutId)
                        }
                        if (sc != null) {
                            syncPinnedShortcutsForPkg(context, stateHolder, sc.packageName)
                            callbacks.onShowToast("Moved '${sc.label}' to App Drawer")
                        }
                    }
                }
            }
        }

        is DragPayload.FolderContact -> {
            ui.openFolderTarget = null
            val contact = liveState.cachedContacts[payload.lookupKey]
            val removeFromSrc = !payload.isSmartFolder
            val onHomeCanvas = payload.fromLocation == FolderLocation.HOME ||
                drag.promotedToHome ||
                finalHover == HoverTarget.TopHomeDropZone

            if (onHomeCanvas) {
                ui.isDrawerOpen = false
                ui.drawerSearchQuery = ""
                when (finalHover) {
                    HoverTarget.TopRemoveZone -> {
                        if (removeFromSrc) {
                            stateHolder.removeContactFromFolder(payload.folderId, payload.lookupKey)
                            callbacks.onShowToast("Removed contact from folder")
                        } else {
                            stateHolder.removeFromMostUsed(MostUsedKeys.forContact(payload.lookupKey))
                            callbacks.onShowToast("Removed contact from Most Used")
                        }
                    }
                    is HoverTarget.HomeFolder -> {
                        if (stateHolder.dropContactIntoFolder(
                                folderId = finalHover.folderId,
                                lookupKey = payload.lookupKey,
                                sourceFolderId = if (removeFromSrc) payload.folderId else null
                            )
                        ) {
                            val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                            callbacks.onShowToast("Moved contact into $name")
                        }
                    }
                    else -> {
                        val preferredCell = (finalHover as? HoverTarget.HomeGridSlot)?.let {
                            GridCell(it.rect.col, it.rect.row)
                        }
                        val placed = stateHolder.moveFolderContactToHome(
                            folderId = payload.folderId,
                            lookupKey = payload.lookupKey,
                            targetPageIndex = livePageIndex,
                            preferredCell = preferredCell,
                            removeFromSourceFolder = removeFromSrc
                        )
                        if (contact != null) {
                            callbacks.onShowToast(
                                if (placed) "Moved '${contact.displayName}' to Page ${livePageIndex + 1}"
                                else "'${contact.displayName}' is already on this page"
                            )
                        }
                    }
                }
            } else {
                when (finalHover) {
                    is HoverTarget.DrawerFolder -> {
                        if (stateHolder.dropContactIntoFolder(
                                folderId = finalHover.folderId,
                                lookupKey = payload.lookupKey,
                                sourceFolderId = if (removeFromSrc) payload.folderId else null
                            )
                        ) {
                            val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                            callbacks.onShowToast("Moved contact into $name")
                        }
                    }
                    else -> {
                        stateHolder.linkContactToDrawer(payload.lookupKey)
                        if (removeFromSrc) {
                            stateHolder.removeContactFromFolder(payload.folderId, payload.lookupKey)
                        }
                        if (contact != null) {
                            callbacks.onShowToast("Moved '${contact.displayName}' to App Drawer")
                        }
                    }
                }
            }
        }

        is DragPayload.FolderSubfolder -> {
            ui.openFolderTarget = null
            val child = liveState.folders[payload.childFolderId]
            val onHomeCanvas = payload.fromLocation == FolderLocation.HOME ||
                drag.promotedToHome ||
                finalHover == HoverTarget.TopHomeDropZone

            if (onHomeCanvas) {
                ui.isDrawerOpen = false
                ui.drawerSearchQuery = ""
                when (finalHover) {
                    HoverTarget.TopRemoveZone -> {
                        stateHolder.removeChildFolderFromParent(payload.parentFolderId, payload.childFolderId)
                        callbacks.onShowToast("Removed '${child?.name ?: "subfolder"}' from parent folder")
                    }
                    is HoverTarget.HomeFolder -> {
                        val moved = stateHolder.addExistingFolderToFolder(
                            parentFolderId = finalHover.folderId,
                            childFolderId = payload.childFolderId,
                            sourceParentFolderId = payload.parentFolderId
                        )
                        if (moved) {
                            val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                            callbacks.onShowToast("Moved '${child?.name ?: "folder"}' into $name")
                        } else {
                            callbacks.onShowToast("Cannot nest a folder inside itself")
                        }
                    }
                    else -> {
                        val preferredCell = (finalHover as? HoverTarget.HomeGridSlot)?.let {
                            GridCell(it.rect.col, it.rect.row)
                        }
                        val placed = stateHolder.moveChildFolderToHome(
                            parentFolderId = payload.parentFolderId,
                            childFolderId = payload.childFolderId,
                            targetPageIndex = livePageIndex,
                            preferredCell = preferredCell
                        )
                        if (child != null) {
                            callbacks.onShowToast(
                                if (placed) "Moved '${child.name}' to Page ${livePageIndex + 1}"
                                else "Removed '${child.name}' from parent folder"
                            )
                        }
                    }
                }
            } else {
                when (finalHover) {
                    is HoverTarget.DrawerFolder -> {
                        val moved = stateHolder.addExistingFolderToFolder(
                            parentFolderId = finalHover.folderId,
                            childFolderId = payload.childFolderId,
                            sourceParentFolderId = payload.parentFolderId
                        )
                        if (moved) {
                            val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                            callbacks.onShowToast("Moved '${child?.name ?: "folder"}' into $name")
                        } else {
                            callbacks.onShowToast("Cannot nest a folder inside itself")
                        }
                    }
                    else -> {
                        stateHolder.moveChildFolderToDrawer(payload.parentFolderId, payload.childFolderId)
                        if (child != null) {
                            callbacks.onShowToast("Moved '${child.name}' to App Drawer")
                        }
                    }
                }
            }
        }
    }
}

internal fun computeHoverTarget(
    drag: ActiveDrag?,
    state: LauncherState,
    stateHolder: LauncherStateHolder,
    currentPageIndex: Int,
    rootSize: IntSize,
    topZoneHeightPx: Float,
    drawerHomeDropY: Float,
    gridBounds: Rect?,
    homeTileBounds: Map<String, Rect>,
    drawerTileBounds: Map<String, Rect>
): HoverTarget? {
    if (drag == null || !drag.hasEnteredDragMode) return null
    val pos = drag.currentPosition

    val p = drag.payload
    val sourceFolderId = when (p) {
        is DragPayload.FolderApp -> p.folderId
        is DragPayload.FolderShortcut -> p.folderId
        is DragPayload.FolderContact -> p.folderId
        is DragPayload.FolderSubfolder -> p.parentFolderId
        else -> null
    }
    val draggedSubfolderId = (p as? DragPayload.FolderSubfolder)?.childFolderId
    val isDrawerSideDrag = !drag.promotedToHome && (
        p is DragPayload.DrawerApp ||
            p is DragPayload.DrawerShortcut ||
            p is DragPayload.DrawerContact ||
            (p is DragPayload.FolderApp && p.fromLocation == FolderLocation.DRAWER) ||
            (p is DragPayload.FolderShortcut && p.fromLocation == FolderLocation.DRAWER) ||
            (p is DragPayload.FolderContact && p.fromLocation == FolderLocation.DRAWER) ||
            (p is DragPayload.FolderSubfolder && p.fromLocation == FolderLocation.DRAWER)
        )

    // 1. Drawer app/shortcut/contact (or item dragged from a Drawer folder) staying inside Drawer
    if (isDrawerSideDrag) {
        if (pos.y < drawerHomeDropY) {
            return HoverTarget.TopHomeDropZone
        }
        for (folderId in state.drawerFolderIds) {
            if (folderId == sourceFolderId || folderId == draggedSubfolderId) continue
            val rect = drawerTileBounds["folder:$folderId"] ?: continue
            if (rect.contains(pos)) {
                return HoverTarget.DrawerFolder(folderId)
            }
        }
        val draggedAppKey = when (p) {
            is DragPayload.DrawerApp -> p.appKey
            is DragPayload.FolderApp -> p.appKey
            else -> null
        }
        if (draggedAppKey != null) {
            for ((key, rect) in drawerTileBounds) {
                if (!key.startsWith("app:")) continue
                val appKey = key.removePrefix("app:")
                if (appKey == draggedAppKey) continue
                if (rect.contains(pos)) {
                    return HoverTarget.DrawerApp(appKey)
                }
            }
        }
        return null
    }

    // 2. Top drop-bar zones when dragging over Home Screen canvas (keeps the bottom row completely unblocked)
    if (pos.y < topZoneHeightPx) {
        when (p) {
            is DragPayload.DrawerFolder,
            is DragPayload.DrawerApp,
            is DragPayload.DrawerShortcut,
            is DragPayload.DrawerContact -> {
                return HoverTarget.BottomCancelZone
            }
            is DragPayload.FolderApp,
            is DragPayload.FolderShortcut,
            is DragPayload.FolderContact,
            is DragPayload.FolderSubfolder -> {
                return if (rootSize.width > 0 && pos.x > rootSize.width * 0.5f) {
                    HoverTarget.BottomCancelZone
                } else {
                    HoverTarget.TopRemoveZone
                }
            }
            is DragPayload.HomeApp -> {
                return if (rootSize.width > 0 && pos.x > rootSize.width * 0.5f) {
                    HoverTarget.TopUninstallZone
                } else {
                    HoverTarget.TopRemoveZone
                }
            }
            is DragPayload.HomeFolder,
            is DragPayload.HomeWidget,
            is DragPayload.HomeNotificationCard,
            is DragPayload.HomeAppDrawerWidget,
            is DragPayload.HomeLockShortcut,
            is DragPayload.HomePinnedShortcut,
            is DragPayload.HomeContact -> {
                return HoverTarget.TopRemoveZone
            }
        }
    }

    val page = state.pages.getOrNull(currentPageIndex) ?: return null
    val excludedItemId = when (p) {
        is DragPayload.HomeApp -> p.itemId
        is DragPayload.HomeFolder -> p.itemId
        is DragPayload.HomeWidget -> p.itemId
        is DragPayload.HomeNotificationCard -> p.itemId
        is DragPayload.HomeAppDrawerWidget -> p.itemId
        is DragPayload.HomeLockShortcut -> p.itemId
        is DragPayload.HomePinnedShortcut -> p.itemId
        is DragPayload.HomeContact -> p.itemId
        else -> null
    }

    // 3. Hit-test existing Home apps/folders for merging, swapping, or dropping into folders
    if (p !is DragPayload.DrawerFolder && p !is DragPayload.HomeNotificationCard && p !is DragPayload.HomeAppDrawerWidget) {
        for (item in page.items) {
            if (item.id == excludedItemId) continue
            val rect = homeTileBounds["$currentPageIndex:${item.id}"] ?: continue
            if (rect.contains(pos)) {
                when (item) {
                    is HomeItem.AppShortcut -> {
                        val canMergeWithApp = p !is DragPayload.HomeWidget &&
                            p !is DragPayload.DrawerShortcut &&
                            p !is DragPayload.DrawerContact &&
                            p !is DragPayload.FolderShortcut &&
                            p !is DragPayload.FolderContact &&
                            p !is DragPayload.FolderSubfolder
                        if (canMergeWithApp) {
                            return HoverTarget.HomeApp(item.id, item.appKey)
                        }
                    }
                    is HomeItem.FolderRef -> {
                        if (
                            !SmartFolders.isSmartFolder(item.folderId) &&
                            item.folderId != sourceFolderId &&
                            item.folderId != draggedSubfolderId
                        ) {
                            return HoverTarget.HomeFolder(item.id, item.folderId)
                        }
                    }
                    is HomeItem.Widget,
                    is HomeItem.NotificationCard,
                    is HomeItem.AppDrawerWidget,
                    is HomeItem.LockScreenShortcut,
                    is HomeItem.PinnedShortcutRef,
                    is HomeItem.ContactRef -> Unit
                }
            }
        }
    }

    // 4. Snap to configurable sub-grid (0.5-cell) or full-cell slot for ghost placement preview
    if (gridBounds != null && gridBounds.width > 0f && gridBounds.height > 0f && gridBounds.contains(pos)) {
        val subCols = state.subColumns
        val subRows = state.subRows
        val iconSpan = HomeGridConfig.SUBGRID_SCALE
        val (colSpan, rowSpan) = when (val pl = drag.payload) {
            is DragPayload.HomeWidget -> pl.colSpan to pl.rowSpan
            is DragPayload.HomeNotificationCard -> pl.colSpan to pl.rowSpan
            is DragPayload.HomeAppDrawerWidget -> pl.colSpan to pl.rowSpan
            else -> iconSpan to iconSpan
        }
        val subCellW = gridBounds.width / subCols
        val subCellH = gridBounds.height / subRows
        val rawSubCol = floor((pos.x - gridBounds.left) / subCellW).toInt()
        val rawSubRow = floor((pos.y - gridBounds.top) / subCellH).toInt()

        val useSubSnap = state.settings.subGridPositioning ||
            drag.payload is DragPayload.HomeWidget ||
            drag.payload is DragPayload.HomeNotificationCard ||
            drag.payload is DragPayload.HomeAppDrawerWidget

        val centeredCol = rawSubCol - (colSpan / 2)
        val centeredRow = rawSubRow - (rowSpan / 2)
        val snappedCol = if (useSubSnap) centeredCol else (centeredCol / iconSpan) * iconSpan
        val snappedRow = if (useSubSnap) centeredRow else (centeredRow / iconSpan) * iconSpan

        val targetCol = snappedCol.coerceIn(0, (subCols - colSpan).coerceAtLeast(0))
        val targetRow = snappedRow.coerceIn(0, (subRows - rowSpan).coerceAtLeast(0))
        val slotRect = GridRect(targetCol, targetRow, colSpan, rowSpan)
        val canPlace = stateHolder.canPlaceOnPage(currentPageIndex, slotRect, ignoreItemId = excludedItemId)
        return HoverTarget.HomeGridSlot(slotRect, canPlace)
    }

    return null
}
