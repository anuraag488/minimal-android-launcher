package com.anu.launcher

import com.anu.launcher.model.SmartHubSectionKeys

import com.anu.launcher.model.SmartHubContainerSource

import com.anu.launcher.data.addTokenToSmartHubContainer

import com.anu.launcher.model.BuiltinWidgetType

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
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.addContactToDrawer
import com.anu.launcher.data.addContactToFolder
import com.anu.launcher.data.addContactToHome
import com.anu.launcher.data.addPinnedShortcutToDrawer
import com.anu.launcher.data.addPinnedShortcutToFolder
import com.anu.launcher.data.addPinnedShortcutToHome
import com.anu.launcher.data.addTokenToSmartHubCard
import com.anu.launcher.data.hydrateShortcutIconAsync
import com.anu.launcher.data.addContactToDrawerReturningKey
import com.anu.launcher.data.addPinnedShortcutToDrawerReturningId

internal fun shiftHomePayloadPageIndex(payload: DragPayload, delta: Int): DragPayload = when (payload) {
    is DragPayload.HomeApp -> payload.copy(sourcePageIndex = payload.sourcePageIndex + delta)
    is DragPayload.HomeFolder -> payload.copy(sourcePageIndex = payload.sourcePageIndex + delta)
    is DragPayload.HomeWidget -> payload.copy(sourcePageIndex = payload.sourcePageIndex + delta)
    is DragPayload.HomeSmartHub -> payload.copy(sourcePageIndex = payload.sourcePageIndex + delta)
    is DragPayload.HomeBuiltinWidget -> payload.copy(sourcePageIndex = payload.sourcePageIndex + delta)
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
        pageScrollY = ui.layout.getPageScrollY(currentPageIndex),
        drawerTileBounds = ui.layout.drawerTileBounds,
        smartHubFolderBounds = ui.layout.smartHubFolderBounds,
        smartHubContainerBounds = ui.layout.smartHubContainerBounds,
        isFullDrawerOpen = ui.isDrawerOpen,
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
    if (finalHover is HoverTarget.SmartHubContainer) {
        dropCtx.handleSmartHubContainerDrop(effectivePayload, finalHover)
    } else if (finalHover is HoverTarget.HomeSmartHubCard) {
        dropCtx.handleSmartHubCardDrop(effectivePayload, finalHover)
    } else when (val payload = effectivePayload) {
        is DragPayload.DrawerFolder,
        is DragPayload.DrawerApp,
        is DragPayload.DrawerShortcut,
        is DragPayload.DrawerContact,
        is DragPayload.SearchAppShortcut,
        is DragPayload.SearchContact -> dropCtx.handleDrawerPayloadDrop(payload)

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

    fun dropFolderId(): String? = when (val h = finalHover) {
        is HoverTarget.HomeFolder -> h.folderId
        is HoverTarget.DrawerFolder -> h.folderId
        else -> null
    }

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

private fun DragDropContext.handleSmartHubContainerDrop(
    payload: DragPayload,
    target: HoverTarget.SmartHubContainer
) {
    ui.openFolderTarget = null
    closeDrawerAfterDrop()
    val resolved: Pair<String, String>? = when (payload) {
        is DragPayload.DrawerApp -> "app:${payload.appKey}" to (appsByKey[payload.appKey]?.label ?: "App")
        is DragPayload.HomeApp -> "app:${payload.appKey}" to (appsByKey[payload.appKey]?.label ?: "App")
        is DragPayload.FolderApp -> "app:${payload.appKey}" to (appsByKey[payload.appKey]?.label ?: "App")
        is DragPayload.DrawerShortcut -> "shortcut:${payload.shortcutId}" to (liveState.pinnedShortcuts[payload.shortcutId]?.label ?: "Shortcut")
        is DragPayload.HomePinnedShortcut -> "shortcut:${payload.shortcutId}" to (liveState.pinnedShortcuts[payload.shortcutId]?.label ?: "Shortcut")
        is DragPayload.FolderShortcut -> "shortcut:${payload.shortcutId}" to (liveState.pinnedShortcuts[payload.shortcutId]?.label ?: "Shortcut")
        is DragPayload.DrawerContact -> "contact:${payload.lookupKey}" to (liveState.cachedContacts[payload.lookupKey]?.displayName ?: "Contact")
        is DragPayload.HomeContact -> "contact:${payload.lookupKey}" to (liveState.cachedContacts[payload.lookupKey]?.displayName ?: "Contact")
        is DragPayload.FolderContact -> "contact:${payload.lookupKey}" to (liveState.cachedContacts[payload.lookupKey]?.displayName ?: "Contact")
        is DragPayload.DrawerFolder -> "folder:${payload.folderId}" to (liveState.resolveFolder(payload.folderId, appsByKey.keys)?.name ?: "Folder")
        is DragPayload.HomeFolder -> "folder:${payload.folderId}" to (liveState.resolveFolder(payload.folderId, appsByKey.keys)?.name ?: "Folder")
        is DragPayload.FolderSubfolder -> "folder:${payload.childFolderId}" to (liveState.folders[payload.childFolderId]?.name ?: "Folder")
        is DragPayload.SearchAppShortcut -> {
            val scItem = payload.shortcut
            val built = AppRepository.buildPinnedShortcutFromShortcutInfo(context, scItem.shortcutInfo)
            val (resolvedId, _) = stateHolder.addPinnedShortcutToDrawerReturningId(built)
            stateHolder.hydrateShortcutIconAsync(context, scItem.shortcutInfo)
            syncPinnedShortcutsForPkg(context, stateHolder, built.packageName)
            "shortcut:$resolvedId" to built.label
        }
        is DragPayload.SearchContact -> {
            val cached = payload.contact.toCachedContact()
            val (resolvedKey, _) = stateHolder.addContactToDrawerReturningKey(cached)
            "contact:$resolvedKey" to cached.displayName
        }
        else -> null
    }
    if (resolved == null) return
    val (token, itemLabel) = resolved
    val (added, targetName) = stateHolder.addTokenToSmartHubContainer(
        containerId = target.containerId,
        token = token
    )
    callbacks.onShowToast(
        if (added) "Added '$itemLabel' to $targetName"
        else "'$itemLabel' is already in $targetName"
    )
}

private fun DragDropContext.handleSmartHubCardDrop(
    payload: DragPayload,
    target: HoverTarget.HomeSmartHubCard
) {
    ui.openFolderTarget = null
    closeDrawerAfterDrop()
    val resolved: Pair<String, String>? = when (payload) {
        is DragPayload.DrawerApp -> "app:${payload.appKey}" to (appsByKey[payload.appKey]?.label ?: "App")
        is DragPayload.HomeApp -> "app:${payload.appKey}" to (appsByKey[payload.appKey]?.label ?: "App")
        is DragPayload.FolderApp -> "app:${payload.appKey}" to (appsByKey[payload.appKey]?.label ?: "App")
        is DragPayload.DrawerShortcut -> "shortcut:${payload.shortcutId}" to (liveState.pinnedShortcuts[payload.shortcutId]?.label ?: "Shortcut")
        is DragPayload.HomePinnedShortcut -> "shortcut:${payload.shortcutId}" to (liveState.pinnedShortcuts[payload.shortcutId]?.label ?: "Shortcut")
        is DragPayload.FolderShortcut -> "shortcut:${payload.shortcutId}" to (liveState.pinnedShortcuts[payload.shortcutId]?.label ?: "Shortcut")
        is DragPayload.DrawerContact -> "contact:${payload.lookupKey}" to (liveState.cachedContacts[payload.lookupKey]?.displayName ?: "Contact")
        is DragPayload.HomeContact -> "contact:${payload.lookupKey}" to (liveState.cachedContacts[payload.lookupKey]?.displayName ?: "Contact")
        is DragPayload.FolderContact -> "contact:${payload.lookupKey}" to (liveState.cachedContacts[payload.lookupKey]?.displayName ?: "Contact")
        is DragPayload.DrawerFolder -> "folder:${payload.folderId}" to (liveState.resolveFolder(payload.folderId, appsByKey.keys)?.name ?: "Folder")
        is DragPayload.HomeFolder -> "folder:${payload.folderId}" to (liveState.resolveFolder(payload.folderId, appsByKey.keys)?.name ?: "Folder")
        is DragPayload.FolderSubfolder -> "folder:${payload.childFolderId}" to (liveState.folders[payload.childFolderId]?.name ?: "Folder")
        is DragPayload.SearchAppShortcut -> {
            val scItem = payload.shortcut
            val built = AppRepository.buildPinnedShortcutFromShortcutInfo(context, scItem.shortcutInfo)
            val (resolvedId, _) = stateHolder.addPinnedShortcutToDrawerReturningId(built)
            stateHolder.hydrateShortcutIconAsync(context, scItem.shortcutInfo)
            syncPinnedShortcutsForPkg(context, stateHolder, built.packageName)
            "shortcut:$resolvedId" to built.label
        }
        is DragPayload.SearchContact -> {
            val cached = payload.contact.toCachedContact()
            val (resolvedKey, _) = stateHolder.addContactToDrawerReturningKey(cached)
            "contact:$resolvedKey" to cached.displayName
        }
        else -> null
    }
    if (resolved == null) return
    val (token, itemLabel) = resolved
    val (added, targetName) = stateHolder.addTokenToSmartHubCard(
        cardId = target.cardId,
        token = token
    )
    callbacks.onShowToast(
        if (added) "Added '$itemLabel' to $targetName"
        else "'$itemLabel' is already in $targetName"
    )
}

private fun DragDropContext.handleDrawerPayloadDrop(payload: DragPayload) {
    val dropOnHome = drag.promotedToHome || finalHover == HoverTarget.TopHomeDropZone
    when (payload) {
        is DragPayload.DrawerFolder -> {
            val folder = liveState.resolveFolder(payload.folderId, appsByKey.keys)
            if (finalHover is HoverTarget.DrawerFolder && !SmartFolders.isSmartFolder(payload.folderId)) {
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
            } else if (dropOnHome) {
                val linked = stateHolder.linkFolderToHome(payload.folderId, livePageIndex, preferredGridCell())
                closeDrawerAfterDrop()
                if (linked && folder != null) {
                    callbacks.onShowToast("Linked '${folder.name}' to Home Screen")
                } else if (folder != null) {
                    callbacks.onShowToast("'${folder.name}' is already linked on Home")
                }
            }
        }

        is DragPayload.DrawerApp -> {
            if (dropOnHome) {
                closeDrawerAfterDrop()
                when (finalHover) {
                    is HoverTarget.HomeSmartHubCard -> {
                        val app = appsByKey[payload.appKey]
                        val (added, targetName) = stateHolder.addTokenToSmartHubCard(
                            cardId = finalHover.cardId,
                            token = "app:${payload.appKey}"
                        )
                        if (app != null) {
                            callbacks.onShowToast(
                                if (added) "Added '${app.label}' to $targetName"
                                else "'${app.label}' is already in $targetName"
                            )
                        }
                    }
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
                    is HoverTarget.DrawerFolder -> {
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
                    is HoverTarget.HomeFolder, is HoverTarget.DrawerFolder -> {
                        val targetFolderId = dropFolderId() ?: ""
                        if (stateHolder.dropPinnedShortcutIntoFolder(
                                folderId = targetFolderId,
                                shortcutId = payload.shortcutId,
                                draggedHomeItemId = null,
                                removeFromDrawer = finalHover is HoverTarget.DrawerFolder
                            )
                        ) {
                            callbacks.onShowToast("Added to ${folderName(targetFolderId)}")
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
                    is HoverTarget.HomeFolder, is HoverTarget.DrawerFolder -> {
                        val targetFolderId = dropFolderId() ?: ""
                        if (stateHolder.dropContactIntoFolder(
                                folderId = targetFolderId,
                                lookupKey = payload.lookupKey,
                                draggedHomeItemId = null,
                                removeFromDrawer = finalHover is HoverTarget.DrawerFolder && liveState.isContactInDrawer(payload.lookupKey)
                            )
                        ) {
                            callbacks.onShowToast("Added to ${folderName(targetFolderId)}")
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

        is DragPayload.SearchAppShortcut -> {
            val scItem = payload.shortcut
            val built = AppRepository.buildPinnedShortcutFromShortcutInfo(context, scItem.shortcutInfo)
            val syncAndHydrate = {
                stateHolder.hydrateShortcutIconAsync(context, scItem.shortcutInfo)
                syncPinnedShortcutsForPkg(context, stateHolder, built.packageName)
            }
            when (finalHover) {
                is HoverTarget.HomeFolder, is HoverTarget.DrawerFolder -> {
                    val targetFolderId = dropFolderId() ?: ""
                    if (stateHolder.addPinnedShortcutToFolder(built, targetFolderId)) {
                        syncAndHydrate()
                        if (dropOnHome) closeDrawerAfterDrop()
                        callbacks.onShowToast("Added '${built.label}' to ${folderName(targetFolderId)}")
                    }
                }
                is HoverTarget.HomeSmartHubCard -> {
                    val (resolvedId, _) = stateHolder.addPinnedShortcutToDrawerReturningId(built)
                    syncAndHydrate()
                    val (added, targetName) = stateHolder.addTokenToSmartHubCard(
                        cardId = finalHover.cardId,
                        token = "shortcut:$resolvedId"
                    )
                    closeDrawerAfterDrop()
                    callbacks.onShowToast(
                        if (added) "Added '${built.label}' to $targetName"
                        else "'${built.label}' is already in $targetName"
                    )
                }
                is HoverTarget.HomeAppDrawerCard -> {
                    val added = stateHolder.addPinnedShortcutToDrawer(built)
                    syncAndHydrate()
                    closeDrawerAfterDrop()
                    callbacks.onShowToast(
                        if (added) "Added '${built.label}' to App Drawer"
                        else "'${built.label}' is already in App Drawer"
                    )
                }
                else -> if (dropOnHome) {
                    val pinned = stateHolder.addPinnedShortcutToHome(
                        shortcut = built,
                        pageIndex = livePageIndex,
                        preferredCell = preferredGridCell()
                    )
                    syncAndHydrate()
                    closeDrawerAfterDrop()
                    callbacks.onShowToast(
                        if (pinned) "Pinned '${built.label}' to Page ${livePageIndex + 1}"
                        else "'${built.label}' is already on this page"
                    )
                }
            }
        }

        is DragPayload.SearchContact -> {
            val cached = payload.contact.toCachedContact()
            when (finalHover) {
                is HoverTarget.HomeFolder, is HoverTarget.DrawerFolder -> {
                    val targetFolderId = dropFolderId() ?: ""
                    if (stateHolder.addContactToFolder(cached, targetFolderId)) {
                        if (dropOnHome) closeDrawerAfterDrop()
                        callbacks.onShowToast("Added '${cached.displayName}' to ${folderName(targetFolderId)}")
                    }
                }
                is HoverTarget.HomeSmartHubCard -> {
                    val (resolvedKey, _) = stateHolder.addContactToDrawerReturningKey(cached)
                    val (added, targetName) = stateHolder.addTokenToSmartHubCard(
                        cardId = finalHover.cardId,
                        token = "contact:$resolvedKey"
                    )
                    closeDrawerAfterDrop()
                    callbacks.onShowToast(
                        if (added) "Added '${cached.displayName}' to $targetName"
                        else "'${cached.displayName}' is already in $targetName"
                    )
                }
                is HoverTarget.HomeAppDrawerCard -> {
                    val added = stateHolder.addContactToDrawer(cached)
                    closeDrawerAfterDrop()
                    callbacks.onShowToast(
                        if (added) "Added '${cached.displayName}' to App Drawer"
                        else "'${cached.displayName}' is already in App Drawer"
                    )
                }
                else -> if (dropOnHome) {
                    val pinned = stateHolder.addContactToHome(
                        contact = cached,
                        pageIndex = livePageIndex,
                        preferredCell = preferredGridCell()
                    )
                    closeDrawerAfterDrop()
                    callbacks.onShowToast(
                        if (pinned) "Pinned '${cached.displayName}' to Page ${livePageIndex + 1}"
                        else "'${cached.displayName}' is already on this page"
                    )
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
            is HoverTarget.HomeFolder, is HoverTarget.DrawerFolder -> {
                val targetFolderId = dropFolderId() ?: ""
                stateHolder.dropAppIntoFolder(
                    folderId = targetFolderId,
                    appKey = payload.appKey,
                    draggedHomeItemId = payload.itemId
                )
                callbacks.onShowToast("Added to ${folderName(targetFolderId)}")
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
                is DragPayload.HomeSmartHub -> "Smart Hub removed" to true
                is DragPayload.HomeBuiltinWidget ->
                    "${payload.type.defaultTitle} widget removed" to (payload.type == BuiltinWidgetType.NOTIFICATIONS)
            }
            when (finalHover) {
                HoverTarget.TopRemoveZone -> {
                    if (ui.resizingWidgetId == itemId) ui.resizingWidgetId = null
                    if (clearNotifRuntime) NotificationUiRuntimeStore.clearCard(context, itemId)
                    stateHolder.removeHomeItem(itemId)
                    callbacks.onShowToast(removedToast)
                }
                is HoverTarget.HomeFolder, is HoverTarget.DrawerFolder -> {
                    val targetFolderId = dropFolderId() ?: ""
                    if (payload is DragPayload.HomeWidget) {
                        if (ui.resizingWidgetId == itemId) ui.resizingWidgetId = null
                        if (stateHolder.moveHomeWidgetToFolder(itemId, targetFolderId)) {
                            callbacks.onShowToast("Placed widget inside ${folderName(targetFolderId)}")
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
                is HoverTarget.HomeFolder, is HoverTarget.DrawerFolder -> {
                    val targetFolderId = dropFolderId() ?: ""
                    if (stateHolder.dropPinnedShortcutIntoFolder(
                            folderId = targetFolderId,
                            shortcutId = payload.shortcutId,
                            draggedHomeItemId = payload.itemId
                        )
                    ) {
                        callbacks.onShowToast("Moved shortcut into ${folderName(targetFolderId)}")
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
            is HoverTarget.HomeFolder, is HoverTarget.DrawerFolder -> {
                val targetFolderId = dropFolderId() ?: ""
                if (stateHolder.dropContactIntoFolder(
                        folderId = targetFolderId,
                        lookupKey = payload.lookupKey,
                        draggedHomeItemId = payload.itemId
                    )
                ) {
                    callbacks.onShowToast("Moved contact into ${folderName(targetFolderId)}")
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
                        } else if (SmartFolders.isOtherAppsFolder(payload.folderId)) {
                            callbacks.onShowToast("Drag into a folder or hide from App Drawer to remove from Other")
                        } else {
                            stateHolder.removeFromMostUsed(payload.appKey)
                            callbacks.onShowToast("Removed from Most Used")
                        }
                    }
                    is HoverTarget.HomeFolder, is HoverTarget.DrawerFolder -> {
                        val targetFolderId = dropFolderId() ?: ""
                        if (stateHolder.moveFolderAppToFolder(
                                sourceFolderId = payload.folderId,
                                targetFolderId = targetFolderId,
                                appKey = payload.appKey,
                                removeFromSourceFolder = removeFromSrc
                            )
                        ) {
                            callbacks.onShowToast("Moved to ${folderName(targetFolderId)}")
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
                                callbacks.onShowToast("Created Home folder")
                            }
                        }
                    }
                    else -> {
                        if (finalHover is HoverTarget.HomeGridSlot && !finalHover.canPlace && !droppedOnPageBar) {
                            callbacks.onShowToast("No free space here — drop on a folder or another page")
                        } else {
                            val placed = stateHolder.moveFolderAppToHome(
                                sourceFolderId = payload.folderId,
                                appKey = payload.appKey,
                                targetPageIndex = livePageIndex,
                                preferredCell = preferredGridCell(),
                                removeFromSourceFolder = false
                            )
                            if (app != null) {
                                callbacks.onShowToast(
                                    if (placed) "Pinned '${app.label}' to Page ${livePageIndex + 1}"
                                    else "'${app.label}' is already on this page"
                                )
                            }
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
                    is HoverTarget.HomeFolder, is HoverTarget.DrawerFolder -> {
                        val targetFolderId = dropFolderId() ?: ""
                        if (stateHolder.moveFolderShortcutToFolder(
                                sourceFolderId = payload.folderId,
                                targetFolderId = targetFolderId,
                                shortcutId = payload.shortcutId,
                                removeFromSourceFolder = removeFromSrc
                            )
                        ) {
                            callbacks.onShowToast("Moved shortcut into ${folderName(targetFolderId)}")
                        }
                    }
                    else -> {
                        if (finalHover is HoverTarget.HomeGridSlot && !finalHover.canPlace && !droppedOnPageBar) {
                            callbacks.onShowToast("No free space here — drop on a folder or another page")
                        } else {
                            val placed = stateHolder.moveFolderShortcutToHome(
                                folderId = payload.folderId,
                                shortcutId = payload.shortcutId,
                                targetPageIndex = livePageIndex,
                                preferredCell = preferredGridCell(),
                                removeFromSourceFolder = false
                            )
                            if (sc != null) {
                                syncPinnedShortcutsForPkg(context, stateHolder, sc.packageName)
                                callbacks.onShowToast(
                                    if (placed) "Pinned '${sc.label}' to Page ${livePageIndex + 1}"
                                    else "'${sc.label}' is already on this page"
                                )
                            }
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
                    is HoverTarget.HomeFolder, is HoverTarget.DrawerFolder -> {
                        val targetFolderId = dropFolderId() ?: ""
                        if (stateHolder.dropContactIntoFolder(
                                folderId = targetFolderId,
                                lookupKey = payload.lookupKey,
                                sourceFolderId = if (removeFromSrc) payload.folderId else null
                            )
                        ) {
                            callbacks.onShowToast("Moved contact into ${folderName(targetFolderId)}")
                        }
                    }
                    else -> {
                        if (finalHover is HoverTarget.HomeGridSlot && !finalHover.canPlace && !droppedOnPageBar) {
                            callbacks.onShowToast("No free space here — drop on a folder or another page")
                        } else {
                            val placed = stateHolder.moveFolderContactToHome(
                                folderId = payload.folderId,
                                lookupKey = payload.lookupKey,
                                targetPageIndex = livePageIndex,
                                preferredCell = preferredGridCell(),
                                removeFromSourceFolder = false
                            )
                            if (contact != null) {
                                callbacks.onShowToast(
                                    if (placed) "Pinned '${contact.displayName}' to Page ${livePageIndex + 1}"
                                    else "'${contact.displayName}' is already on this page"
                                )
                            }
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
                    is HoverTarget.HomeFolder, is HoverTarget.DrawerFolder -> {
                        val targetFolderId = dropFolderId() ?: ""
                        val moved = stateHolder.addExistingFolderToFolder(
                            parentFolderId = targetFolderId,
                            childFolderId = payload.childFolderId,
                            sourceParentFolderId = payload.parentFolderId
                        )
                        callbacks.onShowToast(
                            if (moved) "Moved '${child?.name ?: "folder"}' into ${folderName(targetFolderId)}"
                            else "Cannot nest a folder inside itself"
                        )
                    }
                    else -> {
                        if (finalHover is HoverTarget.HomeGridSlot && !finalHover.canPlace && !droppedOnPageBar) {
                            callbacks.onShowToast("No free space here — drop on a folder or another page")
                        } else {
                            val placed = stateHolder.moveChildFolderToHome(
                                parentFolderId = payload.parentFolderId,
                                childFolderId = payload.childFolderId,
                                targetPageIndex = livePageIndex,
                                preferredCell = preferredGridCell(),
                                removeFromParent = false
                            )
                            if (child != null) {
                                callbacks.onShowToast(
                                    if (placed) "Pinned '${child.name}' to Page ${livePageIndex + 1}"
                                    else "'${child.name}' is already on Home"
                                )
                            }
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
    drawerTileBounds: Map<String, Rect>,
    smartHubFolderBounds: Map<String, Pair<String, Rect>> = emptyMap(),
    smartHubContainerBounds: Map<String, Triple<String, String, Rect>> = emptyMap(),
    isFullDrawerOpen: Boolean = false,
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

    fun hitTestDrawerOrSmartHubFolder(): HoverTarget.DrawerFolder? {
        if (p is DragPayload.DrawerFolder && SmartFolders.isSmartFolder(p.folderId)) return null
        for ((key, rect) in drawerTileBounds) {
            val folderId = when {
                key.startsWith("folder:") -> key.removePrefix("folder:")
                key.startsWith("recent_folder:") -> key.removePrefix("recent_folder:")
                else -> continue
            }
            if (SmartFolders.isSmartFolder(folderId) || folderId !in state.folders) continue
            if (folderId == sourceFolderId || folderId == draggedSubfolderId) continue
            if (rect.width > 1f && rect.height > 1f && rect.contains(pos)) {
                return HoverTarget.DrawerFolder(folderId)
            }
        }
        if (!isFullDrawerOpen && smartHubFolderBounds.isNotEmpty()) {
            for ((folderId, rect) in smartHubFolderBounds.values) {
                if (SmartFolders.isSmartFolder(folderId) || folderId !in state.folders) continue
                if (folderId == sourceFolderId || folderId == draggedSubfolderId) continue
                if (rect.width > 1f && rect.height > 1f && rect.contains(pos)) {
                    return HoverTarget.DrawerFolder(folderId)
                }
            }
        }
        return null
    }

    val isDrawerSideDrag = !drag.promotedToHome && (
        p is DragPayload.DrawerFolder ||
            p is DragPayload.DrawerApp ||
            p is DragPayload.DrawerShortcut ||
            p is DragPayload.DrawerContact ||
            p is DragPayload.SearchAppShortcut ||
            p is DragPayload.SearchContact ||
            (p is DragPayload.FolderApp && p.fromLocation == FolderLocation.DRAWER) ||
            (p is DragPayload.FolderShortcut && p.fromLocation == FolderLocation.DRAWER) ||
            (p is DragPayload.FolderContact && p.fromLocation == FolderLocation.DRAWER) ||
            (p is DragPayload.FolderSubfolder && p.fromLocation == FolderLocation.DRAWER)
        )

    // 1. Drawer folder/app/shortcut/contact (or item dragged from a Drawer folder) staying inside Drawer
    if (isDrawerSideDrag) {
        if (pos.y < topZoneHeightPx) {
            return HoverTarget.TopHomeDropZone
        }
        hitTestDrawerOrSmartHubFolder()?.let { return it }
        if (pos.y < drawerHomeDropY) {
            return HoverTarget.TopHomeDropZone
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
            is DragPayload.DrawerContact,
            is DragPayload.SearchAppShortcut,
            is DragPayload.SearchContact -> {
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

    fun resolveHomeTileRect(item: HomeItem): Rect? {
        val gb = gridBounds ?: return null
        if (gb.width < 1f || gb.height < 1f) return null
        val subCellW = gb.width / state.subColumns.coerceAtLeast(1)
        val subCellH = gb.height / state.subRows.coerceAtLeast(1)
        val left = gb.left + item.col * subCellW
        val top = gb.top + item.row * subCellH - pageScrollY
        return Rect(
            left = left,
            top = top,
            right = left + item.colSpan * subCellW,
            bottom = top + item.rowSpan * subCellH
        )
    }

    // 3. Hit-test existing Home apps/folders for merging, swapping, or dropping into folders
    val isEnlargedHomeFolderDrag = p is DragPayload.HomeFolder &&
        (p.colSpan > HomeGridConfig.SUBGRID_SCALE || p.rowSpan > HomeGridConfig.SUBGRID_SCALE)
    if (p !is DragPayload.DrawerFolder && !isEnlargedHomeFolderDrag && (p !is DragPayload.HomeResizable || p is DragPayload.HomeWidget)) {
        for (item in page.items) {
            if (item.id == excludedItemId) continue
            val rect = resolveHomeTileRect(item) ?: continue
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
                            p !is DragPayload.SearchAppShortcut &&
                            p !is DragPayload.SearchContact &&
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
                            item.folderId != draggedSubfolderId &&
                            !(p is DragPayload.HomeFolder && item.isEnlargedCard)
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

    // 3b. Hit-test visible folders inside Smart Hub containers or embedded App Drawer Widgets on Home
    if (!isFullDrawerOpen && p !is DragPayload.HomeFolder && (p !is DragPayload.HomeResizable || p is DragPayload.HomeWidget)) {
        hitTestDrawerOrSmartHubFolder()?.let { return it }
    }

    // 3b2. Hit-test visible Smart Hub containers (Manual picks, Pinned, or single-folder Folder Contents)
    if (!isFullDrawerOpen && p !is DragPayload.HomeResizable && smartHubContainerBounds.isNotEmpty()) {
        val pageHubIds = page.items.filterIsInstance<HomeItem.SmartHub>().mapTo(HashSet()) { it.id }
        val draggedToken: String? = when (p) {
            is DragPayload.DrawerApp -> "app:${p.appKey}"
            is DragPayload.HomeApp -> "app:${p.appKey}"
            is DragPayload.FolderApp -> "app:${p.appKey}"
            is DragPayload.DrawerShortcut -> "shortcut:${p.shortcutId}"
            is DragPayload.HomePinnedShortcut -> "shortcut:${p.shortcutId}"
            is DragPayload.FolderShortcut -> "shortcut:${p.shortcutId}"
            is DragPayload.DrawerContact -> "contact:${p.lookupKey}"
            is DragPayload.HomeContact -> "contact:${p.lookupKey}"
            is DragPayload.FolderContact -> "contact:${p.lookupKey}"
            is DragPayload.DrawerFolder -> "folder:${p.folderId}"
            is DragPayload.HomeFolder -> "folder:${p.folderId}"
            is DragPayload.FolderSubfolder -> "folder:${p.childFolderId}"
            is DragPayload.SearchAppShortcut -> "search_shortcut:"
            is DragPayload.SearchContact -> "search_contact:"
            else -> null
        }
        val isFolderDrag = draggedToken?.startsWith("folder:") == true
        if (draggedToken != null) {
            for ((cardId, containerId, rect) in smartHubContainerBounds.values) {
                if (cardId !in pageHubIds) continue
                if (rect.width <= 1f || rect.height <= 1f || !rect.contains(pos)) continue
                val container = state.smartHubContainers.firstOrNull { it.id == containerId } ?: continue
                val acceptsDrop = when {
                    SmartHubContainerSource.MANUAL in container.sources ->
                        draggedToken !in container.manualItemTokens
                    SmartHubContainerSource.PINNED in container.sources -> {
                        if (isFolderDrag) false
                        else when {
                            draggedToken.startsWith("app:") -> !state.isAppPinnedInDrawer(draggedToken.removePrefix("app:"))
                            draggedToken.startsWith("shortcut:") -> !state.isShortcutPinnedInDrawer(draggedToken.removePrefix("shortcut:"))
                            draggedToken.startsWith("contact:") -> !state.isContactPinnedInDrawer(draggedToken.removePrefix("contact:"))
                            else -> true
                        }
                    }
                    SmartHubContainerSource.FOLDER_CONTENTS in container.sources && container.sourceFolderIds.size == 1 -> {
                        val fid = container.sourceFolderIds.first()
                        val folder = state.folders[fid]
                        if (folder == null || SmartFolders.isSmartFolder(fid)) false
                        else when {
                            draggedToken.startsWith("app:") -> draggedToken.removePrefix("app:") !in folder.appKeys
                            draggedToken.startsWith("shortcut:") -> draggedToken.removePrefix("shortcut:") !in folder.shortcutIds
                            draggedToken.startsWith("contact:") -> draggedToken.removePrefix("contact:") !in folder.contactLookupKeys
                            draggedToken.startsWith("folder:") -> {
                                val srcFid = draggedToken.removePrefix("folder:")
                                srcFid != fid && !SmartFolders.isSmartFolder(srcFid) && srcFid !in folder.childFolderIds
                            }
                            else -> true
                        }
                    }
                    else -> false
                }
                if (acceptsDrop) {
                    return HoverTarget.SmartHubContainer(
                        cardId = cardId,
                        containerId = container.id,
                        containerTitle = container.title
                    )
                }
            }
        }
    }

    // 3c. Hit-test Home Smart Hub & App Drawer cards (covers empty Manual picks, card padding & gaps
    //     so the page grid does not hijack Smart Hub-to-Smart Hub drops)
    if (!isFullDrawerOpen && p !is DragPayload.HomeResizable) {
        val isSearchItem = p is DragPayload.SearchAppShortcut || p is DragPayload.SearchContact
        val hubDragToken: String? = when (p) {
            is DragPayload.DrawerApp -> "app:${p.appKey}"
            is DragPayload.HomeApp -> "app:${p.appKey}"
            is DragPayload.FolderApp -> "app:${p.appKey}"
            is DragPayload.DrawerShortcut -> "shortcut:${p.shortcutId}"
            is DragPayload.HomePinnedShortcut -> "shortcut:${p.shortcutId}"
            is DragPayload.FolderShortcut -> "shortcut:${p.shortcutId}"
            is DragPayload.DrawerContact -> "contact:${p.lookupKey}"
            is DragPayload.HomeContact -> "contact:${p.lookupKey}"
            is DragPayload.FolderContact -> "contact:${p.lookupKey}"
            is DragPayload.DrawerFolder -> "folder:${p.folderId}"
            is DragPayload.HomeFolder -> "folder:${p.folderId}"
            is DragPayload.FolderSubfolder -> "folder:${p.childFolderId}"
            else -> null
        }
        val isFolderPayload = hubDragToken?.startsWith("folder:") == true
        for (item in page.items) {
            val rect = resolveHomeTileRect(item) ?: continue
            if (!rect.contains(pos)) continue
            when (item) {
                is HomeItem.SmartHub -> {
                    if (isSearchItem) {
                        return HoverTarget.HomeSmartHubCard(item.id)
                    }
                    if (hubDragToken != null) {
                        val hubContainers = (if (item.enabledContainerIdsOverride != null) {
                            val allowed = item.enabledContainerIdsOverride.toSet()
                            state.smartHubContainers.filter { it.id in allowed }
                        } else {
                            state.smartHubContainers.filter { it.enabled }
                        }).filterNot { SmartHubSectionKeys.forContainer(it.id) in item.disabledSectionTokens }
                        val manualTarget = hubContainers.firstOrNull { SmartHubContainerSource.MANUAL in it.sources }
                        val pinnedTarget = hubContainers.firstOrNull { SmartHubContainerSource.PINNED in it.sources }
                        val hubAccepts = when {
                            manualTarget != null -> hubDragToken !in manualTarget.manualItemTokens
                            pinnedTarget != null && !isFolderPayload -> when {
                                hubDragToken.startsWith("app:") -> !state.isAppPinnedInDrawer(hubDragToken.removePrefix("app:"))
                                hubDragToken.startsWith("shortcut:") -> !state.isShortcutPinnedInDrawer(hubDragToken.removePrefix("shortcut:"))
                                hubDragToken.startsWith("contact:") -> !state.isContactPinnedInDrawer(hubDragToken.removePrefix("contact:"))
                                else -> false
                            }
                            else -> false
                        }
                        if (hubAccepts) {
                            return HoverTarget.HomeSmartHubCard(item.id)
                        }
                    }
                }
                is HomeItem.BuiltinWidget -> if (isSearchItem && item.type == BuiltinWidgetType.APP_DRAWER) {
                    return HoverTarget.HomeAppDrawerCard(item.id)
                }
                else -> Unit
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
            is DragPayload.HomeFolder -> pl.colSpan to pl.rowSpan
            else -> iconSpan to iconSpan
        }
        val subCellW = gridBounds.width / subCols
        val subCellH = gridBounds.height / viewportSubRows
        val effectiveScrollY = if (page.verticalScrollEnabled) pageScrollY else 0f
        val clampedX = pos.x.coerceIn(gridBounds.left, (gridBounds.right - 1f).coerceAtLeast(gridBounds.left))
        val clampedY = pos.y.coerceIn(gridBounds.top, (gridBounds.bottom - 1f).coerceAtLeast(gridBounds.top))
        val rawSubCol = floor((clampedX - gridBounds.left) / subCellW).toInt()
        val rawSubRow = floor((clampedY - gridBounds.top + effectiveScrollY) / subCellH).toInt()

        val useSubSnap = state.settings.subGridPositioning ||
            drag.payload is DragPayload.HomeResizable ||
            (drag.payload is DragPayload.HomeFolder && (colSpan > iconSpan || rowSpan > iconSpan))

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
