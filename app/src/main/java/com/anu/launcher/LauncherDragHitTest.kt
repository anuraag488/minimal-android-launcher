package com.anu.launcher

import android.content.Context
import androidx.compose.foundation.pager.PagerState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.addAppToHome
import com.anu.launcher.data.addContactToFolder
import com.anu.launcher.data.addContactToHome
import com.anu.launcher.data.addExistingFolderToFolder
import com.anu.launcher.data.addHomePage
import com.anu.launcher.data.addHomePageAtLeft
import com.anu.launcher.data.addPinnedShortcutToFolder
import com.anu.launcher.data.addPinnedShortcutToHome
import com.anu.launcher.data.applyHomeGridReflow
import com.anu.launcher.data.computeHomeGridReflow
import com.anu.launcher.data.dropAppIntoFolder
import com.anu.launcher.data.dropContactIntoFolder
import com.anu.launcher.data.dropPinnedShortcutIntoFolder
import com.anu.launcher.data.hydrateShortcutIconAsync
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
import com.anu.launcher.data.removeFromFrequent
import com.anu.launcher.data.removeHomeItem
import com.anu.launcher.data.removeShortcutFromFolder
import com.anu.launcher.data.swapHomeItemsOnPage
import com.anu.launcher.model.ActiveDrag
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.DragOrigin
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.DraggedEntity
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.GridCell
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HomePage
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.UsageKeys
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.service.NotificationHub
import kotlinx.coroutines.CoroutineScope
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.launch
import kotlin.math.floor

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
    workspaceOffsetYPx: Float = 0f,
    callbacks: LauncherActivityCallbacks
) {
    val drag = ui.activeDrag
    ui.activeDrag = null
    if (drag == null) return

    if (wasShortLongPress || !drag.hasEnteredDragMode) {
        if (ui.activeContextMenu == null) {
            ui.showImmediateLongPressOverlay(drag.payload, stateHolder, appsByKey, drag.currentPosition)
        }
        return
    }

    ui.dismissImmediateOverlays()

    val liveState = stateHolder.state
    val currentPageIndex = pagerState.currentPage.coerceIn(0, (liveState.pages.size - 1).coerceAtLeast(0))
    val rawGridBounds = ui.layout.pageGridBounds[-1] ?: ui.layout.pageGridBounds[currentPageIndex]
    val zoomedGridBounds = transformGridBoundsForDragZoom(
        unscaled = rawGridBounds,
        isZoomedOut = drag.isOverHomeCanvas,
        offsetYPx = workspaceOffsetYPx
    )
    val finalHover = computeHoverTarget(
        drag = drag,
        state = liveState,
        currentPageIndex = currentPageIndex,
        rootSize = ui.rootSize,
        topZoneHeightPx = topZoneHeightPx,
        drawerHomeDropY = drawerHomeDropY,
        gridBounds = zoomedGridBounds,
        pageScrollY = ui.layout.getPageScrollY(currentPageIndex),
        drawerTileBounds = ui.layout.drawerTileBounds,
        widgetFolderBounds = ui.layout.widgetFolderBounds,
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
            val dragFolder = drag.payload.entity as? DraggedEntity.Folder
            val isDuplicateHomeFolder = dragFolder != null &&
                drag.payload.origin !is DragOrigin.Home &&
                liveState.isFolderOnHome(dragFolder.folderId)
            if (isDuplicateHomeFolder) {
                droppedOnPageBar = false
                callbacks.onShowToast("'${liveState.folders[dragFolder.folderId]?.name ?: "Folder"}' is already linked on Home")
            } else {
                droppedOnPageBar = true
                if (finalHover.atLeft) {
                    if (stateHolder.addHomePageAtLeft()) {
                        livePageIndex = 0
                        effectivePayload = drag.payload.shiftSourcePageIndex(+1)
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
        }
        else -> Unit
    }

    DragDropExecutor(
        ui = ui,
        context = context,
        stateHolder = stateHolder,
        liveState = stateHolder.state,
        appsByKey = appsByKey,
        drag = drag,
        payload = effectivePayload,
        finalHover = finalHover,
        livePageIndex = livePageIndex,
        droppedOnPageBar = droppedOnPageBar,
        callbacks = callbacks
    ).execute()

    stateHolder.pruneEmptyPagesIfEnabled()
    scrollToPageAfterDrop?.let { targetIdx ->
        val pagesAfterPrune = stateHolder.state.pages
        val resolvedIdx = scrollToPageIdAfterDrop
            ?.let { id -> pagesAfterPrune.indexOfFirst { it.id == id }.takeIf { it >= 0 } }
            ?: targetIdx
        val safeTarget = resolvedIdx.coerceIn(0, (pagesAfterPrune.size - 1).coerceAtLeast(0))
        scope.launch {
            withFrameNanos { }
            pagerState.animateScrollToPage(safeTarget)
        }
    }
}

/**
 * Orthogonal drop executor organized by destination target rather than a 19-branch payload matrix.
 */
private class DragDropExecutor(
    val ui: LauncherUiState,
    val context: Context,
    val stateHolder: LauncherStateHolder,
    val liveState: LauncherState,
    val appsByKey: Map<String, AppInfo>,
    val drag: ActiveDrag,
    val payload: DragPayload,
    val finalHover: HoverTarget?,
    val livePageIndex: Int,
    val droppedOnPageBar: Boolean,
    val callbacks: LauncherActivityCallbacks
) {
    private val entity: DraggedEntity = payload.entity
    private val origin: DragOrigin = payload.origin
    private val onHomeCanvas: Boolean = when (origin) {
        is DragOrigin.Home -> true
        is DragOrigin.Drawer,
        is DragOrigin.Search -> drag.promotedToHome || finalHover == HoverTarget.TopHomeDropZone
        is DragOrigin.Folder -> origin.location == FolderLocation.HOME ||
            drag.promotedToHome ||
            finalHover == HoverTarget.TopHomeDropZone
    }

    private fun folderName(folderId: String): String = liveState.folders[folderId]?.name ?: "folder"

    private fun preferredGridCell(): GridCell? = (finalHover as? HoverTarget.HomeGridSlot)?.let {
        GridCell(it.rect.col, it.rect.row)
    }

    private fun isAlreadyPlacedOnTarget(): Boolean {
        val targetPage = stateHolder.state.pages.getOrNull(livePageIndex) ?: return false
        return when (val e = entity) {
            is DraggedEntity.Folder -> stateHolder.state.isFolderOnHome(e.folderId)
            is DraggedEntity.App -> targetPage.items.any { it is HomeItem.AppShortcut && it.appKey == e.appKey }
            is DraggedEntity.Shortcut -> targetPage.items.any { it is HomeItem.PinnedShortcutRef && it.shortcutId == e.shortcutId }
            is DraggedEntity.Contact -> targetPage.items.any { it is HomeItem.ContactRef && it.lookupKey == e.lookupKey }
            is DraggedEntity.SearchContact -> {
                val canonicalKey = e.contact.toCachedContact().lookupKey
                targetPage.items.any { it is HomeItem.ContactRef && it.lookupKey == canonicalKey }
            }
            is DraggedEntity.SearchShortcut -> {
                val scInfo = e.shortcut.shortcutInfo
                val matchId = stateHolder.state.pinnedShortcuts.values.firstOrNull {
                    it.packageName == scInfo.`package` && it.shortcutId == scInfo.id
                }?.id
                matchId != null && targetPage.items.any {
                    it is HomeItem.PinnedShortcutRef && it.shortcutId == matchId
                }
            }
            else -> false
        }
    }

    private fun closeDrawerAfterDrop(clearAutoFocus: Boolean = true) {
        ui.isDrawerOpen = false
        if (clearAutoFocus) ui.drawerAutoFocusSearch = false
        ui.drawerSearchQuery = ""
    }

    private fun swapOrMoveHomeItem(home: DragOrigin.Home, targetItemId: String) {
        if (home.pageIndex == livePageIndex) {
            stateHolder.swapHomeItemsOnPage(livePageIndex, home.itemId, targetItemId)
        } else {
            stateHolder.moveHomeItemToPage(home.itemId, livePageIndex)
        }
    }

    private fun toast(msg: String) = callbacks.onShowToast(msg)

    fun execute() {
        if (origin is DragOrigin.Folder) {
            ui.openFolderTarget = null
        }

        // 2. Top Remove / Uninstall zones
        if (finalHover == HoverTarget.TopRemoveZone || finalHover == HoverTarget.TopUninstallZone) {
            dropOnTopActionZone(isUninstall = finalHover == HoverTarget.TopUninstallZone)
            return
        }

        // 3. Target Folder drops (HomeFolder or DrawerFolder)
        when (val h = finalHover) {
            is HoverTarget.HomeFolder -> {
                dropOnFolder(h.folderId, h)
                return
            }
            is HoverTarget.DrawerFolder -> {
                dropOnFolder(h.folderId, h)
                return
            }
            else -> Unit
        }

        // 4. Target App drops (merge into folder or swap Home tile)
        when (val h = finalHover) {
            is HoverTarget.HomeApp -> {
                dropOnHomeApp(h)
                return
            }
            is HoverTarget.DrawerApp -> {
                dropOnDrawerApp(h)
                return
            }
            else -> Unit
        }

        // 5. General canvas drop: Home Grid vs Drawer background
        if (onHomeCanvas) {
            dropOnHomeCanvas()
        } else {
            dropOnDrawerBackground()
        }
    }

    private fun dropOnTopActionZone(isUninstall: Boolean) {
        when (origin) {
            is DragOrigin.Home -> when (entity) {
                is DraggedEntity.App -> {
                    if (isUninstall) {
                        appsByKey[entity.appKey]?.let { callbacks.onUninstallApp(it) }
                    } else {
                        stateHolder.removeHomeItem(origin.itemId)
                        toast("Removed from Home")
                    }
                }
                is DraggedEntity.Folder -> {
                    val isSmart = SmartFolders.isSmartFolder(entity.folderId)
                    val keptElsewhere = liveState.isFolderLinked(entity.folderId) ||
                        liveState.isFolderNestedInAnyParent(entity.folderId)
                    if (!isSmart && !keptElsewhere && entity.folderId in liveState.folders) {
                        ui.openDialog(LauncherDialog.DeleteFolderConfirm(entity.folderId))
                    } else {
                        stateHolder.removeHomeItem(origin.itemId)
                        toast("Removed from Home")
                    }
                }
                is DraggedEntity.Widget,
                is DraggedEntity.BuiltinWidget -> {
                    if (ui.resizingWidgetId == origin.itemId) ui.resizingWidgetId = null
                    stateHolder.removeHomeItem(origin.itemId)
                    toast("Widget removed")
                }
                is DraggedEntity.Shortcut -> {
                    val pkg = liveState.pinnedShortcuts[entity.shortcutId]?.packageName.orEmpty()
                    stateHolder.removeHomeItem(origin.itemId)
                    syncPinnedShortcutsForPkg(context, stateHolder, pkg)
                    toast("Shortcut removed")
                }
                is DraggedEntity.Contact -> {
                    stateHolder.removeHomeItem(origin.itemId)
                    toast("Contact removed from Home")
                }
                else -> Unit
            }

            is DragOrigin.Folder -> {
                if (onHomeCanvas) closeDrawerAfterDrop(clearAutoFocus = false)
                val removeFromSrc = !origin.isSmartFolder
                when (entity) {
                    is DraggedEntity.App -> {
                        val app = appsByKey[entity.appKey]
                        when {
                            removeFromSrc -> {
                                stateHolder.removeAppFromFolder(origin.folderId, entity.appKey)
                                toast("Removed from folder")
                            }
                            SmartFolders.isNotificationsFolder(origin.folderId) -> {
                                val pkg = entity.appKey.substringBefore('/')
                                val toDismiss = NotificationHub.notifications.value.filter {
                                    it.packageName == pkg && it.isClearable && !it.isMedia && !it.isOngoing
                                }
                                toDismiss.forEach { NotificationHub.dismiss(it.key) }
                                toast(
                                    if (toDismiss.isNotEmpty()) "Cleared notifications for ${app?.label ?: "app"}"
                                    else "No clearable notifications for ${app?.label ?: "app"}"
                                )
                            }
                            SmartFolders.isOtherAppsFolder(origin.folderId) -> {
                                toast("Drag into a folder or hide from App Drawer to remove from Other")
                            }
                            else -> {
                                stateHolder.removeFromFrequent(entity.appKey)
                                toast("Removed from Frequent")
                            }
                        }
                    }
                    is DraggedEntity.Shortcut -> {
                        val pkg = liveState.pinnedShortcuts[entity.shortcutId]?.packageName.orEmpty()
                        if (removeFromSrc) {
                            stateHolder.removeShortcutFromFolder(origin.folderId, entity.shortcutId)
                            toast("Removed shortcut from folder")
                        } else {
                            stateHolder.removeFromFrequent(UsageKeys.forShortcut(entity.shortcutId))
                            toast("Removed shortcut from Frequent")
                        }
                        syncPinnedShortcutsForPkg(context, stateHolder, pkg)
                    }
                    is DraggedEntity.Contact -> {
                        if (removeFromSrc) {
                            stateHolder.removeContactFromFolder(origin.folderId, entity.lookupKey)
                            toast("Removed contact from folder")
                        } else {
                            stateHolder.removeFromFrequent(UsageKeys.forContact(entity.lookupKey))
                            toast("Removed contact from Frequent")
                        }
                    }
                    is DraggedEntity.Folder -> {
                        val child = liveState.folders[entity.folderId]
                        if (removeFromSrc) {
                            stateHolder.removeChildFolderFromParent(origin.folderId, entity.folderId)
                            toast("Removed '${child?.name ?: "subfolder"}' from parent folder")
                        } else {
                            stateHolder.removeFromFrequent(UsageKeys.forFolder(entity.folderId))
                            toast("Removed '${child?.name ?: "folder"}' from Frequent")
                        }
                    }
                    else -> Unit
                }
            }

            else -> Unit
        }
    }

    private fun dropOnFolder(targetFolderId: String, hover: HoverTarget) {
        // HomeFolder dropped on HomeFolder swaps their grid slots rather than nesting
        if (origin is DragOrigin.Home && entity is DraggedEntity.Folder && hover is HoverTarget.HomeFolder) {
            swapOrMoveHomeItem(origin, hover.itemId)
            return
        }

        if (onHomeCanvas && origin !is DragOrigin.Home) {
            closeDrawerAfterDrop(clearAutoFocus = origin !is DragOrigin.Folder)
        }

        val homeItemId = (origin as? DragOrigin.Home)?.itemId
        val srcFolder = origin as? DragOrigin.Folder
        val removeFromSrcFolder = srcFolder != null && !srcFolder.isSmartFolder
        val isDrawerFolderHover = hover is HoverTarget.DrawerFolder

        when (entity) {
            is DraggedEntity.App -> {
                if (srcFolder != null) {
                    if (stateHolder.moveFolderAppToFolder(
                            sourceFolderId = srcFolder.folderId,
                            targetFolderId = targetFolderId,
                            appKey = entity.appKey,
                            removeFromSourceFolder = removeFromSrcFolder
                        )
                    ) {
                        toast("Moved to ${folderName(targetFolderId)}")
                    }
                } else {
                    stateHolder.dropAppIntoFolder(
                        folderId = targetFolderId,
                        appKey = entity.appKey,
                        draggedHomeItemId = homeItemId
                    )
                    toast("Added to ${folderName(targetFolderId)}")
                }
            }

            is DraggedEntity.Shortcut -> {
                if (srcFolder != null) {
                    if (stateHolder.moveFolderShortcutToFolder(
                            sourceFolderId = srcFolder.folderId,
                            targetFolderId = targetFolderId,
                            shortcutId = entity.shortcutId,
                            removeFromSourceFolder = removeFromSrcFolder
                        )
                    ) {
                        toast("Moved shortcut into ${folderName(targetFolderId)}")
                    }
                } else {
                    val removeFromDrawer = origin is DragOrigin.Drawer && isDrawerFolderHover
                    if (stateHolder.dropPinnedShortcutIntoFolder(
                            folderId = targetFolderId,
                            shortcutId = entity.shortcutId,
                            draggedHomeItemId = homeItemId,
                            removeFromDrawer = removeFromDrawer
                        )
                    ) {
                        toast(
                            if (origin is DragOrigin.Home || !onHomeCanvas) "Moved shortcut into ${folderName(targetFolderId)}"
                            else "Added to ${folderName(targetFolderId)}"
                        )
                    }
                }
            }

            is DraggedEntity.Contact -> {
                val removeFromDrawer = origin is DragOrigin.Drawer &&
                    isDrawerFolderHover &&
                    liveState.isContactInDrawer(entity.lookupKey)
                if (stateHolder.dropContactIntoFolder(
                        folderId = targetFolderId,
                        lookupKey = entity.lookupKey,
                        draggedHomeItemId = homeItemId,
                        sourceFolderId = if (removeFromSrcFolder) srcFolder.folderId else null,
                        removeFromDrawer = removeFromDrawer
                    )
                ) {
                    toast(
                        if (origin is DragOrigin.Home || srcFolder != null || !onHomeCanvas) "Moved contact into ${folderName(targetFolderId)}"
                        else "Added to ${folderName(targetFolderId)}"
                    )
                }
            }

            is DraggedEntity.Folder -> {
                if (SmartFolders.isSmartFolder(entity.folderId)) return
                val folder = liveState.resolveFolder(entity.folderId, appsByKey.keys)
                val moved = stateHolder.addExistingFolderToFolder(
                    parentFolderId = targetFolderId,
                    childFolderId = entity.folderId,
                    sourceParentFolderId = srcFolder?.folderId,
                    removeFromDrawer = origin is DragOrigin.Drawer,
                    draggedHomeItemId = homeItemId
                )
                toast(
                    if (moved) "Moved '${folder?.name ?: "folder"}' into ${folderName(targetFolderId)}"
                    else "Cannot nest a folder inside itself"
                )
            }

            is DraggedEntity.SearchShortcut -> {
                val scItem = entity.shortcut
                val built = AppRepository.buildPinnedShortcutFromShortcutInfo(context, scItem.shortcutInfo)
                if (stateHolder.addPinnedShortcutToFolder(built, targetFolderId)) {
                    stateHolder.hydrateShortcutIconAsync(context, scItem.shortcutInfo)
                    syncPinnedShortcutsForPkg(context, stateHolder, built.packageName)
                    toast("Added '${built.label}' to ${folderName(targetFolderId)}")
                }
            }

            is DraggedEntity.SearchContact -> {
                val cached = entity.contact.toCachedContact()
                if (stateHolder.addContactToFolder(cached, targetFolderId)) {
                    toast("Added '${cached.displayName}' to ${folderName(targetFolderId)}")
                }
            }

            is DraggedEntity.Widget -> {
                if (homeItemId != null) {
                    if (ui.resizingWidgetId == homeItemId) ui.resizingWidgetId = null
                    if (stateHolder.moveHomeWidgetToFolder(homeItemId, targetFolderId)) {
                        toast("Placed widget inside ${folderName(targetFolderId)}")
                    }
                }
            }

            is DraggedEntity.BuiltinWidget -> Unit
        }
    }

    private fun dropOnHomeApp(target: HoverTarget.HomeApp) {
        if (origin !is DragOrigin.Home) {
            closeDrawerAfterDrop(clearAutoFocus = origin !is DragOrigin.Folder)
        }
        when (entity) {
            is DraggedEntity.App -> {
                if (entity.appKey != target.appKey) {
                    val created = stateHolder.mergeAppsIntoHomeFolder(
                        draggedAppKey = entity.appKey,
                        draggedHomeItemId = (origin as? DragOrigin.Home)?.itemId,
                        targetHomeItemId = target.itemId,
                        targetAppKey = target.appKey,
                        targetPageIndex = livePageIndex
                    )
                    if (created != null) {
                        toast(if (origin is DragOrigin.Home) "Created folder" else "Created Home folder")
                    }
                }
            }
            is DraggedEntity.Folder,
            is DraggedEntity.Shortcut,
            is DraggedEntity.Contact -> {
                if (origin is DragOrigin.Home) {
                    swapOrMoveHomeItem(origin, target.itemId)
                }
            }
            else -> Unit
        }
    }

    private fun dropOnDrawerApp(target: HoverTarget.DrawerApp) {
        if (entity !is DraggedEntity.App || entity.appKey == target.appKey) return
        val created = stateHolder.mergeAppsIntoDrawerFolder(target.appKey, entity.appKey)
        if (created != null) {
            val srcFolder = origin as? DragOrigin.Folder
            if (srcFolder != null && !srcFolder.isSmartFolder) {
                stateHolder.removeAppFromFolder(srcFolder.folderId, entity.appKey)
            }
            toast("Created Drawer folder")
        }
    }

    private fun dropOnHomeCanvas() {
        when (origin) {
            is DragOrigin.Home -> {
                val isWidget = payload is DragPayload.HomeResizable
                when (val h = finalHover) {
                    is HoverTarget.HomeGridSlot -> {
                        val moved = stateHolder.moveHomeItemToCell(
                            itemId = origin.itemId,
                            targetPageIndex = livePageIndex,
                            targetCell = GridCell(h.rect.col, h.rect.row),
                            reflowPositions = h.reflowPositions
                        )
                        if (!moved && isWidget) toast("Not enough space there")
                    }
                    else -> if (origin.pageIndex != livePageIndex) {
                        val moved = stateHolder.moveHomeItemToPage(origin.itemId, livePageIndex)
                        if (moved && droppedOnPageBar && (entity is DraggedEntity.App || entity is DraggedEntity.Folder)) {
                            toast(
                                if (entity is DraggedEntity.Folder) "Moved folder to Page ${livePageIndex + 1}"
                                else "Moved to Page ${livePageIndex + 1}"
                            )
                        } else if (!moved && isWidget) {
                            toast("Not enough space on Page ${livePageIndex + 1}")
                        }
                    }
                }
            }

            is DragOrigin.Drawer,
            is DragOrigin.Search -> {
                closeDrawerAfterDrop()
                if (finalHover is HoverTarget.HomeGridSlot && !finalHover.canPlace && !droppedOnPageBar && !isAlreadyPlacedOnTarget()) {
                    toast("No free space here — drop on a folder or another page")
                    return
                }
                if (!isAlreadyPlacedOnTarget()) {
                    (finalHover as? HoverTarget.HomeGridSlot)
                        ?.takeIf { it.canPlace && it.reflowPositions.isNotEmpty() }
                        ?.let { stateHolder.applyHomeGridReflow(livePageIndex, it.reflowPositions) }
                }
                val cell = preferredGridCell()
                when (entity) {
                    is DraggedEntity.Folder -> {
                        val folder = liveState.resolveFolder(entity.folderId, appsByKey.keys)
                        val linked = stateHolder.linkFolderToHome(entity.folderId, livePageIndex, cell)
                        if (folder != null) {
                            toast(
                                if (linked) "Linked '${folder.name}' to Home Screen"
                                else "'${folder.name}' is already linked on Home"
                            )
                        }
                    }
                    is DraggedEntity.App -> {
                        val app = appsByKey[entity.appKey]
                        val added = stateHolder.addAppToHome(entity.appKey, livePageIndex, cell)
                        if (app != null) {
                            toast(
                                if (added) "Pinned '${app.label}' to Page ${livePageIndex + 1}"
                                else "'${app.label}' is already on this page"
                            )
                        }
                    }
                    is DraggedEntity.Shortcut -> {
                        val sc = liveState.pinnedShortcuts[entity.shortcutId]
                        val pinned = stateHolder.pinDrawerShortcutToHome(entity.shortcutId, livePageIndex, cell)
                        if (sc != null) {
                            toast(
                                if (pinned) "Pinned '${sc.label}' to Page ${livePageIndex + 1}"
                                else "'${sc.label}' is already on this page"
                            )
                        }
                    }
                    is DraggedEntity.Contact -> {
                        val contact = liveState.cachedContacts[entity.lookupKey]
                        val pinned = stateHolder.pinCachedContactToHome(entity.lookupKey, livePageIndex, cell)
                        if (contact != null) {
                            toast(
                                if (pinned) "Pinned '${contact.displayName}' to Page ${livePageIndex + 1}"
                                else "'${contact.displayName}' is already on this page"
                            )
                        }
                    }
                    is DraggedEntity.SearchShortcut -> {
                        val scItem = entity.shortcut
                        val built = AppRepository.buildPinnedShortcutFromShortcutInfo(context, scItem.shortcutInfo)
                        val pinned = stateHolder.addPinnedShortcutToHome(built, livePageIndex, cell)
                        stateHolder.hydrateShortcutIconAsync(context, scItem.shortcutInfo)
                        syncPinnedShortcutsForPkg(context, stateHolder, built.packageName)
                        toast(
                            if (pinned) "Pinned '${built.label}' to Page ${livePageIndex + 1}"
                            else "'${built.label}' is already on this page"
                        )
                    }
                    is DraggedEntity.SearchContact -> {
                        val cached = entity.contact.toCachedContact()
                        val pinned = stateHolder.addContactToHome(cached, livePageIndex, cell)
                        toast(
                            if (pinned) "Pinned '${cached.displayName}' to Page ${livePageIndex + 1}"
                            else "'${cached.displayName}' is already on this page"
                        )
                    }
                    else -> Unit
                }
            }

            is DragOrigin.Folder -> {
                closeDrawerAfterDrop(clearAutoFocus = false)
                if (finalHover is HoverTarget.HomeGridSlot && !finalHover.canPlace && !droppedOnPageBar) {
                    toast("No free space here — drop on a folder or another page")
                    return
                }
                if (!isAlreadyPlacedOnTarget()) {
                    (finalHover as? HoverTarget.HomeGridSlot)
                        ?.takeIf { it.canPlace && it.reflowPositions.isNotEmpty() }
                        ?.let { stateHolder.applyHomeGridReflow(livePageIndex, it.reflowPositions) }
                }
                val cell = preferredGridCell()
                when (entity) {
                    is DraggedEntity.App -> {
                        val app = appsByKey[entity.appKey]
                        val placed = stateHolder.moveFolderAppToHome(
                            sourceFolderId = origin.folderId,
                            appKey = entity.appKey,
                            targetPageIndex = livePageIndex,
                            preferredCell = cell,
                            removeFromSourceFolder = false
                        )
                        if (app != null) {
                            toast(
                                if (placed) "Pinned '${app.label}' to Page ${livePageIndex + 1}"
                                else "'${app.label}' is already on this page"
                            )
                        }
                    }
                    is DraggedEntity.Shortcut -> {
                        val sc = liveState.pinnedShortcuts[entity.shortcutId]
                        val placed = stateHolder.moveFolderShortcutToHome(
                            folderId = origin.folderId,
                            shortcutId = entity.shortcutId,
                            targetPageIndex = livePageIndex,
                            preferredCell = cell,
                            removeFromSourceFolder = false
                        )
                        if (sc != null) {
                            syncPinnedShortcutsForPkg(context, stateHolder, sc.packageName)
                            toast(
                                if (placed) "Pinned '${sc.label}' to Page ${livePageIndex + 1}"
                                else "'${sc.label}' is already on this page"
                            )
                        }
                    }
                    is DraggedEntity.Contact -> {
                        val contact = liveState.cachedContacts[entity.lookupKey]
                        val placed = stateHolder.moveFolderContactToHome(
                            folderId = origin.folderId,
                            lookupKey = entity.lookupKey,
                            targetPageIndex = livePageIndex,
                            preferredCell = cell,
                            removeFromSourceFolder = false
                        )
                        if (contact != null) {
                            toast(
                                if (placed) "Pinned '${contact.displayName}' to Page ${livePageIndex + 1}"
                                else "'${contact.displayName}' is already on this page"
                            )
                        }
                    }
                    is DraggedEntity.Folder -> {
                        val child = liveState.folders[entity.folderId]
                        val placed = stateHolder.moveChildFolderToHome(
                            parentFolderId = origin.folderId,
                            childFolderId = entity.folderId,
                            targetPageIndex = livePageIndex,
                            preferredCell = cell,
                            removeFromParent = false
                        )
                        if (child != null) {
                            toast(
                                if (placed) "Pinned '${child.name}' to Page ${livePageIndex + 1}"
                                else "'${child.name}' is already on Home"
                            )
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    private fun dropOnDrawerBackground() {
        val srcFolder = origin as? DragOrigin.Folder ?: return
        val removeFromSrc = !srcFolder.isSmartFolder
        when (entity) {
            is DraggedEntity.App -> if (removeFromSrc) {
                val app = appsByKey[entity.appKey]
                stateHolder.removeAppFromFolder(srcFolder.folderId, entity.appKey)
                toast("Moved '${app?.label ?: "app"}' out of folder")
            }
            is DraggedEntity.Shortcut -> {
                val sc = liveState.pinnedShortcuts[entity.shortcutId]
                stateHolder.linkPinnedShortcutToDrawer(entity.shortcutId)
                if (removeFromSrc) stateHolder.removeShortcutFromFolder(srcFolder.folderId, entity.shortcutId)
                if (sc != null) {
                    syncPinnedShortcutsForPkg(context, stateHolder, sc.packageName)
                    toast("Moved '${sc.label}' to App Drawer")
                }
            }
            is DraggedEntity.Contact -> {
                val contact = liveState.cachedContacts[entity.lookupKey]
                stateHolder.linkContactToDrawer(entity.lookupKey)
                if (removeFromSrc) stateHolder.removeContactFromFolder(srcFolder.folderId, entity.lookupKey)
                if (contact != null) toast("Moved '${contact.displayName}' to App Drawer")
            }
            is DraggedEntity.Folder -> {
                val child = liveState.folders[entity.folderId]
                stateHolder.moveChildFolderToDrawer(srcFolder.folderId, entity.folderId)
                if (child != null) toast("Moved '${child.name}' to App Drawer")
            }
            else -> Unit
        }
    }
}

// ---------------------------------------------------------------------------
// Staged Hit-Testing Pipeline
// ---------------------------------------------------------------------------

internal fun computeHoverTarget(
    drag: ActiveDrag?,
    state: LauncherState,
    currentPageIndex: Int,
    rootSize: IntSize,
    topZoneHeightPx: Float,
    drawerHomeDropY: Float,
    gridBounds: Rect?,
    pageScrollY: Float = 0f,
    drawerTileBounds: Map<String, Rect>,
    widgetFolderBounds: Map<String, Pair<String, Rect>> = emptyMap(),
    isFullDrawerOpen: Boolean = false,
    topPagePillBounds: Map<String, Rect> = emptyMap()
): HoverTarget? {
    if (drag == null || !drag.hasEnteredDragMode) return null
    val pos = drag.currentPosition
    val payload = drag.payload

    // 1. Drag staying inside App Drawer / Drawer folder
    if (drag.isDrawerSide) {
        return hitTestDrawerSide(
            pos = pos,
            payload = payload,
            state = state,
            topZoneHeightPx = topZoneHeightPx,
            drawerHomeDropY = drawerHomeDropY,
            drawerTileBounds = drawerTileBounds,
            widgetFolderBounds = widgetFolderBounds,
            isFullDrawerOpen = isFullDrawerOpen
        )
    }

    // 2. Top Page Drop Bar & Top Remove/Uninstall/Cancel Bar
    hitTestTopBar(pos, payload, state, rootSize, topZoneHeightPx, topPagePillBounds)?.let { return it }

    val page = state.pages.getOrNull(currentPageIndex) ?: return null

    // 3. Existing Home grid items (merge apps, drop into folder, swap)
    if (gridBounds != null && gridBounds.width >= 1f && gridBounds.height >= 1f) {
        hitTestHomePageItems(pos, payload, state, page, gridBounds, pageScrollY)?.let { return it }
    }

    // 4. Visible folders inside Items / App Drawer widgets on Home
    if (!isFullDrawerOpen && payload !is DragPayload.HomeFolder && (payload !is DragPayload.HomeResizable || payload is DragPayload.HomeWidget)) {
        hitTestVisibleFolderBounds(pos, payload, state, drawerTileBounds, widgetFolderBounds, false)?.let { return it }
    }

    // 5. Snap to Home Grid slot for ghost placement preview
    if (gridBounds != null) {
        return hitTestHomeGridSlot(pos, payload, state, page, gridBounds, pageScrollY)
    }

    return null
}

private fun hitTestVisibleFolderBounds(
    pos: Offset,
    payload: DragPayload,
    state: LauncherState,
    drawerTileBounds: Map<String, Rect>,
    widgetFolderBounds: Map<String, Pair<String, Rect>>,
    isFullDrawerOpen: Boolean
): HoverTarget.DrawerFolder? {
    if (payload is DragPayload.DrawerFolder && SmartFolders.isSmartFolder(payload.folderId)) return null
    val srcFolderId = payload.sourceFolderIdOrNull
    val draggedFolderId = payload.draggedFolderIdOrNull

    fun isEligible(folderId: String, rect: Rect): Boolean =
        !SmartFolders.isSmartFolder(folderId) &&
            folderId in state.folders &&
            folderId != srcFolderId &&
            folderId != draggedFolderId &&
            rect.width > 1f &&
            rect.height > 1f &&
            rect.contains(pos)

    for ((key, rect) in drawerTileBounds) {
        if (rect.width <= 1f || rect.height <= 1f || !rect.contains(pos)) continue
        val folderId = when {
            key.startsWith("folder:") -> key.removePrefix("folder:")
            key.startsWith("frequent_folder:") -> key.removePrefix("frequent_folder:")
            else -> continue
        }
        if (isEligible(folderId, rect)) return HoverTarget.DrawerFolder(folderId)
    }
    if (!isFullDrawerOpen && widgetFolderBounds.isNotEmpty()) {
        for ((folderId, rect) in widgetFolderBounds.values) {
            if (isEligible(folderId, rect)) return HoverTarget.DrawerFolder(folderId)
        }
    }
    return null
}

private fun hitTestDrawerSide(
    pos: Offset,
    payload: DragPayload,
    state: LauncherState,
    topZoneHeightPx: Float,
    drawerHomeDropY: Float,
    drawerTileBounds: Map<String, Rect>,
    widgetFolderBounds: Map<String, Pair<String, Rect>>,
    isFullDrawerOpen: Boolean
): HoverTarget? {
    if (pos.y < topZoneHeightPx) return HoverTarget.TopHomeDropZone
    hitTestVisibleFolderBounds(pos, payload, state, drawerTileBounds, widgetFolderBounds, isFullDrawerOpen)?.let { return it }
    if (pos.y < drawerHomeDropY) return HoverTarget.TopHomeDropZone

    val draggedAppKey = (payload.entity as? DraggedEntity.App)?.appKey ?: return null
    for ((key, rect) in drawerTileBounds) {
        if (!rect.contains(pos)) continue
        val appKey = DRAWER_APP_BOUNDS_PREFIXES.firstNotNullOfOrNull { prefix ->
            if (key.startsWith(prefix)) key.removePrefix(prefix) else null
        } ?: continue
        if (appKey != draggedAppKey) {
            return HoverTarget.DrawerApp(appKey)
        }
    }
    return null
}

private val DRAWER_APP_BOUNDS_PREFIXES = arrayOf(
    "app:",
    "pinned_app:",
    "new_app:",
    "notified_app:",
    "frequent_app:"
)

private fun hitTestTopBar(
    pos: Offset,
    payload: DragPayload,
    state: LauncherState,
    rootSize: IntSize,
    topZoneHeightPx: Float,
    topPagePillBounds: Map<String, Rect>
): HoverTarget? {
    if (topPagePillBounds.isNotEmpty()) {
        topPagePillBounds["new_left"]?.takeIf { it.inflate(6f).contains(pos) }?.let {
            return HoverTarget.TopNewPageDropZone(atLeft = true)
        }
        topPagePillBounds["new_right"]?.takeIf { it.inflate(6f).contains(pos) }?.let {
            return HoverTarget.TopNewPageDropZone(atLeft = false)
        }
        for (idx in state.pages.indices) {
            if (topPagePillBounds["page:$idx"]?.inflate(6f)?.contains(pos) == true) {
                return HoverTarget.TopPageDropZone(idx)
            }
        }
    }
    if (pos.y >= topZoneHeightPx) return null

    val isRightHalf = rootSize.width > 0 && pos.x > rootSize.width * 0.5f
    return when (payload.origin) {
        is DragOrigin.Drawer,
        is DragOrigin.Search -> HoverTarget.BottomCancelZone
        is DragOrigin.Folder -> if (isRightHalf) HoverTarget.BottomCancelZone else HoverTarget.TopRemoveZone
        is DragOrigin.Home -> if (payload.entity is DraggedEntity.App && isRightHalf) {
            HoverTarget.TopUninstallZone
        } else {
            HoverTarget.TopRemoveZone
        }
    }
}

private fun hitTestHomePageItems(
    pos: Offset,
    payload: DragPayload,
    state: LauncherState,
    page: HomePage,
    gridBounds: Rect,
    pageScrollY: Float
): HoverTarget? {
    val homeOrigin = payload.origin as? DragOrigin.Home
    val isEnlargedHomeFolder = homeOrigin != null && payload.entity is DraggedEntity.Folder && homeOrigin.isEnlarged
    if (payload is DragPayload.DrawerFolder || isEnlargedHomeFolder) return null
    if (payload is DragPayload.HomeResizable && payload !is DragPayload.HomeWidget) return null

    val excludedItemId = payload.homeItemIdOrNull
    val srcFolderId = payload.sourceFolderIdOrNull
    val draggedFolderId = payload.draggedFolderIdOrNull
    val subCellW = gridBounds.width / state.subColumns.coerceAtLeast(1)
    val subCellH = gridBounds.height / state.subRows.coerceAtLeast(1)

    val effectivePageScroll = if (page.verticalScrollEnabled) pageScrollY else 0f
    for (idx in page.items.lastIndex downTo 0) {
        val item = page.items[idx]
        if (item.id == excludedItemId) continue
        if (item !is HomeItem.AppShortcut && item !is HomeItem.FolderRef) continue
        val left = gridBounds.left + item.col * subCellW
        val top = gridBounds.top + item.row * subCellH - effectivePageScroll
        val rect = Rect(left, top, left + item.colSpan * subCellW, top + item.rowSpan * subCellH)
        if (!rect.contains(pos)) continue

        when (item) {
            is HomeItem.AppShortcut -> {
                // AOSP inner-core vs outer-edge: dropping on the center 62% of another app
                // creates a folder; dragging past its outer edge triggers smooth push-aside reflow!
                val draggedAppKey = (payload.entity as? DraggedEntity.App)?.appKey
                if (payload.entity is DraggedEntity.App && draggedAppKey != item.appKey) {
                    val insetX = rect.width * 0.19f
                    val insetY = rect.height * 0.19f
                    val coreRect = Rect(
                        rect.left + insetX,
                        rect.top + insetY,
                        rect.right - insetX,
                        rect.bottom - insetY
                    )
                    if (coreRect.contains(pos)) {
                        return HoverTarget.HomeApp(item.id, item.appKey)
                    }
                }
            }
            is HomeItem.FolderRef -> {
                if (
                    !SmartFolders.isSmartFolder(item.folderId) &&
                    item.folderId != srcFolderId &&
                    item.folderId != draggedFolderId &&
                    !(payload is DragPayload.HomeFolder && item.isEnlargedCard)
                ) {
                    val insetX = rect.width * 0.12f
                    val insetY = rect.height * 0.12f
                    val coreRect = Rect(
                        rect.left + insetX,
                        rect.top + insetY,
                        rect.right - insetX,
                        rect.bottom - insetY
                    )
                    if (coreRect.contains(pos)) {
                        return HoverTarget.HomeFolder(item.id, item.folderId)
                    }
                }
            }
            is HomeItem.Resizable,
            is HomeItem.PinnedShortcutRef,
            is HomeItem.ContactRef -> Unit
        }
    }
    return null
}

private fun hitTestHomeGridSlot(
    pos: Offset,
    payload: DragPayload,
    state: LauncherState,
    page: HomePage,
    gridBounds: Rect,
    pageScrollY: Float
): HoverTarget.HomeGridSlot? {
    if (gridBounds.width < 1f || gridBounds.height < 1f) return null
    if (pos.y < gridBounds.top - 16f || pos.y > gridBounds.bottom + 36f) return null

    val subCols = state.subColumns
    val viewportSubRows = state.subRows
    val maxPageSubRows = state.pageCanvasSubRows(page, includeEditBuffer = true)
    val iconSpan = HomeGridConfig.SUBGRID_SCALE
    val homeOrigin = payload.origin as? DragOrigin.Home
    val colSpan = homeOrigin?.colSpan ?: iconSpan
    val rowSpan = homeOrigin?.rowSpan ?: iconSpan

    val subCellW = gridBounds.width / subCols
    val subCellH = gridBounds.height / viewportSubRows
    val effectiveScrollY = if (page.verticalScrollEnabled) pageScrollY else 0f
    val clampedX = pos.x.coerceIn(gridBounds.left, (gridBounds.right - 1f).coerceAtLeast(gridBounds.left))
    val clampedY = pos.y.coerceIn(gridBounds.top, (gridBounds.bottom - 1f).coerceAtLeast(gridBounds.top))
    val rawSubCol = floor((clampedX - gridBounds.left) / subCellW).toInt()
    val rawSubRow = floor((clampedY - gridBounds.top + effectiveScrollY) / subCellH).toInt()

    val useSubSnap = state.settings.subGridPositioning ||
        payload is DragPayload.HomeResizable ||
        (homeOrigin != null && homeOrigin.isEnlarged)

    val snappedCol = if (useSubSnap) rawSubCol - (colSpan / 2) else (rawSubCol / iconSpan) * iconSpan
    val snappedRow = if (useSubSnap) rawSubRow - (rowSpan / 2) else (rawSubRow / iconSpan) * iconSpan
    val targetCol = snappedCol.coerceIn(0, (subCols - colSpan).coerceAtLeast(0))
    val targetRow = snappedRow.coerceIn(0, (maxPageSubRows - rowSpan).coerceAtLeast(0))
    val slotRect = GridRect(targetCol, targetRow, colSpan, rowSpan)
    if (state.settings.allowOverlappingWidgets) {
        val ignoredId = payload.homeItemIdOrNull
        val overlapsOnlyWidgets = page.items.none {
            it.id != ignoredId && it !is HomeItem.Resizable && it.gridRect().overlaps(slotRect)
        }
        if (payload is DragPayload.HomeResizable || overlapsOnlyWidgets) {
            return HoverTarget.HomeGridSlot(
                rect = slotRect,
                canPlace = slotRect.isWithinGrid(subCols, maxPageSubRows),
                reflowPositions = emptyMap()
            )
        }
    }
    val reflow = computeHomeGridReflow(
        items = page.items,
        desiredRect = slotRect,
        subColumns = subCols,
        subRows = maxPageSubRows,
        ignoreItemId = payload.homeItemIdOrNull
    )
    return HoverTarget.HomeGridSlot(
        rect = slotRect,
        canPlace = reflow != null,
        reflowPositions = reflow.orEmpty()
    )
}
