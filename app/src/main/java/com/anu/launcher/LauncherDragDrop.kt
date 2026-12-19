package com.anu.launcher

import android.content.Context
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
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.ui.components.NotificationUiRuntimeStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.floor
import com.anu.launcher.data.addAppToHome
import com.anu.launcher.data.addExistingFolderToFolder
import com.anu.launcher.data.addHomePage
import com.anu.launcher.data.addHomePageAtLeft
import com.anu.launcher.data.dropAppIntoFolder
import com.anu.launcher.data.dropContactIntoFolder
import com.anu.launcher.data.dropPinnedShortcutIntoFolder
import com.anu.launcher.data.linkContactToDrawer
import com.anu.launcher.data.linkFolderToHome
import com.anu.launcher.data.linkPinnedShortcutToDrawer
import com.anu.launcher.data.mergeAppsIntoDrawerFolder
import com.anu.launcher.data.mergeAppsIntoHomeFolder
import com.anu.launcher.data.moveChildFolderToDrawer
import com.anu.launcher.data.moveChildFolderToHome
import com.anu.launcher.data.moveFolderAppToFolder
import com.anu.launcher.data.moveFolderAppToHome
import com.anu.launcher.data.moveFolderContactToHome
import com.anu.launcher.data.moveFolderShortcutToFolder
import com.anu.launcher.data.moveFolderShortcutToHome
import com.anu.launcher.data.moveHomeItemToCell
import com.anu.launcher.data.moveHomeItemToPage
import com.anu.launcher.data.moveHomeWidgetToFolder
import com.anu.launcher.data.pinCachedContactToHome
import com.anu.launcher.data.pinDrawerShortcutToHome
import com.anu.launcher.data.removeAppFromFolder
import com.anu.launcher.data.removeChildFolderFromParent
import com.anu.launcher.data.removeContactFromFolder
import com.anu.launcher.data.removeFromMostUsed
import com.anu.launcher.data.removeHomeItem
import com.anu.launcher.data.removeShortcutFromFolder
import com.anu.launcher.data.swapHomeItemsOnPage
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp

internal fun shiftHomePayloadPageIndex(payload: DragPayload, delta: Int): DragPayload = when (payload) {
    is DragPayload.HomeApp -> payload.copy(sourcePageIndex = payload.sourcePageIndex + delta)
    is DragPayload.HomeFolder -> payload.copy(sourcePageIndex = payload.sourcePageIndex + delta)
    is DragPayload.HomeWidget -> payload.copy(sourcePageIndex = payload.sourcePageIndex + delta)
    is DragPayload.HomeNotificationCard -> payload.copy(sourcePageIndex = payload.sourcePageIndex + delta)
    is DragPayload.HomeWeatherCalendarWidget -> payload.copy(sourcePageIndex = payload.sourcePageIndex + delta)
    is DragPayload.HomeNotificationsWidget -> payload.copy(sourcePageIndex = payload.sourcePageIndex + delta)
    is DragPayload.HomeAppDrawerWidget -> payload.copy(sourcePageIndex = payload.sourcePageIndex + delta)
    is DragPayload.HomePinnedShortcut -> payload.copy(sourcePageIndex = payload.sourcePageIndex + delta)
    is DragPayload.HomeContact -> payload.copy(sourcePageIndex = payload.sourcePageIndex + delta)
    else -> payload
}

internal fun handleLauncherDragEnd(
    wasShortLongPress: Boolean,
    ui: LauncherUiState,
    context: Context,
    stateHolder: LauncherStateHolder,
    pagerState: PagerState,
    scope: CoroutineScope,
    appsByKey: Map<String, AppInfo>,
    topZoneHeightPx: Float,
    drawerHomeDropY: Float,
    callbacks: LauncherActivityCallbacks
) {
    val drag = ui.activeDrag
    ui.activeDrag = null
    if (drag == null) return

    if (wasShortLongPress || !drag.hasEnteredDragMode) {
        val alreadyShowingOverlay = ui.activeContextMenu != null
        if (!alreadyShowingOverlay) {
            ui.showImmediateLongPressOverlay(drag.payload, stateHolder, appsByKey, drag.currentPosition)
        }
        return
    }

    ui.dismissImmediateOverlays()

    val liveState = stateHolder.state
    val currentPageIndex = pagerState.currentPage.coerceIn(0, (liveState.pages.size - 1).coerceAtLeast(0))

    val finalHover = computeHoverTarget(
        drag = drag,
        state = liveState,
        stateHolder = stateHolder,
        currentPageIndex = currentPageIndex,
        rootSize = ui.rootSize,
        topZoneHeightPx = topZoneHeightPx,
        drawerHomeDropY = drawerHomeDropY,
        gridBounds = ui.layout.pageGridBounds[-1] ?: ui.layout.pageGridBounds[currentPageIndex],
        pageScrollY = ui.layout.pageScrollOffsetsPx[currentPageIndex] ?: 0f,
        homeTileBounds = ui.layout.homeTileBounds,
        drawerTileBounds = ui.layout.drawerTileBounds,
        topPagePillBounds = ui.layout.topPagePillBounds
    )

    if (finalHover == HoverTarget.BottomCancelZone) {
        stateHolder.pruneEmptyPagesIfEnabled()
        return
    }

    var livePageIndex = currentPageIndex
    var scrollToPageAfterDrop: Int? = null
    var scrollToPageIdAfterDrop: String? = null
    var effectivePayload = drag.payload
    var droppedOnPageBar = false

    when (finalHover) {
        is HoverTarget.TopPageDropZone -> {
            livePageIndex = finalHover.pageIndex.coerceIn(0, (liveState.pages.size - 1).coerceAtLeast(0))
            scrollToPageAfterDrop = livePageIndex
            scrollToPageIdAfterDrop = stateHolder.state.pages.getOrNull(livePageIndex)?.id
            droppedOnPageBar = true
        }
        is HoverTarget.TopNewPageDropZone -> {
            droppedOnPageBar = true
            if (finalHover.atLeft) {
                if (stateHolder.addHomePageAtLeft()) {
                    livePageIndex = 0
                    effectivePayload = shiftHomePayloadPageIndex(drag.payload, +1)
                    scrollToPageAfterDrop = 0
                    scrollToPageIdAfterDrop = stateHolder.state.pages.getOrNull(0)?.id
                } else {
                    droppedOnPageBar = false
                    callbacks.onShowToast("Maximum ${HomeGridConfig.MAX_PAGES} pages reached")
                }
            } else {
                val prevCount = stateHolder.state.pages.size
                val addedIdx = stateHolder.addHomePage()
                if (stateHolder.state.pages.size > prevCount) {
                    livePageIndex = addedIdx
                    scrollToPageAfterDrop = livePageIndex
                    scrollToPageIdAfterDrop = stateHolder.state.pages.getOrNull(livePageIndex)?.id
                } else {
                    droppedOnPageBar = false
                    callbacks.onShowToast("Maximum ${HomeGridConfig.MAX_PAGES} pages reached")
                }
            }
        }
        else -> Unit
    }

    val dropCtx = DragDropContext(
        ui = ui,
        context = context,
        stateHolder = stateHolder,
        liveState = liveState,
        appsByKey = appsByKey,
        drag = drag,
        finalHover = finalHover,
        livePageIndex = livePageIndex,
        droppedOnPageBar = droppedOnPageBar,
        callbacks = callbacks
    )
    when (val payload = effectivePayload) {
        is DragPayload.DrawerFolder,
        is DragPayload.DrawerApp,
        is DragPayload.DrawerShortcut,
        is DragPayload.DrawerContact -> dropCtx.handleDrawerPayloadDrop(payload)

        is DragPayload.HomeApp,
        is DragPayload.HomeFolder,
        is DragPayload.HomeResizable,
        is DragPayload.HomePinnedShortcut,
        is DragPayload.HomeContact -> dropCtx.handleHomePayloadDrop(payload)

        is DragPayload.FolderApp,
        is DragPayload.FolderShortcut,
        is DragPayload.FolderContact,
        is DragPayload.FolderSubfolder -> dropCtx.handleFolderPayloadDrop(payload)
    }
    stateHolder.pruneEmptyPagesIfEnabled()
    scrollToPageAfterDrop?.let { targetIdx ->
        val pagesAfterPrune = stateHolder.state.pages
        val resolvedIdx = scrollToPageIdAfterDrop
            ?.let { id -> pagesAfterPrune.indexOfFirst { it.id == id }.takeIf { it >= 0 } }
            ?: targetIdx
        val safeTarget = resolvedIdx.coerceIn(0, (pagesAfterPrune.size - 1).coerceAtLeast(0))
        scope.launch {
            delay(16L)
            pagerState.animateScrollToPage(safeTarget)
        }
    }
}

private class DragDropContext(
    val ui: LauncherUiState,
    val context: Context,
    val stateHolder: LauncherStateHolder,
    val liveState: LauncherState,
    val appsByKey: Map<String, AppInfo>,
    val drag: ActiveDrag,
    val finalHover: HoverTarget?,
    val livePageIndex: Int,
    val droppedOnPageBar: Boolean,
    val callbacks: LauncherActivityCallbacks
) {
    fun folderName(folderId: String): String = liveState.folders[folderId]?.name ?: "folder"

    fun preferredGridCell(): GridCell? = (finalHover as? HoverTarget.HomeGridSlot)?.let {
        GridCell(it.rect.col, it.rect.row)
    }

    fun closeDrawerAfterDrop(clearAutoFocus: Boolean = true) {
        ui.isDrawerOpen = false
        if (clearAutoFocus) ui.drawerAutoFocusSearch = false
        ui.drawerSearchQuery = ""
    }

    fun swapOrMoveHomeItem(itemId: String, sourcePageIndex: Int, targetItemId: String) {
        if (sourcePageIndex == livePageIndex) {
            stateHolder.swapHomeItemsOnPage(livePageIndex, itemId, targetItemId)
        } else {
            stateHolder.moveHomeItemToPage(itemId, livePageIndex)
        }
    }

    fun moveHomeItemToGridSlot(itemId: String, slot: HoverTarget.HomeGridSlot): Boolean =
        stateHolder.moveHomeItemToCell(
            itemId = itemId,
            targetPageIndex = livePageIndex,
            targetCell = GridCell(slot.rect.col, slot.rect.row)
        )
}

private fun DragDropContext.handleDrawerPayloadDrop(payload: DragPayload) {
    val dropOnHome = drag.promotedToHome || finalHover == HoverTarget.TopHomeDropZone
    when (payload) {
        is DragPayload.DrawerFolder -> {
            val folder = liveState.resolveFolder(payload.folderId, appsByKey.keys)
            if (dropOnHome) {
                val linked = stateHolder.linkFolderToHome(payload.folderId, livePageIndex, preferredGridCell())
                closeDrawerAfterDrop()
                if (linked && folder != null) {
                    callbacks.onShowToast("Linked '${folder.name}' to Home Screen")
                } else if (folder != null) {
                    callbacks.onShowToast("'${folder.name}' is already linked on Home")
                }
            } else if (finalHover is HoverTarget.DrawerFolder && !SmartFolders.isSmartFolder(payload.folderId)) {
                val moved = stateHolder.addExistingFolderToFolder(
                    parentFolderId = finalHover.folderId,
                    childFolderId = payload.folderId,
                    sourceParentFolderId = null,
                    removeFromDrawer = true
                )
                callbacks.onShowToast(
                    if (moved) "Moved '${folder?.name ?: "folder"}' into ${folderName(finalHover.folderId)}"
                    else "Cannot nest a folder inside itself"
                )
            }
        }

        is DragPayload.DrawerApp -> {
            if (dropOnHome) {
                closeDrawerAfterDrop()
                when (finalHover) {
                    is HoverTarget.HomeApp -> {
                        val created = stateHolder.mergeAppsIntoHomeFolder(
                            draggedAppKey = payload.appKey,
                            draggedHomeItemId = null,
                            targetHomeItemId = finalHover.itemId,
                            targetAppKey = finalHover.appKey,
                            targetPageIndex = livePageIndex
                        )
                        if (created != null) callbacks.onShowToast("Created Home folder")
                    }
                    is HoverTarget.HomeFolder -> {
                        stateHolder.dropAppIntoFolder(finalHover.folderId, payload.appKey)
                        callbacks.onShowToast("Added to ${folderName(finalHover.folderId)}")
                    }
                    else -> {
                        val app = appsByKey[payload.appKey]
                        val added = stateHolder.addAppToHome(payload.appKey, livePageIndex, preferredGridCell())
                        if (app != null) {
                            callbacks.onShowToast(
                                if (added) "Pinned '${app.label}' to Page ${livePageIndex + 1}"
                                else "'${app.label}' is already on this page"
                            )
                        }
                    }
                }
            } else {
                when (finalHover) {
                    is HoverTarget.DrawerApp -> {
                        val created = stateHolder.mergeAppsIntoDrawerFolder(finalHover.appKey, payload.appKey)
                        if (created != null) callbacks.onShowToast("Created Drawer folder")
                    }
                    is HoverTarget.DrawerFolder -> {
                        stateHolder.dropAppIntoFolder(finalHover.folderId, payload.appKey)
                        callbacks.onShowToast("Added to ${folderName(finalHover.folderId)}")
                    }
                    else -> Unit
                }
            }
        }

        is DragPayload.DrawerShortcut -> {
            val sc = liveState.pinnedShortcuts[payload.shortcutId]
            if (dropOnHome) {
                closeDrawerAfterDrop()
                when (finalHover) {
                    is HoverTarget.HomeFolder -> {
                        if (stateHolder.dropPinnedShortcutIntoFolder(
                                folderId = finalHover.folderId,
                                shortcutId = payload.shortcutId,
                                draggedHomeItemId = null,
                                removeFromDrawer = false
                            )
                        ) {
                            callbacks.onShowToast("Added to ${folderName(finalHover.folderId)}")
                        }
                    }
                    else -> {
                        val pinned = stateHolder.pinDrawerShortcutToHome(
                            shortcutId = payload.shortcutId,
                            pageIndex = livePageIndex,
                            preferredCell = preferredGridCell()
                        )
                        if (sc != null) {
                            callbacks.onShowToast(
                                if (pinned) "Pinned '${sc.label}' to Page ${livePageIndex + 1}"
                                else "'${sc.label}' is already on this page"
                            )
                        }
                    }
                }
            } else if (finalHover is HoverTarget.DrawerFolder) {
                if (stateHolder.dropPinnedShortcutIntoFolder(
                        folderId = finalHover.folderId,
                        shortcutId = payload.shortcutId,
                        draggedHomeItemId = null,
                        removeFromDrawer = true
                    )
                ) {
                    callbacks.onShowToast("Moved shortcut into ${folderName(finalHover.folderId)}")
                }
            }
        }

        is DragPayload.DrawerContact -> {
            val contact = liveState.cachedContacts[payload.lookupKey]
            if (dropOnHome) {
                closeDrawerAfterDrop()
                when (finalHover) {
                    is HoverTarget.HomeFolder -> {
                        if (stateHolder.dropContactIntoFolder(
                                folderId = finalHover.folderId,
                                lookupKey = payload.lookupKey,
                                draggedHomeItemId = null,
                                removeFromDrawer = false
                            )
                        ) {
                            callbacks.onShowToast("Added to ${folderName(finalHover.folderId)}")
                        }
                    }
                    else -> {
                        val pinned = stateHolder.pinCachedContactToHome(
                            lookupKey = payload.lookupKey,
                            pageIndex = livePageIndex,
                            preferredCell = preferredGridCell()
                        )
                        if (contact != null) {
                            callbacks.onShowToast(
                                if (pinned) "Pinned '${contact.displayName}' to Page ${livePageIndex + 1}"
                                else "'${contact.displayName}' is already on this page"
                            )
                        }
                    }
                }
            } else if (finalHover is HoverTarget.DrawerFolder) {
                if (stateHolder.dropContactIntoFolder(
                        folderId = finalHover.folderId,
                        lookupKey = payload.lookupKey,
                        draggedHomeItemId = null,
                        removeFromDrawer = liveState.isContactInDrawer(payload.lookupKey)
                    )
                ) {
                    callbacks.onShowToast("Moved contact into ${folderName(finalHover.folderId)}")
                }
            }
        }

        else -> Unit
    }
}

private fun DragDropContext.handleHomePayloadDrop(payload: DragPayload) {
    when (payload) {
        is DragPayload.HomeApp -> when (finalHover) {
            HoverTarget.TopRemoveZone -> {
                stateHolder.removeHomeItem(payload.itemId)
                callbacks.onShowToast("Removed from Home")
            }
            HoverTarget.TopUninstallZone -> {
                appsByKey[payload.appKey]?.let { callbacks.onUninstallApp(it) }
            }
            is HoverTarget.HomeApp -> {
                val created = stateHolder.mergeAppsIntoHomeFolder(
                    draggedAppKey = payload.appKey,
                    draggedHomeItemId = payload.itemId,
                    targetHomeItemId = finalHover.itemId,
                    targetAppKey = finalHover.appKey,
                    targetPageIndex = livePageIndex
                )
                if (created != null) callbacks.onShowToast("Created folder")
            }
            is HoverTarget.HomeFolder -> {
                stateHolder.dropAppIntoFolder(
                    folderId = finalHover.folderId,
                    appKey = payload.appKey,
                    draggedHomeItemId = payload.itemId
                )
                callbacks.onShowToast("Added to ${folderName(finalHover.folderId)}")
            }
            is HoverTarget.HomeGridSlot -> moveHomeItemToGridSlot(payload.itemId, finalHover)
            else -> if (payload.sourcePageIndex != livePageIndex) {
                val moved = stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)
                if (moved && droppedOnPageBar) callbacks.onShowToast("Moved to Page ${livePageIndex + 1}")
            }
        }

        is DragPayload.HomeFolder -> when (finalHover) {
            HoverTarget.TopRemoveZone -> {
                val isSmart = SmartFolders.isSmartFolder(payload.folderId)
                val keptElsewhere = liveState.isFolderLinked(payload.folderId) ||
                    liveState.isFolderNestedInAnyParent(payload.folderId)
                if (!isSmart && !keptElsewhere && payload.folderId in liveState.folders) {
                    ui.openDialog(LauncherDialog.DeleteFolderConfirm(payload.folderId))
                } else {
                    stateHolder.removeHomeItem(payload.itemId)
                    callbacks.onShowToast("Removed from Home")
                }
            }
            is HoverTarget.HomeApp -> swapOrMoveHomeItem(payload.itemId, payload.sourcePageIndex, finalHover.itemId)
            is HoverTarget.HomeFolder -> swapOrMoveHomeItem(payload.itemId, payload.sourcePageIndex, finalHover.itemId)
            is HoverTarget.HomeGridSlot -> moveHomeItemToGridSlot(payload.itemId, finalHover)
            else -> if (payload.sourcePageIndex != livePageIndex) {
                val moved = stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)
                if (moved && droppedOnPageBar) callbacks.onShowToast("Moved folder to Page ${livePageIndex + 1}")
            }
        }

        is DragPayload.HomeResizable -> {
            val itemId = payload.itemId
            val (removedToast, clearNotifRuntime) = when (payload) {
                is DragPayload.HomeWidget -> "Widget removed" to false
                is DragPayload.HomeNotificationCard -> "Notification widget removed" to true
                is DragPayload.HomeWeatherCalendarWidget -> "Weather & Calendar widget removed" to false
                is DragPayload.HomeNotificationsWidget -> "Notifications widget removed" to true
                is DragPayload.HomeAppDrawerWidget -> "App Drawer widget removed" to false
            }
            when (finalHover) {
                HoverTarget.TopRemoveZone -> {
                    if (ui.resizingWidgetId == itemId) ui.resizingWidgetId = null
                    if (clearNotifRuntime) NotificationUiRuntimeStore.clearCard(context, itemId)
                    stateHolder.removeHomeItem(itemId)
                    callbacks.onShowToast(removedToast)
                }
                is HoverTarget.HomeFolder -> {
                    if (payload is DragPayload.HomeWidget) {
                        if (ui.resizingWidgetId == itemId) ui.resizingWidgetId = null
                        if (stateHolder.moveHomeWidgetToFolder(itemId, finalHover.folderId)) {
                            callbacks.onShowToast("Placed widget inside ${folderName(finalHover.folderId)}")
                        }
                    }
                }
                is HoverTarget.HomeGridSlot -> {
                    if (!moveHomeItemToGridSlot(itemId, finalHover)) {
                        callbacks.onShowToast("Not enough space there")
                    }
                }
                else -> if (payload.sourcePageIndex != livePageIndex) {
                    if (!stateHolder.moveHomeItemToPage(itemId, livePageIndex)) {
                        callbacks.onShowToast("Not enough space on Page ${livePageIndex + 1}")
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
                        callbacks.onShowToast("Moved shortcut into ${folderName(finalHover.folderId)}")
                    }
                }
                is HoverTarget.HomeApp -> swapOrMoveHomeItem(payload.itemId, payload.sourcePageIndex, finalHover.itemId)
                is HoverTarget.HomeGridSlot -> moveHomeItemToGridSlot(payload.itemId, finalHover)
                else -> if (payload.sourcePageIndex != livePageIndex) {
                    stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)
                }
            }
        }

        is DragPayload.HomeContact -> when (finalHover) {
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
                    callbacks.onShowToast("Moved contact into ${folderName(finalHover.folderId)}")
                }
            }
            is HoverTarget.HomeApp -> swapOrMoveHomeItem(payload.itemId, payload.sourcePageIndex, finalHover.itemId)
            is HoverTarget.HomeGridSlot -> moveHomeItemToGridSlot(payload.itemId, finalHover)
            else -> if (payload.sourcePageIndex != livePageIndex) {
                stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)
            }
        }

        else -> Unit
    }
}

private fun DragDropContext.handleFolderPayloadDrop(payload: DragPayload) {
    ui.openFolderTarget = null
    val fromLocation = when (payload) {
        is DragPayload.FolderApp -> payload.fromLocation
        is DragPayload.FolderShortcut -> payload.fromLocation
        is DragPayload.FolderContact -> payload.fromLocation
        is DragPayload.FolderSubfolder -> payload.fromLocation
        else -> return
    }
    val onHomeCanvas = fromLocation == FolderLocation.HOME ||
        drag.promotedToHome ||
        finalHover == HoverTarget.TopHomeDropZone
    if (onHomeCanvas) {
        closeDrawerAfterDrop(clearAutoFocus = false)
    }

    when (payload) {
        is DragPayload.FolderApp -> {
            val app = appsByKey[payload.appKey]
            val removeFromSrc = !payload.isSmartFolder
            if (onHomeCanvas) {
                when (finalHover) {
                    HoverTarget.TopRemoveZone -> {
                        if (removeFromSrc) {
                            stateHolder.removeAppFromFolder(payload.folderId, payload.appKey)
                            callbacks.onShowToast("Removed from folder")
                        } else if (SmartFolders.isNotificationsFolder(payload.folderId)) {
                            val pkg = payload.appKey.substringBefore('/')
                            val toDismiss = NotificationHub.notifications.value.filter {
                                it.packageName == pkg && it.isClearable && !it.isMedia && !it.isOngoing
                            }
                            toDismiss.forEach { NotificationHub.dismiss(it.key) }
                            callbacks.onShowToast(
                                if (toDismiss.isNotEmpty()) "Cleared notifications for ${app?.label ?: "app"}"
                                else "No clearable notifications for ${app?.label ?: "app"}"
                            )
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
                            callbacks.onShowToast("Moved to ${folderName(finalHover.folderId)}")
                        }
                    }
                    is HoverTarget.HomeApp -> {
                        if (finalHover.appKey != payload.appKey) {
                            val created = stateHolder.mergeAppsIntoHomeFolder(
                                draggedAppKey = payload.appKey,
                                draggedHomeItemId = null,
                                targetHomeItemId = finalHover.itemId,
                                targetAppKey = finalHover.appKey,
                                targetPageIndex = livePageIndex
                            )
                            if (created != null) {
                                if (removeFromSrc) stateHolder.removeAppFromFolder(payload.folderId, payload.appKey)
                                callbacks.onShowToast("Created Home folder")
                            }
                        }
                    }
                    else -> {
                        val placed = stateHolder.moveFolderAppToHome(
                            sourceFolderId = payload.folderId,
                            appKey = payload.appKey,
                            targetPageIndex = livePageIndex,
                            preferredCell = preferredGridCell(),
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
                            callbacks.onShowToast("Moved to ${folderName(finalHover.folderId)}")
                        }
                    }
                    is HoverTarget.DrawerApp -> {
                        if (finalHover.appKey != payload.appKey) {
                            val created = stateHolder.mergeAppsIntoDrawerFolder(finalHover.appKey, payload.appKey)
                            if (created != null) {
                                if (removeFromSrc) stateHolder.removeAppFromFolder(payload.folderId, payload.appKey)
                                callbacks.onShowToast("Created Drawer folder")
                            }
                        }
                    }
                    else -> if (removeFromSrc) {
                        stateHolder.removeAppFromFolder(payload.folderId, payload.appKey)
                        callbacks.onShowToast("Moved '${app?.label ?: "app"}' out of folder")
                    }
                }
            }
        }

        is DragPayload.FolderShortcut -> {
            val sc = liveState.pinnedShortcuts[payload.shortcutId]
            val removeFromSrc = !payload.isSmartFolder
            if (onHomeCanvas) {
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
                            callbacks.onShowToast("Moved shortcut into ${folderName(finalHover.folderId)}")
                        }
                    }
                    else -> {
                        val placed = stateHolder.moveFolderShortcutToHome(
                            folderId = payload.folderId,
                            shortcutId = payload.shortcutId,
                            targetPageIndex = livePageIndex,
                            preferredCell = preferredGridCell(),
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
                            callbacks.onShowToast("Moved shortcut into ${folderName(finalHover.folderId)}")
                        }
                    }
                    else -> {
                        stateHolder.linkPinnedShortcutToDrawer(payload.shortcutId)
                        if (removeFromSrc) stateHolder.removeShortcutFromFolder(payload.folderId, payload.shortcutId)
                        if (sc != null) {
                            syncPinnedShortcutsForPkg(context, stateHolder, sc.packageName)
                            callbacks.onShowToast("Moved '${sc.label}' to App Drawer")
                        }
                    }
                }
            }
        }

        is DragPayload.FolderContact -> {
            val contact = liveState.cachedContacts[payload.lookupKey]
            val removeFromSrc = !payload.isSmartFolder
            if (onHomeCanvas) {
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
                            callbacks.onShowToast("Moved contact into ${folderName(finalHover.folderId)}")
                        }
                    }
                    else -> {
                        val placed = stateHolder.moveFolderContactToHome(
                            folderId = payload.folderId,
                            lookupKey = payload.lookupKey,
                            targetPageIndex = livePageIndex,
                            preferredCell = preferredGridCell(),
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
                            callbacks.onShowToast("Moved contact into ${folderName(finalHover.folderId)}")
                        }
                    }
                    else -> {
                        stateHolder.linkContactToDrawer(payload.lookupKey)
                        if (removeFromSrc) stateHolder.removeContactFromFolder(payload.folderId, payload.lookupKey)
                        if (contact != null) callbacks.onShowToast("Moved '${contact.displayName}' to App Drawer")
                    }
                }
            }
        }

        is DragPayload.FolderSubfolder -> {
            val child = liveState.folders[payload.childFolderId]
            if (onHomeCanvas) {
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
                        callbacks.onShowToast(
                            if (moved) "Moved '${child?.name ?: "folder"}' into ${folderName(finalHover.folderId)}"
                            else "Cannot nest a folder inside itself"
                        )
                    }
                    else -> {
                        val placed = stateHolder.moveChildFolderToHome(
                            parentFolderId = payload.parentFolderId,
                            childFolderId = payload.childFolderId,
                            targetPageIndex = livePageIndex,
                            preferredCell = preferredGridCell()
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
                        callbacks.onShowToast(
                            if (moved) "Moved '${child?.name ?: "folder"}' into ${folderName(finalHover.folderId)}"
                            else "Cannot nest a folder inside itself"
                        )
                    }
                    else -> {
                        stateHolder.moveChildFolderToDrawer(payload.parentFolderId, payload.childFolderId)
                        if (child != null) callbacks.onShowToast("Moved '${child.name}' to App Drawer")
                    }
                }
            }
        }

        else -> Unit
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
    pageScrollY: Float = 0f,
    homeTileBounds: Map<String, Rect>,
    drawerTileBounds: Map<String, Rect>,
    topPagePillBounds: Map<String, Rect> = emptyMap()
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
        ?: (p as? DragPayload.DrawerFolder)?.folderId
    val isDrawerSideDrag = !drag.promotedToHome && (
        p is DragPayload.DrawerFolder ||
            p is DragPayload.DrawerApp ||
            p is DragPayload.DrawerShortcut ||
            p is DragPayload.DrawerContact ||
            (p is DragPayload.FolderApp && p.fromLocation == FolderLocation.DRAWER) ||
            (p is DragPayload.FolderShortcut && p.fromLocation == FolderLocation.DRAWER) ||
            (p is DragPayload.FolderContact && p.fromLocation == FolderLocation.DRAWER) ||
            (p is DragPayload.FolderSubfolder && p.fromLocation == FolderLocation.DRAWER)
        )

    // 1. Drawer folder/app/shortcut/contact (or item dragged from a Drawer folder) staying inside Drawer
    if (isDrawerSideDrag) {
        if (pos.y < drawerHomeDropY) {
            return HoverTarget.TopHomeDropZone
        }
        val canDropIntoDrawerFolder = !(p is DragPayload.DrawerFolder && SmartFolders.isSmartFolder(p.folderId))
        if (canDropIntoDrawerFolder) {
            for (folderId in state.drawerFolderIds) {
                if (folderId == sourceFolderId || folderId == draggedSubfolderId) continue
                val mainRect = drawerTileBounds["folder:$folderId"]
                val recentRect = drawerTileBounds["recent_folder:$folderId"]
                if ((mainRect != null && mainRect.contains(pos)) || (recentRect != null && recentRect.contains(pos))) {
                    return HoverTarget.DrawerFolder(folderId)
                }
            }
        }
        val draggedAppKey = when (p) {
            is DragPayload.DrawerApp -> p.appKey
            is DragPayload.FolderApp -> p.appKey
            else -> null
        }
        if (draggedAppKey != null) {
            for ((key, rect) in drawerTileBounds) {
                val appKey = when {
                    key.startsWith("app:") -> key.removePrefix("app:")
                    key.startsWith("pinned_app:") -> key.removePrefix("pinned_app:")
                    key.startsWith("new_app:") -> key.removePrefix("new_app:")
                    key.startsWith("notified_app:") -> key.removePrefix("notified_app:")
                    key.startsWith("most_used_app:") -> key.removePrefix("most_used_app:")
                    key.startsWith("recent_app:") -> key.removePrefix("recent_app:")
                    else -> continue
                }
                if (appKey == draggedAppKey) continue
                if (rect.contains(pos)) {
                    return HoverTarget.DrawerApp(appKey)
                }
            }
        }
        return null
    }

    // 2a. Top Page Drop Bar pills (checked first so page pills never collide with Remove/Cancel)
    if (topPagePillBounds.isNotEmpty()) {
        val leftRect = topPagePillBounds["new_left"]
        if (leftRect != null && leftRect.inflate(6f).contains(pos)) {
            return HoverTarget.TopNewPageDropZone(atLeft = true)
        }
        val rightRect = topPagePillBounds["new_right"]
        if (rightRect != null && rightRect.inflate(6f).contains(pos)) {
            return HoverTarget.TopNewPageDropZone(atLeft = false)
        }
        for (idx in state.pages.indices) {
            val rect = topPagePillBounds["page:$idx"] ?: continue
            if (rect.inflate(6f).contains(pos)) {
                return HoverTarget.TopPageDropZone(idx)
            }
        }
    }

    // 2b. Top drop-bar zones when dragging over Home Screen canvas (keeps the bottom row completely unblocked)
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
            is DragPayload.HomeResizable,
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
        is DragPayload.HomeResizable -> p.itemId
        is DragPayload.HomePinnedShortcut -> p.itemId
        is DragPayload.HomeContact -> p.itemId
        else -> null
    }

    // 3. Hit-test existing Home apps/folders for merging, swapping, or dropping into folders
    if (p !is DragPayload.DrawerFolder && (p !is DragPayload.HomeResizable || p is DragPayload.HomeWidget)) {
        for (item in page.items) {
            if (item.id == excludedItemId) continue
            val rect = homeTileBounds["$currentPageIndex:${item.id}"] ?: continue
            if (rect.contains(pos)) {
                when (item) {
                    is HomeItem.AppShortcut -> {
                        val draggedAppKey = when (p) {
                            is DragPayload.HomeApp -> p.appKey
                            is DragPayload.DrawerApp -> p.appKey
                            is DragPayload.FolderApp -> p.appKey
                            else -> null
                        }
                        val canMergeWithApp = p !is DragPayload.HomeWidget &&
                            p !is DragPayload.DrawerShortcut &&
                            p !is DragPayload.DrawerContact &&
                            p !is DragPayload.FolderShortcut &&
                            p !is DragPayload.FolderContact &&
                            p !is DragPayload.FolderSubfolder &&
                            (draggedAppKey == null || draggedAppKey != item.appKey)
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
                    is HomeItem.Resizable,
                    is HomeItem.PinnedShortcutRef,
                    is HomeItem.ContactRef -> Unit
                }
            }
        }
    }

    // 4. Snap to configurable sub-grid (0.5-cell) or full-cell slot for ghost placement preview
    // Clamps horizontal/bottom margin coordinates to the nearest grid edge so edge drops always snap cleanly.
    if (
        gridBounds != null &&
        gridBounds.width >= 1f &&
        gridBounds.height >= 1f &&
        pos.y >= gridBounds.top - 16f &&
        pos.y <= gridBounds.bottom + 36f
    ) {
        val subCols = state.subColumns
        val viewportSubRows = state.subRows
        val maxPageSubRows = state.pageCanvasSubRows(page, includeEditBuffer = true)
        val iconSpan = HomeGridConfig.SUBGRID_SCALE
        val (colSpan, rowSpan) = when (val pl = drag.payload) {
            is DragPayload.HomeResizable -> pl.colSpan to pl.rowSpan
            else -> iconSpan to iconSpan
        }
        val subCellW = gridBounds.width / subCols
        val subCellH = gridBounds.height / viewportSubRows
        val effectiveScrollY = if (page.verticalScrollEnabled) pageScrollY else 0f
        val clampedX = pos.x.coerceIn(gridBounds.left, (gridBounds.right - 1f).coerceAtLeast(gridBounds.left))
        val clampedY = pos.y.coerceIn(gridBounds.top, (gridBounds.bottom - 1f).coerceAtLeast(gridBounds.top))
        val rawSubCol = floor((clampedX - gridBounds.left) / subCellW).toInt()
        val rawSubRow = floor((clampedY - gridBounds.top + effectiveScrollY) / subCellH).toInt()

        val useSubSnap = state.settings.subGridPositioning || drag.payload is DragPayload.HomeResizable

        val snappedCol = if (useSubSnap) {
            rawSubCol - (colSpan / 2)
        } else {
            (rawSubCol / iconSpan) * iconSpan
        }
        val snappedRow = if (useSubSnap) {
            rawSubRow - (rowSpan / 2)
        } else {
            (rawSubRow / iconSpan) * iconSpan
        }

        val targetCol = snappedCol.coerceIn(0, (subCols - colSpan).coerceAtLeast(0))
        val targetRow = snappedRow.coerceIn(0, (maxPageSubRows - rowSpan).coerceAtLeast(0))
        val slotRect = GridRect(targetCol, targetRow, colSpan, rowSpan)
        val canPlace = stateHolder.canPlaceOnPage(currentPageIndex, slotRect, ignoreItemId = excludedItemId)
        return HoverTarget.HomeGridSlot(slotRect, canPlace)
    }

    return null
}

internal data class ActiveDragDerivedFlags(
    val isDragActive: Boolean = false,
    val isOverHomeCanvas: Boolean = false,
    val isDraggingInDrawer: Boolean = false,
    val draggedHomeItemId: String? = null,
    val draggedDrawerAppKey: String? = null,
    val draggedDrawerShortcutId: String? = null,
    val draggedDrawerContactLookupKey: String? = null
)

@Stable
internal class LauncherDragSession(
    val isDragSessionActive: Boolean,
    val dragEdgeDirection: Int,
    val hoverTarget: HoverTarget?,
    val flags: ActiveDragDerivedFlags,
    val getDrawerHomeDropY: () -> Float,
    val onEndDragAction: (Boolean) -> Unit
)

@Composable
internal fun rememberLauncherDragSession(
    ui: LauncherUiState,
    launcherState: LauncherState,
    stateHolder: LauncherStateHolder,
    pagerState: PagerState,
    scope: CoroutineScope,
    appsByKey: Map<String, AppInfo>,
    currentPageIndex: Int,
    callbacks: LauncherActivityCallbacks
): LauncherDragSession {
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    val topZoneHeightPx = with(density) { 96.dp.toPx() }
    val effectiveTopRemoveBottomY = if (ui.layout.topActionRowBottomY > 0f) {
        ui.layout.topActionRowBottomY + with(density) { 6.dp.toPx() }
    } else {
        topZoneHeightPx
    }
    val topChromeBlockY = maxOf(effectiveTopRemoveBottomY, with(density) { 148.dp.toPx() })

    val isDragSessionActive by remember(ui) {
        derivedStateOf { ui.activeDrag != null }
    }
    LaunchedEffect(isDragSessionActive) {
        if (!isDragSessionActive) {
            ui.layout.topPagePillBounds.clear()
            ui.layout.topActionRowBottomY = 0f
        }
    }

    // Edge-hover auto page switching while dragging over the Home Screen.
    // Generous 42dp edge strip so thumbs don't fight system back gesture or phone case edges.
    val edgeMarginPx = with(density) { 42.dp.toPx() }
    val deepBezelPx = with(density) { 22.dp.toPx() }
    val edgePushDeltaPx = with(density) { 6.dp.toPx() }
    val dragEdgeDirection by remember(ui, edgeMarginPx, deepBezelPx, edgePushDeltaPx, topChromeBlockY) {
        derivedStateOf {
            val drag = ui.activeDrag
            val width = ui.rootSize.width.toFloat()
            if (drag == null || !drag.isOverHomeCanvas || width <= 0f || drag.currentPosition.y < topChromeBlockY) {
                0
            } else if (drag.currentPosition.x < edgeMarginPx) {
                val startedInLeftEdge = drag.startPosition.x < edgeMarginPx
                val pushedIntentionally = drag.currentPosition.x <= deepBezelPx ||
                    (drag.startPosition.x - drag.currentPosition.x) >= edgePushDeltaPx
                if (!startedInLeftEdge || pushedIntentionally) -1 else 0
            } else if (drag.currentPosition.x > width - edgeMarginPx) {
                val startedInRightEdge = drag.startPosition.x > width - edgeMarginPx
                val pushedIntentionally = drag.currentPosition.x >= width - deepBezelPx ||
                    (drag.currentPosition.x - drag.startPosition.x) >= edgePushDeltaPx
                if (!startedInRightEdge || pushedIntentionally) +1 else 0
            } else {
                0
            }
        }
    }

    val latestPages by rememberUpdatedState(launcherState.pages)
    LaunchedEffect(dragEdgeDirection) {
        if (dragEdgeDirection == 0) return@LaunchedEffect
        while (true) {
            val pagesNow = latestPages
            val pageCount = pagesNow.size.coerceAtLeast(1)
            val current = pagerState.settledPage.coerceIn(0, pageCount - 1)
            val isCreatingNewPage = (dragEdgeDirection < 0 && current == 0) ||
                (dragEdgeDirection > 0 && current >= pageCount - 1)
            if (isCreatingNewPage && pagesNow.getOrNull(current)?.items.isNullOrEmpty()) {
                break
            }
            delay(if (isCreatingNewPage) 750L else 360L)
            val livePages = latestPages
            val liveCount = livePages.size.coerceAtLeast(1)
            val liveCurrent = pagerState.settledPage.coerceIn(0, liveCount - 1)
            if (dragEdgeDirection < 0) {
                if (liveCurrent > 0) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    pagerState.animateScrollToPage(liveCurrent - 1)
                } else if (liveCount < HomeGridConfig.MAX_PAGES && livePages.getOrNull(0)?.items?.isNotEmpty() == true) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    stateHolder.addHomePageAtLeft()
                    ui.activeDrag = ui.activeDrag?.let { active ->
                        active.copy(payload = shiftHomePayloadPageIndex(active.payload, +1))
                    }
                    callbacks.onShowToast("Added page on left")
                    // Let keyed HorizontalPager shift old Page 1 to index 1, then glide onto the new Page 0
                    delay(16L)
                    pagerState.animateScrollToPage(0)
                    break
                } else {
                    break
                }
            } else if (dragEdgeDirection > 0) {
                if (liveCurrent < liveCount - 1) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    pagerState.animateScrollToPage(liveCurrent + 1)
                } else if (liveCount < HomeGridConfig.MAX_PAGES && livePages.getOrNull(liveCurrent)?.items?.isNotEmpty() == true) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    val newIdx = stateHolder.addHomePage()
                    pagerState.animateScrollToPage(newIdx)
                    break
                } else {
                    break
                }
            }
        }
    }

    val drawerDropExtraPx = with(density) { 88.dp.toPx() }
    val getDrawerHomeDropY: () -> Float = {
        val activeDrawerTopY = if (ui.isDrawerOpen) ui.layout.fullDrawerTopY else ui.layout.embeddedDrawerTopY
        maxOf(effectiveTopRemoveBottomY, activeDrawerTopY + drawerDropExtraPx)
    }

    val hoverTarget by remember(
        ui,
        launcherState,
        stateHolder,
        currentPageIndex,
        effectiveTopRemoveBottomY,
        drawerDropExtraPx
    ) {
        derivedStateOf {
            val drag = ui.activeDrag
            if (drag == null || !drag.hasEnteredDragMode) {
                null
            } else {
                val activeDrawerTopY = if (ui.isDrawerOpen) ui.layout.fullDrawerTopY else ui.layout.embeddedDrawerTopY
                val dropY = maxOf(effectiveTopRemoveBottomY, activeDrawerTopY + drawerDropExtraPx)
                computeHoverTarget(
                    drag = drag,
                    state = launcherState,
                    stateHolder = stateHolder,
                    currentPageIndex = currentPageIndex,
                    rootSize = ui.rootSize,
                    topZoneHeightPx = effectiveTopRemoveBottomY,
                    drawerHomeDropY = dropY,
                    gridBounds = ui.layout.pageGridBounds[-1] ?: ui.layout.pageGridBounds[currentPageIndex],
                    pageScrollY = ui.layout.pageScrollOffsetsPx[currentPageIndex] ?: 0f,
                    homeTileBounds = ui.layout.homeTileBounds,
                    drawerTileBounds = ui.layout.drawerTileBounds,
                    topPagePillBounds = ui.layout.topPagePillBounds
                )
            }
        }
    }

    // Hovering briefly over a page pill in the Top Page Drop Bar switches to that page
    // so the user can either release immediately (quick move) or drop onto an exact cell.
    val hoveredTopPageIndex = (hoverTarget as? HoverTarget.TopPageDropZone)?.pageIndex
    LaunchedEffect(hoveredTopPageIndex) {
        val targetIdx = hoveredTopPageIndex ?: return@LaunchedEffect
        if (targetIdx == pagerState.currentPage) return@LaunchedEffect
        delay(320L)
        if (targetIdx in latestPages.indices && targetIdx != pagerState.currentPage) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            pagerState.animateScrollToPage(targetIdx)
        }
    }

    val activeDragFlags by remember(ui) {
        derivedStateOf {
            val drag = ui.activeDrag
            val entered = drag?.hasEnteredDragMode == true
            val payload = if (entered) drag?.payload else null
            val homeId = when (payload) {
                is DragPayload.HomeApp -> payload.itemId
                is DragPayload.HomeFolder -> payload.itemId
                is DragPayload.HomeResizable -> payload.itemId
                is DragPayload.HomePinnedShortcut -> payload.itemId
                is DragPayload.HomeContact -> payload.itemId
                else -> null
            }
            val inDrawer = drag != null && entered && !drag.promotedToHome && (
                payload is DragPayload.DrawerFolder ||
                    payload is DragPayload.DrawerApp ||
                    payload is DragPayload.DrawerShortcut ||
                    payload is DragPayload.DrawerContact ||
                    (payload is DragPayload.FolderApp && payload.fromLocation == FolderLocation.DRAWER) ||
                    (payload is DragPayload.FolderShortcut && payload.fromLocation == FolderLocation.DRAWER) ||
                    (payload is DragPayload.FolderContact && payload.fromLocation == FolderLocation.DRAWER) ||
                    (payload is DragPayload.FolderSubfolder && payload.fromLocation == FolderLocation.DRAWER)
                )
            ActiveDragDerivedFlags(
                isDragActive = entered,
                isOverHomeCanvas = drag?.isOverHomeCanvas == true,
                isDraggingInDrawer = inDrawer,
                draggedHomeItemId = homeId,
                draggedDrawerAppKey = (payload as? DragPayload.DrawerApp)?.appKey,
                draggedDrawerShortcutId = (payload as? DragPayload.DrawerShortcut)?.shortcutId,
                draggedDrawerContactLookupKey = (payload as? DragPayload.DrawerContact)?.lookupKey
            )
        }
    }

    val onEndDragAction: (Boolean) -> Unit = { wasShortLongPress ->
        handleLauncherDragEnd(
            wasShortLongPress = wasShortLongPress,
            ui = ui,
            context = context,
            stateHolder = stateHolder,
            pagerState = pagerState,
            scope = scope,
            appsByKey = appsByKey,
            topZoneHeightPx = effectiveTopRemoveBottomY,
            drawerHomeDropY = getDrawerHomeDropY(),
            callbacks = callbacks
        )
    }

    return LauncherDragSession(
        isDragSessionActive = isDragSessionActive,
        dragEdgeDirection = dragEdgeDirection,
        hoverTarget = hoverTarget,
        flags = activeDragFlags,
        getDrawerHomeDropY = getDrawerHomeDropY,
        onEndDragAction = onEndDragAction
    )
}
