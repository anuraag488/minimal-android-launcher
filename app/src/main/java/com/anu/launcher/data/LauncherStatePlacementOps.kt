package com.anu.launcher.data

import com.anu.launcher.model.BuiltinWidgetType
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.DrawerPinnedItemKeys
import com.anu.launcher.model.DrawerHiddenItemKeys
import com.anu.launcher.model.FolderItemOrderKeys
import com.anu.launcher.model.FreeformRect
import com.anu.launcher.model.GridCell
import kotlin.math.roundToInt
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HomeGestureAction
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HomeItemPinMode
import com.anu.launcher.model.HomePage
import com.anu.launcher.model.ItemsWidgetConfig
import com.anu.launcher.model.UsageKeys
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.SmartFolders
import java.util.UUID

fun LauncherStateHolder.addAppToHome(
    appKey: String,
    pageIndex: Int,
    preferredCell: GridCell? = null
): Boolean {
    val targetIdx = safePageIndex(state, pageIndex)
    val alreadyOnPage = state.pages[targetIdx].items.any {
        it is HomeItem.AppShortcut && it.appKey == appKey
    }
    if (alreadyOnPage) return false
    val iconSpan = HomeGridConfig.SUBGRID_SCALE
    update { current ->
        placeItemWithOverflowPage(
            current = current,
            targetPageIndex = pageIndex,
            colSpan = iconSpan,
            rowSpan = iconSpan,
            preferred = preferredCell
        ) { rect ->
            HomeItem.AppShortcut(
                id = UUID.randomUUID().toString(),
                appKey = appKey,
                col = rect.col,
                row = rect.row
            )
        }
    }
    return true
}

fun LauncherStateHolder.applyHomeGridReflow(
    pageIndex: Int,
    reflowPositions: Map<String, GridRect>
) {
    if (reflowPositions.isEmpty()) return
    update { current ->
        val safeIdx = safePageIndex(current, pageIndex)
        current.copy(
            pages = current.pages.mapIndexed { idx, page ->
                if (idx != safeIdx) {
                    page
                } else {
                    page.copy(
                        items = page.items.map { item ->
                            val nextRect = reflowPositions[item.id]
                            if (nextRect != null) withPosition(item, nextRect) else item
                        }
                    )
                }
            }
        )
    }
}

fun LauncherStateHolder.moveHomeItemToCell(
    itemId: String,
    targetPageIndex: Int,
    targetCell: GridCell,
    reflowPositions: Map<String, GridRect> = emptyMap()
): Boolean {
    val sourcePageIndex = state.pages.indexOfFirst { page -> page.items.any { it.id == itemId } }
    if (sourcePageIndex == -1) return false
    val item = state.pages[sourcePageIndex].items.firstOrNull { it.id == itemId } ?: return false
    val targetIdx = safePageIndex(state, targetPageIndex)
    if (sourcePageIndex != targetIdx && pageContainsDuplicateOf(state.pages[targetIdx], item)) {
        return false
    }
    val subCols = state.subColumns
    val subRows = if (item.pinMode.isPinned) state.subRows else state.pageMaxSubRows(state.pages[targetIdx])
    if (item.colSpan > subCols || item.rowSpan > subRows) return false

    val clampedCol = targetCell.col.coerceIn(0, subCols - item.colSpan)
    val clampedRow = targetCell.row.coerceIn(0, subRows - item.rowSpan)
    val desiredRect = GridRect(clampedCol, clampedRow, item.colSpan, item.rowSpan)

    val rawTargetItems = state.pages[targetIdx].items
    val overlappingNonWidgets = rawTargetItems.any {
        it.id != itemId && it !is HomeItem.Resizable && it.gridRect().overlaps(desiredRect)
    }
    val allowWidgetOverlap = state.settings.allowOverlappingWidgets &&
        (item is HomeItem.Resizable || !overlappingNonWidgets)
    val validatedCallerReflow = if (reflowPositions.isEmpty()) {
        emptyMap()
    } else {
        val byId = rawTargetItems.associateBy { it.id }
        val allValid = reflowPositions.all { (id, rect) ->
            val existing = byId[id]
            existing != null &&
                id != itemId &&
                !existing.pinMode.isPinned &&
                rect.colSpan == existing.colSpan &&
                rect.rowSpan == existing.rowSpan &&
                rect.isWithinGrid(subCols, state.pageMaxSubRows(state.pages[targetIdx])) &&
                !rect.overlaps(desiredRect)
        }
        if (!allValid) {
            emptyMap()
        } else {
            val proposedItems = rawTargetItems.map { existing ->
                val r = reflowPositions[existing.id]
                if (r != null) withPosition(existing, r) else existing
            }
            val noPairwiseOverlap = reflowPositions.keys.all { movedId ->
                val movedRect = reflowPositions.getValue(movedId)
                proposedItems.none { other ->
                    other.id != itemId && other.id != movedId && other.gridRect().overlaps(movedRect)
                }
            }
            if (noPairwiseOverlap) reflowPositions else emptyMap()
        }
    }
    val effectiveReflow = if (allowWidgetOverlap) {
        emptyMap()
    } else if (validatedCallerReflow.isNotEmpty()) {
        validatedCallerReflow
    } else if (!canPlaceInList(rawTargetItems, desiredRect, subCols, subRows, ignoreItemId = itemId)) {
        computeHomeGridReflow(rawTargetItems, desiredRect, subCols, subRows, ignoreItemId = itemId).orEmpty()
    } else {
        emptyMap()
    }
    val reflowedTargetItems = if (effectiveReflow.isEmpty()) {
        rawTargetItems
    } else {
        rawTargetItems.map { existing ->
            val r = effectiveReflow[existing.id]
            if (r != null) withPosition(existing, r) else existing
        }
    }

    val finalRect = if (allowWidgetOverlap || canPlaceInList(reflowedTargetItems, desiredRect, subCols, subRows, ignoreItemId = itemId)) {
        desiredRect
    } else if (sourcePageIndex != targetIdx) {
        findFreeCellInList(
            items = rawTargetItems,
            subColumns = subCols,
            subRows = subRows,
            colSpan = item.colSpan,
            rowSpan = item.rowSpan,
            preferred = GridCell(clampedCol, clampedRow),
            ignoreItemId = itemId
        ) ?: return false
    } else {
        return false
    }
    val commitReflow = if (finalRect == desiredRect) effectiveReflow else emptyMap()
    val movedItem = withPosition(item, finalRect)
    update(pruneEmptyPages = true) { current ->
        val nextPages = current.pages.mapIndexed { idx, page ->
            when {
                sourcePageIndex == targetIdx && idx == targetIdx -> {
                    page.copy(
                        items = page.items.map { existing ->
                            when {
                                existing.id == itemId -> movedItem
                                existing.id in commitReflow -> withPosition(existing, commitReflow.getValue(existing.id))
                                else -> existing
                            }
                        }
                    )
                }
                idx == sourcePageIndex -> {
                    page.copy(items = page.items.filterNot { it.id == itemId })
                }
                idx == targetIdx -> {
                    val shifted = if (commitReflow.isEmpty()) {
                        page.items
                    } else {
                        page.items.map { existing ->
                            val r = commitReflow[existing.id]
                            if (r != null) withPosition(existing, r) else existing
                        }
                    }
                    page.copy(items = shifted + movedItem)
                }
                else -> page
            }
        }
        current.copy(pages = nextPages)
    }
    return true
}

internal fun withFreeformPosition(
    item: HomeItem,
    rect: FreeformRect,
    subCols: Int,
    subRows: Int,
    viewportHeightDp: Float
): HomeItem {
    val safeCols = subCols.coerceAtLeast(1)
    val safeRows = subRows.coerceAtLeast(1)
    val safeH = viewportHeightDp.coerceAtLeast(320f)
    val subRowDp = safeH / safeRows
    val approxCSpan = ((rect.widthPct / 100f) * safeCols).roundToInt().coerceIn(1, safeCols)
    val approxCol = ((rect.xPct / 100f) * safeCols).roundToInt().coerceIn(0, (safeCols - approxCSpan).coerceAtLeast(0))
    val approxRSpan = (rect.heightDp / subRowDp).roundToInt().coerceAtLeast(1)
    val approxRow = (rect.yDp / subRowDp).roundToInt().coerceAtLeast(0)
    return when (item) {
        is HomeItem.AppShortcut -> item.copy(col = approxCol, row = approxRow, freeformRect = rect)
        is HomeItem.PinnedShortcutRef -> item.copy(col = approxCol, row = approxRow, freeformRect = rect)
        is HomeItem.ContactRef -> item.copy(col = approxCol, row = approxRow, freeformRect = rect)
        is HomeItem.FolderRef -> item.copy(col = approxCol, row = approxRow, colSpan = approxCSpan, rowSpan = approxRSpan, freeformRect = rect)
        is HomeItem.Widget -> item.copy(col = approxCol, row = approxRow, colSpan = approxCSpan, rowSpan = approxRSpan, freeformRect = rect)
        is HomeItem.BuiltinWidget -> item.copy(col = approxCol, row = approxRow, colSpan = approxCSpan, rowSpan = approxRSpan, freeformRect = rect)
    }
}

fun LauncherStateHolder.resizeHomeItemFreeform(
    itemId: String,
    targetRect: FreeformRect,
    viewportHeightDp: Float
): Boolean {
    val pageIdx = state.pages.indexOfFirst { p -> p.items.any { it.id == itemId } }
    if (pageIdx == -1) return false
    val page = state.pages[pageIdx]
    val existing = page.items.firstOrNull { it.id == itemId } ?: return false
    val subCols = state.subColumns
    val subRows = state.subRows
    val maxBottom = if (existing.pinMode.isPinned || !page.verticalScrollEnabled) viewportHeightDp.coerceAtLeast(320f) else null
    val clean = targetRect.sanitized(
        minWidthPct = existing.minFreeformWidthPct(subCols),
        minHeightDp = existing.minFreeformHeightDp(),
        maxBottomDp = maxBottom
    )
    val curRect = existing.resolvedFreeformRect(subCols, subRows, viewportHeightDp)
    if (existing.freeformRect != null && clean.nearlyEquals(curRect)) return false
    update { current ->
        current.copy(
            pages = current.pages.mapIndexed { idx, p ->
                if (idx != pageIdx) p
                else p.copy(items = p.items.map { if (it.id == itemId) withFreeformPosition(it, clean, subCols, subRows, viewportHeightDp) else it })
            }
        )
    }
    return true
}

fun LauncherStateHolder.moveHomeItemFreeform(
    itemId: String,
    targetPageIndex: Int,
    targetRect: FreeformRect,
    viewportHeightDp: Float
): Boolean {
    val sourcePageIndex = state.pages.indexOfFirst { p -> p.items.any { it.id == itemId } }
    if (sourcePageIndex == -1) return false
    val existing = state.pages[sourcePageIndex].items.firstOrNull { it.id == itemId } ?: return false
    val targetIdx = safePageIndex(state, targetPageIndex)
    val targetPage = state.pages[targetIdx]
    if (sourcePageIndex != targetIdx && pageContainsDuplicateOf(targetPage, existing)) return false
    val subCols = state.subColumns
    val subRows = state.subRows
    val maxBottom = if (existing.pinMode.isPinned || !targetPage.verticalScrollEnabled) viewportHeightDp.coerceAtLeast(320f) else null
    val clean = targetRect.sanitized(
        minWidthPct = existing.minFreeformWidthPct(subCols),
        minHeightDp = existing.minFreeformHeightDp(),
        maxBottomDp = maxBottom
    )
    val moved = withFreeformPosition(existing, clean, subCols, subRows, viewportHeightDp)
    update(pruneEmptyPages = sourcePageIndex != targetIdx) { current ->
        val safeTarget = safePageIndex(current, targetIdx)
        current.copy(
            pages = current.pages.mapIndexed { idx, p ->
                when {
                    idx == sourcePageIndex && idx == safeTarget ->
                        p.copy(items = p.items.map { if (it.id == itemId) moved else it })
                    idx == sourcePageIndex ->
                        p.copy(items = p.items.filterNot { it.id == itemId })
                    idx == safeTarget ->
                        p.copy(items = p.items + moved)
                    else -> p
                }
            }
        )
    }
    return true
}

fun LauncherStateHolder.relocateMatchingItemToFreeform(
    targetPageIndex: Int,
    targetRect: FreeformRect,
    viewportHeightDp: Float,
    matcher: (HomeItem) -> Boolean
) {
    val pages = state.pages
    val safeTarget = safePageIndex(state, targetPageIndex)
    val ownerIdx = if (pages.getOrNull(safeTarget)?.items?.any(matcher) == true) {
        safeTarget
    } else {
        pages.indexOfLast { p -> p.items.any(matcher) }
    }
    if (ownerIdx == -1) return
    val item = pages[ownerIdx].items.lastOrNull(matcher) ?: return
    val targetPage = pages[safeTarget]
    val subCols = state.subColumns
    val subRows = state.subRows
    val maxBottom = if (item.pinMode.isPinned || !targetPage.verticalScrollEnabled) viewportHeightDp.coerceAtLeast(320f) else null
    val clean = targetRect.sanitized(
        minWidthPct = item.minFreeformWidthPct(subCols),
        minHeightDp = item.minFreeformHeightDp(),
        maxBottomDp = maxBottom
    )
    val positioned = withFreeformPosition(item, clean, subCols, subRows, viewportHeightDp)
    update { current ->
        val tgt = safePageIndex(current, safeTarget)
        val updatedPages = current.pages.mapIndexed { idx, p ->
            when {
                idx == ownerIdx && idx == tgt -> p.copy(items = p.items.map { if (it.id == item.id) positioned else it })
                idx == ownerIdx -> p.copy(items = p.items.filterNot { it.id == item.id })
                idx == tgt -> p.copy(items = p.items + positioned)
                else -> p
            }
        }
        val prunedPages = if (ownerIdx != tgt && updatedPages.size > 1 && updatedPages.getOrNull(ownerIdx)?.items?.isEmpty() == true) {
            updatedPages.filterIndexed { idx, _ -> idx != ownerIdx }
        } else {
            updatedPages
        }
        current.copy(
            pages = prunedPages,
            primaryPageIndex = current.primaryPageIndex.coerceIn(0, (prunedPages.size - 1).coerceAtLeast(0))
        )
    }
}

fun LauncherStateHolder.resetHomeItemFreeform(itemId: String) {
    val pageIdx = state.pages.indexOfFirst { p -> p.items.any { it.id == itemId } }
    if (pageIdx == -1) return
    update { current ->
        current.copy(
            pages = current.pages.mapIndexed { idx, p ->
                if (idx != pageIdx) p
                else p.copy(
                    items = p.items.map { item ->
                        if (item.id != itemId) item else when (item) {
                            is HomeItem.AppShortcut -> item.copy(freeformRect = null)
                            is HomeItem.FolderRef -> item.copy(freeformRect = null)
                            is HomeItem.Widget -> item.copy(freeformRect = null)
                            is HomeItem.BuiltinWidget -> item.copy(freeformRect = null)
                            is HomeItem.PinnedShortcutRef -> item.copy(freeformRect = null)
                            is HomeItem.ContactRef -> item.copy(freeformRect = null)
                        }
                    }
                )
            }
        )
    }
}

fun LauncherStateHolder.moveHomeItemToPage(itemId: String, targetPageIndex: Int): Boolean {
    val sourcePageIndex = state.pages.indexOfFirst { page -> page.items.any { it.id == itemId } }
    if (sourcePageIndex == -1) return false
    val targetIdx = safePageIndex(state, targetPageIndex)
    if (sourcePageIndex == targetIdx) return false
    val item = state.pages[sourcePageIndex].items.firstOrNull { it.id == itemId } ?: return false
    return moveHomeItemToCell(itemId, targetIdx, GridCell(item.col, item.row))
}

fun LauncherStateHolder.swapHomeItemsOnPage(pageIndex: Int, itemIdA: String, itemIdB: String) {
    if (itemIdA == itemIdB) return
    if (pageIndex !in state.pages.indices) return
    val page = state.pages[pageIndex]
    val itemA = page.items.firstOrNull { it.id == itemIdA } ?: return
    val itemB = page.items.firstOrNull { it.id == itemIdB } ?: return
    if (itemA.colSpan != itemB.colSpan || itemA.rowSpan != itemB.rowSpan) return

    val rectA = itemA.gridRect()
    val rectB = itemB.gridRect()
    update { current ->
        val nextPages = current.pages.mapIndexed { idx, p ->
            if (idx != pageIndex) {
                p
            } else {
                p.copy(
                    items = p.items.map { item ->
                        when (item.id) {
                            itemIdA -> withPosition(item, rectB)
                            itemIdB -> withPosition(item, rectA)
                            else -> item
                        }
                    }
                )
            }
        }
        current.copy(pages = nextPages)
    }
}

fun LauncherStateHolder.addPinnedShortcutToHome(
    shortcut: PinnedShortcut,
    pageIndex: Int,
    preferredCell: GridCell? = null
): Boolean {
    val existing = findExistingMatchingShortcut(state, shortcut)
    val canonicalId = existing?.id ?: shortcut.id
    val targetIdx = safePageIndex(state, pageIndex)
    val alreadyOnPage = state.pages[targetIdx].items.any {
        it is HomeItem.PinnedShortcutRef && it.shortcutId == canonicalId
    }
    val iconSpan = HomeGridConfig.SUBGRID_SCALE
    update { current ->
        val (resolvedId, merged) = mergeWithExistingShortcut(current, shortcut)
        val nextDrawer = if (resolvedId in current.drawerShortcutIds) {
            current.drawerShortcutIds
        } else {
            current.drawerShortcutIds + resolvedId
        }
        val withShortcut = current.copy(
            pinnedShortcuts = current.pinnedShortcuts + (resolvedId to merged),
            drawerShortcutIds = nextDrawer
        )
        val idxSafe = safePageIndex(withShortcut, pageIndex)
        val onPageNow = withShortcut.pages[idxSafe].items.any {
            it is HomeItem.PinnedShortcutRef && it.shortcutId == resolvedId
        }
        if (onPageNow) {
            withShortcut
        } else {
            placeItemWithOverflowPage(
                current = withShortcut,
                targetPageIndex = pageIndex,
                colSpan = iconSpan,
                rowSpan = iconSpan,
                preferred = preferredCell
            ) { rect ->
                HomeItem.PinnedShortcutRef(
                    id = UUID.randomUUID().toString(),
                    shortcutId = resolvedId,
                    col = rect.col,
                    row = rect.row
                )
            }
        }
    }
    return !alreadyOnPage
}

fun LauncherStateHolder.addPinnedShortcutToFolder(
    shortcut: PinnedShortcut,
    folderId: String
): Boolean {
    if (SmartFolders.isSmartFolder(folderId)) return false
    if (folderId !in state.folders) return false
    update { current ->
        val folder = current.folders[folderId] ?: return@update current
        val (resolvedId, merged) = mergeWithExistingShortcut(current, shortcut)
        val nextIds = if (resolvedId in folder.shortcutIds) folder.shortcutIds else folder.shortcutIds + resolvedId
        val nextDrawer = if (resolvedId in current.drawerShortcutIds) {
            current.drawerShortcutIds
        } else {
            current.drawerShortcutIds + resolvedId
        }
        current.copy(
            pinnedShortcuts = current.pinnedShortcuts + (resolvedId to merged),
            drawerShortcutIds = nextDrawer,
            folders = current.folders + (folderId to folder.copy(shortcutIds = nextIds))
        )
    }
    return true
}

fun LauncherStateHolder.addPinnedShortcutToDrawerReturningId(shortcut: PinnedShortcut): Pair<String, Boolean> {
    var resolvedId = shortcut.id
    var newlyAdded = false
    update { current ->
        val (id, merged) = mergeWithExistingShortcut(current, shortcut)
        resolvedId = id
        newlyAdded = resolvedId !in current.drawerShortcutIds
        val nextDrawer = if (resolvedId in current.drawerShortcutIds) {
            current.drawerShortcutIds
        } else {
            current.drawerShortcutIds + resolvedId
        }
        current.copy(
            pinnedShortcuts = current.pinnedShortcuts + (resolvedId to merged),
            drawerShortcutIds = nextDrawer
        )
    }
    return resolvedId to newlyAdded
}

fun LauncherStateHolder.addPinnedShortcutToDrawer(shortcut: PinnedShortcut): Boolean =
    addPinnedShortcutToDrawerReturningId(shortcut).second

fun LauncherStateHolder.linkPinnedShortcutToDrawer(shortcutId: String): Boolean {
    if (shortcutId !in state.pinnedShortcuts) return false
    if (shortcutId in state.drawerShortcutIds) return false
    update { current ->
        current.copy(drawerShortcutIds = current.drawerShortcutIds + shortcutId)
    }
    return true
}

fun LauncherStateHolder.deleteShortcutEverywhere(shortcutId: String) {
    if (shortcutId.isBlank()) return
    update(pruneEmptyPages = true) { current ->
        val pinToken = DrawerPinnedItemKeys.forShortcut(shortcutId)
        val hiddenToken = DrawerHiddenItemKeys.forShortcut(shortcutId)
        val orderToken = FolderItemOrderKeys.forShortcut(shortcutId)
        val nextPages = current.pages.map { page ->
            page.copy(items = page.items.filterNot { it is HomeItem.PinnedShortcutRef && it.shortcutId == shortcutId })
        }
        val nextFolders = current.folders.mapValues { (_, f) ->
            if (shortcutId in f.shortcutIds || orderToken in f.customItemOrder) {
                f.copy(
                    shortcutIds = f.shortcutIds.filterNot { it == shortcutId },
                    customItemOrder = f.customItemOrder.filterNot { it == orderToken }
                )
            } else {
                f
            }
        }
        val curSettings = current.settings
        val nextSettings = curSettings.copy(
            doubleTapHomeAction = if (curSettings.doubleTapHomeAction == HomeGestureAction.LAUNCH_SHORTCUT && curSettings.doubleTapHomeTarget == shortcutId) HomeGestureAction.NONE else curSettings.doubleTapHomeAction,
            doubleTapHomeTarget = if (curSettings.doubleTapHomeAction == HomeGestureAction.LAUNCH_SHORTCUT && curSettings.doubleTapHomeTarget == shortcutId) "" else curSettings.doubleTapHomeTarget,
            swipeUpHomeAction = if (curSettings.swipeUpHomeAction == HomeGestureAction.LAUNCH_SHORTCUT && curSettings.swipeUpHomeTarget == shortcutId) HomeGestureAction.NONE else curSettings.swipeUpHomeAction,
            swipeUpHomeTarget = if (curSettings.swipeUpHomeAction == HomeGestureAction.LAUNCH_SHORTCUT && curSettings.swipeUpHomeTarget == shortcutId) "" else curSettings.swipeUpHomeTarget,
            swipeDownHomeAction = if (curSettings.swipeDownHomeAction == HomeGestureAction.LAUNCH_SHORTCUT && curSettings.swipeDownHomeTarget == shortcutId) HomeGestureAction.NONE else curSettings.swipeDownHomeAction,
            swipeDownHomeTarget = if (curSettings.swipeDownHomeAction == HomeGestureAction.LAUNCH_SHORTCUT && curSettings.swipeDownHomeTarget == shortcutId) "" else curSettings.swipeDownHomeTarget
        )
        pruneDeletedTokensFromWidgets(
            current.copy(
                settings = nextSettings,
                pages = nextPages,
                folders = nextFolders,
                drawerShortcutIds = current.drawerShortcutIds.filterNot { it == shortcutId },
                pinnedDrawerItemOrder = current.pinnedDrawerItemOrder.filterNot { it == pinToken },
                hiddenDrawerItemKeys = current.hiddenDrawerItemKeys - hiddenToken,
                usageStats = current.usageStats - UsageKeys.forShortcut(shortcutId),
                pinnedShortcuts = current.pinnedShortcuts - shortcutId
            ),
            deletedShortcutIds = setOf(shortcutId)
        )
    }
}

fun LauncherStateHolder.pinDrawerShortcutToHome(
    shortcutId: String,
    pageIndex: Int,
    preferredCell: GridCell? = null
): Boolean {
    if (shortcutId !in state.pinnedShortcuts) return false
    val targetIdx = safePageIndex(state, pageIndex)
    val alreadyOnPage = state.pages[targetIdx].items.any {
        it is HomeItem.PinnedShortcutRef && it.shortcutId == shortcutId
    }
    if (alreadyOnPage) return false
    val iconSpan = HomeGridConfig.SUBGRID_SCALE
    update { current ->
        placeItemWithOverflowPage(
            current = current,
            targetPageIndex = pageIndex,
            colSpan = iconSpan,
            rowSpan = iconSpan,
            preferred = preferredCell
        ) { rect ->
            HomeItem.PinnedShortcutRef(
                id = UUID.randomUUID().toString(),
                shortcutId = shortcutId,
                col = rect.col,
                row = rect.row
            )
        }
    }
    return true
}

fun LauncherStateHolder.dropPinnedShortcutIntoFolder(
    folderId: String,
    shortcutId: String,
    draggedHomeItemId: String? = null,
    removeFromDrawer: Boolean = false
): Boolean {
    if (SmartFolders.isSmartFolder(folderId)) return false
    if (folderId !in state.folders || shortcutId !in state.pinnedShortcuts) return false
    update(pruneEmptyPages = draggedHomeItemId != null) { current ->
        val folder = current.folders[folderId] ?: return@update current
        val nextIds = if (shortcutId in folder.shortcutIds) folder.shortcutIds else folder.shortcutIds + shortcutId
        val nextPages = removeHomeItemIdFromPages(current.pages, draggedHomeItemId)
        val nextDrawer = if (removeFromDrawer) {
            current.drawerShortcutIds.filterNot { it == shortcutId }
        } else {
            current.drawerShortcutIds
        }
        current.copy(
            folders = current.folders + (folderId to folder.copy(shortcutIds = nextIds)),
            drawerShortcutIds = nextDrawer,
            pages = nextPages
        )
    }
    return true
}

fun LauncherStateHolder.moveFolderAppToHome(
    sourceFolderId: String,
    appKey: String,
    targetPageIndex: Int,
    preferredCell: GridCell? = null,
    removeFromSourceFolder: Boolean = true
): Boolean {
    val targetIdx = safePageIndex(state, targetPageIndex)
    val alreadyOnPage = state.pages[targetIdx].items.any {
        it is HomeItem.AppShortcut && it.appKey == appKey
    }
    val iconSpan = HomeGridConfig.SUBGRID_SCALE
    var removedFromFolder = false
    update { current ->
        val afterRemove = if (removeFromSourceFolder && !SmartFolders.isSmartFolder(sourceFolderId)) {
            val src = current.folders[sourceFolderId]
            if (src != null && appKey in src.appKeys) {
                removedFromFolder = true
                val orderToken = FolderItemOrderKeys.forApp(appKey)
                current.copy(
                    folders = current.folders + (
                        sourceFolderId to src.copy(
                            appKeys = src.appKeys.filterNot { it == appKey },
                            customItemOrder = src.customItemOrder.filterNot { it == orderToken }
                        )
                    )
                )
            } else {
                current
            }
        } else {
            current
        }
        if (alreadyOnPage) {
            afterRemove
        } else {
            placeItemWithOverflowPage(
                current = afterRemove,
                targetPageIndex = targetPageIndex,
                colSpan = iconSpan,
                rowSpan = iconSpan,
                preferred = preferredCell
            ) { rect ->
                HomeItem.AppShortcut(
                    id = UUID.randomUUID().toString(),
                    appKey = appKey,
                    col = rect.col,
                    row = rect.row
                )
            }
        }
    }
    return !alreadyOnPage || removedFromFolder
}

fun LauncherStateHolder.moveFolderAppToFolder(
    sourceFolderId: String,
    targetFolderId: String,
    appKey: String,
    removeFromSourceFolder: Boolean = true
): Boolean {
    if (sourceFolderId == targetFolderId || SmartFolders.isSmartFolder(targetFolderId)) return false
    if (targetFolderId !in state.folders) return false
    update { current ->
        var nextFolders = current.folders
        if (removeFromSourceFolder && !SmartFolders.isSmartFolder(sourceFolderId)) {
            val src = nextFolders[sourceFolderId]
            if (src != null) {
                val orderToken = FolderItemOrderKeys.forApp(appKey)
                nextFolders = nextFolders + (
                    sourceFolderId to src.copy(
                        appKeys = src.appKeys.filterNot { it == appKey },
                        customItemOrder = src.customItemOrder.filterNot { it == orderToken }
                    )
                )
            }
        }
        val dst = nextFolders[targetFolderId] ?: return@update current
        val nextDstKeys = if (appKey in dst.appKeys) dst.appKeys else dst.appKeys + appKey
        nextFolders = nextFolders + (targetFolderId to dst.copy(appKeys = nextDstKeys))
        current.copy(folders = nextFolders)
    }
    return true
}

fun LauncherStateHolder.moveFolderShortcutToHome(
    folderId: String,
    shortcutId: String,
    targetPageIndex: Int,
    preferredCell: GridCell? = null,
    removeFromSourceFolder: Boolean = true
): Boolean {
    if (shortcutId !in state.pinnedShortcuts) return false
    val targetIdx = safePageIndex(state, targetPageIndex)
    val alreadyOnPage = state.pages[targetIdx].items.any {
        it is HomeItem.PinnedShortcutRef && it.shortcutId == shortcutId
    }
    val iconSpan = HomeGridConfig.SUBGRID_SCALE
    var removedFromFolder = false
    update { current ->
        val folder = current.folders[folderId]
        val withoutInFolder = if (removeFromSourceFolder && !SmartFolders.isSmartFolder(folderId) && folder != null && shortcutId in folder.shortcutIds) {
            removedFromFolder = true
            val orderToken = FolderItemOrderKeys.forShortcut(shortcutId)
            current.copy(
                folders = current.folders + (
                    folderId to folder.copy(
                        shortcutIds = folder.shortcutIds.filterNot { it == shortcutId },
                        customItemOrder = folder.customItemOrder.filterNot { it == orderToken }
                    )
                )
            )
        } else {
            current
        }
        if (alreadyOnPage) {
            withoutInFolder
        } else {
            placeItemWithOverflowPage(
                current = withoutInFolder,
                targetPageIndex = targetPageIndex,
                colSpan = iconSpan,
                rowSpan = iconSpan,
                preferred = preferredCell
            ) { rect ->
                HomeItem.PinnedShortcutRef(
                    id = UUID.randomUUID().toString(),
                    shortcutId = shortcutId,
                    col = rect.col,
                    row = rect.row
                )
            }
        }
    }
    return !alreadyOnPage || removedFromFolder
}

fun LauncherStateHolder.moveFolderShortcutToFolder(
    sourceFolderId: String,
    targetFolderId: String,
    shortcutId: String,
    removeFromSourceFolder: Boolean = true
): Boolean {
    if (sourceFolderId == targetFolderId || SmartFolders.isSmartFolder(targetFolderId)) return false
    if (targetFolderId !in state.folders || shortcutId !in state.pinnedShortcuts) return false
    update { current ->
        var nextFolders = current.folders
        if (removeFromSourceFolder && !SmartFolders.isSmartFolder(sourceFolderId)) {
            val src = nextFolders[sourceFolderId]
            if (src != null) {
                val orderToken = FolderItemOrderKeys.forShortcut(shortcutId)
                nextFolders = nextFolders + (
                    sourceFolderId to src.copy(
                        shortcutIds = src.shortcutIds.filterNot { it == shortcutId },
                        customItemOrder = src.customItemOrder.filterNot { it == orderToken }
                    )
                )
            }
        }
        val dst = nextFolders[targetFolderId] ?: return@update current
        val nextDstIds = if (shortcutId in dst.shortcutIds) dst.shortcutIds else dst.shortcutIds + shortcutId
        nextFolders = nextFolders + (targetFolderId to dst.copy(shortcutIds = nextDstIds))
        current.copy(folders = nextFolders)
    }
    return true
}

fun LauncherStateHolder.addContactToHome(
    contact: CachedContact,
    pageIndex: Int,
    preferredCell: GridCell? = null
): Boolean {
    if (contact.lookupKey.isBlank()) return false
    val canonicalKey = findExistingContactLookupKey(state, contact) ?: contact.lookupKey
    val targetIdx = safePageIndex(state, pageIndex)
    val alreadyOnPage = state.pages[targetIdx].items.any {
        it is HomeItem.ContactRef && it.lookupKey == canonicalKey
    }
    if (alreadyOnPage) return false
    val iconSpan = HomeGridConfig.SUBGRID_SCALE
    update { current ->
        val resolvedKey = findExistingContactLookupKey(current, contact) ?: contact.lookupKey
        val merged = contact.copy(lookupKey = resolvedKey)
        val withContact = current.copy(
            cachedContacts = current.cachedContacts + (resolvedKey to merged)
        )
        placeItemWithOverflowPage(
            current = withContact,
            targetPageIndex = pageIndex,
            colSpan = iconSpan,
            rowSpan = iconSpan,
            preferred = preferredCell
        ) { rect ->
            HomeItem.ContactRef(
                id = UUID.randomUUID().toString(),
                lookupKey = resolvedKey,
                col = rect.col,
                row = rect.row
            )
        }
    }
    return true
}

fun LauncherStateHolder.pinCachedContactToHome(
    lookupKey: String,
    pageIndex: Int,
    preferredCell: GridCell? = null
): Boolean {
    val contact = state.cachedContacts[lookupKey] ?: return false
    return addContactToHome(contact, pageIndex, preferredCell)
}

fun LauncherStateHolder.addContactToFolder(
    contact: CachedContact,
    folderId: String
): Boolean {
    if (contact.lookupKey.isBlank() || SmartFolders.isSmartFolder(folderId)) return false
    if (folderId !in state.folders) return false
    update { current ->
        val folder = current.folders[folderId] ?: return@update current
        val resolvedKey = findExistingContactLookupKey(current, contact) ?: contact.lookupKey
        val merged = contact.copy(lookupKey = resolvedKey)
        val nextKeys = if (resolvedKey in folder.contactLookupKeys) {
            folder.contactLookupKeys
        } else {
            folder.contactLookupKeys + resolvedKey
        }
        current.copy(
            cachedContacts = current.cachedContacts + (resolvedKey to merged),
            folders = current.folders + (folderId to folder.copy(contactLookupKeys = nextKeys))
        )
    }
    return true
}

fun LauncherStateHolder.addContactToDrawerReturningKey(contact: CachedContact): Pair<String, Boolean> {
    if (contact.lookupKey.isBlank()) return "" to false
    var resolvedKey = contact.lookupKey
    var newlyAdded = false
    update { current ->
        resolvedKey = findExistingContactLookupKey(current, contact) ?: contact.lookupKey
        newlyAdded = resolvedKey !in current.drawerContactLookupKeys
        val merged = contact.copy(lookupKey = resolvedKey)
        val nextDrawer = if (resolvedKey in current.drawerContactLookupKeys) {
            current.drawerContactLookupKeys
        } else {
            current.drawerContactLookupKeys + resolvedKey
        }
        current.copy(
            cachedContacts = current.cachedContacts + (resolvedKey to merged),
            drawerContactLookupKeys = nextDrawer
        )
    }
    return resolvedKey to newlyAdded
}

fun LauncherStateHolder.addContactToDrawer(contact: CachedContact): Boolean =
    addContactToDrawerReturningKey(contact).second

fun LauncherStateHolder.linkContactToDrawer(lookupKey: String): Boolean {
    if (lookupKey !in state.cachedContacts) return false
    if (lookupKey in state.drawerContactLookupKeys) return false
    update { current ->
        current.copy(drawerContactLookupKeys = current.drawerContactLookupKeys + lookupKey)
    }
    return true
}

fun LauncherStateHolder.syncRefreshedCachedContacts(updated: Map<String, CachedContact>) {
    if (updated.isEmpty()) return
    update { current ->
        var anyChanged = false
        val nextMap = LinkedHashMap(current.cachedContacts)
        updated.forEach { (lookupKey, refreshed) ->
            val existing = nextMap[lookupKey]
            if (existing != null && existing != refreshed) {
                nextMap[lookupKey] = refreshed
                anyChanged = true
            }
        }
        if (!anyChanged) return@update current
        current.copy(cachedContacts = nextMap)
    }
}

fun LauncherStateHolder.deleteContactEverywhere(lookupKey: String) {
    if (lookupKey.isBlank()) return
    update(pruneEmptyPages = true) { current ->
        val pinToken = DrawerPinnedItemKeys.forContact(lookupKey)
        val hiddenToken = DrawerHiddenItemKeys.forContact(lookupKey)
        val orderToken = FolderItemOrderKeys.forContact(lookupKey)
        val nextPages = current.pages.map { page ->
            page.copy(items = page.items.filterNot { it is HomeItem.ContactRef && it.lookupKey == lookupKey })
        }
        val nextFolders = current.folders.mapValues { (_, f) ->
            if (lookupKey in f.contactLookupKeys || orderToken in f.customItemOrder) {
                f.copy(
                    contactLookupKeys = f.contactLookupKeys.filterNot { it == lookupKey },
                    customItemOrder = f.customItemOrder.filterNot { it == orderToken }
                )
            } else {
                f
            }
        }
        pruneDeletedTokensFromWidgets(
            current.copy(
                pages = nextPages,
                folders = nextFolders,
                drawerContactLookupKeys = current.drawerContactLookupKeys.filterNot { it == lookupKey },
                pinnedDrawerItemOrder = current.pinnedDrawerItemOrder.filterNot { it == pinToken },
                hiddenDrawerItemKeys = current.hiddenDrawerItemKeys - hiddenToken,
                usageStats = current.usageStats - UsageKeys.forContact(lookupKey),
                cachedContacts = current.cachedContacts - lookupKey,
                contactDefaultActions = current.contactDefaultActions - lookupKey
            ),
            deletedContactKeys = setOf(lookupKey)
        )
    }
}

fun LauncherStateHolder.removeContactFromFolder(folderId: String, lookupKey: String) {
    if (SmartFolders.isSmartFolder(folderId)) return
    val existing = state.folders[folderId] ?: return
    if (lookupKey !in existing.contactLookupKeys) return
    val orderToken = FolderItemOrderKeys.forContact(lookupKey)
    update { current ->
        val cur = current.folders[folderId] ?: return@update current
        val next = current.copy(
            folders = current.folders + (
                folderId to cur.copy(
                    contactLookupKeys = cur.contactLookupKeys.filterNot { it == lookupKey },
                    customItemOrder = cur.customItemOrder.filterNot { it == orderToken }
                )
            )
        )
        if (isContactPinnedAnywhere(next, lookupKey)) {
            next
        } else {
            next.copy(usageStats = next.usageStats - UsageKeys.forContact(lookupKey))
        }
    }
}

fun LauncherStateHolder.dropContactIntoFolder(
    folderId: String,
    lookupKey: String,
    draggedHomeItemId: String? = null,
    sourceFolderId: String? = null,
    removeFromDrawer: Boolean = false
): Boolean {
    if (SmartFolders.isSmartFolder(folderId)) return false
    if (folderId !in state.folders || lookupKey !in state.cachedContacts) return false
    if (sourceFolderId != null && sourceFolderId == folderId) return false
    update(pruneEmptyPages = draggedHomeItemId != null) { current ->
        var nextFolders = current.folders
        if (sourceFolderId != null && !SmartFolders.isSmartFolder(sourceFolderId)) {
            val src = nextFolders[sourceFolderId]
            if (src != null) {
                val orderToken = FolderItemOrderKeys.forContact(lookupKey)
                nextFolders = nextFolders + (
                    sourceFolderId to src.copy(
                        contactLookupKeys = src.contactLookupKeys.filterNot { it == lookupKey },
                        customItemOrder = src.customItemOrder.filterNot { it == orderToken }
                    )
                )
            }
        }
        val dst = nextFolders[folderId] ?: return@update current
        val nextKeys = if (lookupKey in dst.contactLookupKeys) {
            dst.contactLookupKeys
        } else {
            dst.contactLookupKeys + lookupKey
        }
        nextFolders = nextFolders + (folderId to dst.copy(contactLookupKeys = nextKeys))

        val nextPages = if (draggedHomeItemId != null) {
            current.pages.map { page ->
                page.copy(items = page.items.filterNot { it.id == draggedHomeItemId })
            }
        } else {
            current.pages
        }
        val nextDrawer = if (removeFromDrawer) {
            current.drawerContactLookupKeys.filterNot { it == lookupKey }
        } else {
            current.drawerContactLookupKeys
        }
        current.copy(
            folders = nextFolders,
            drawerContactLookupKeys = nextDrawer,
            pages = nextPages
        )
    }
    return true
}

fun LauncherStateHolder.moveFolderContactToHome(
    folderId: String,
    lookupKey: String,
    targetPageIndex: Int,
    preferredCell: GridCell? = null,
    removeFromSourceFolder: Boolean = true
): Boolean {
    if (lookupKey !in state.cachedContacts) return false
    val targetIdx = safePageIndex(state, targetPageIndex)
    val alreadyOnPage = state.pages[targetIdx].items.any {
        it is HomeItem.ContactRef && it.lookupKey == lookupKey
    }
    val iconSpan = HomeGridConfig.SUBGRID_SCALE
    var removedFromFolder = false
    update { current ->
        val folder = current.folders[folderId]
        val withoutInFolder = if (removeFromSourceFolder && !SmartFolders.isSmartFolder(folderId) && folder != null && lookupKey in folder.contactLookupKeys) {
            removedFromFolder = true
            val orderToken = FolderItemOrderKeys.forContact(lookupKey)
            current.copy(
                folders = current.folders + (
                    folderId to folder.copy(
                        contactLookupKeys = folder.contactLookupKeys.filterNot { it == lookupKey },
                        customItemOrder = folder.customItemOrder.filterNot { it == orderToken }
                    )
                )
            )
        } else {
            current
        }
        if (alreadyOnPage) {
            withoutInFolder
        } else {
            placeItemWithOverflowPage(
                current = withoutInFolder,
                targetPageIndex = targetPageIndex,
                colSpan = iconSpan,
                rowSpan = iconSpan,
                preferred = preferredCell
            ) { rect ->
                HomeItem.ContactRef(
                    id = UUID.randomUUID().toString(),
                    lookupKey = lookupKey,
                    col = rect.col,
                    row = rect.row
                )
            }
        }
    }
    return !alreadyOnPage || removedFromFolder
}

fun LauncherStateHolder.removeShortcutFromFolder(folderId: String, shortcutId: String) {
    if (SmartFolders.isSmartFolder(folderId)) return
    val existing = state.folders[folderId] ?: return
    if (shortcutId !in existing.shortcutIds) return
    val orderToken = FolderItemOrderKeys.forShortcut(shortcutId)
    update { current ->
        val cur = current.folders[folderId] ?: return@update current
        val next = current.copy(
            folders = current.folders + (
                folderId to cur.copy(
                    shortcutIds = cur.shortcutIds.filterNot { it == shortcutId },
                    customItemOrder = cur.customItemOrder.filterNot { it == orderToken }
                )
            )
        )
        if (isShortcutPinnedAnywhere(next, shortcutId)) {
            next
        } else {
            next.copy(usageStats = next.usageStats - UsageKeys.forShortcut(shortcutId))
        }
    }
}

private fun removeHomeItemIdFromPages(pages: List<HomePage>, itemId: String?): List<HomePage> =
    if (itemId == null) pages else pages.map { page -> page.copy(items = page.items.filterNot { it.id == itemId }) }

fun LauncherStateHolder.removeHomeItem(itemId: String) {
    val target = state.pages.asSequence().flatMap { it.items.asSequence() }.firstOrNull { it.id == itemId }
        ?: return
    if (target is HomeItem.FolderRef) {
        unlinkFolderFromHome(target.folderId)
        return
    }
    if (target is HomeItem.Widget) {
        safeDeleteWidgetId(target.appWidgetId)
    }
    update(pruneEmptyPages = true) { current ->
        val next = current.copy(pages = removeHomeItemIdFromPages(current.pages, itemId))
        when (target) {
            is HomeItem.ContactRef -> if (isContactPinnedAnywhere(next, target.lookupKey)) next else next.copy(usageStats = next.usageStats - UsageKeys.forContact(target.lookupKey))
            is HomeItem.PinnedShortcutRef -> if (isShortcutPinnedAnywhere(next, target.shortcutId)) next else next.copy(usageStats = next.usageStats - UsageKeys.forShortcut(target.shortcutId))
            else -> next
        }
    }
}

fun LauncherStateHolder.addBuiltinWidgetToHome(
    type: BuiltinWidgetType,
    pageIndex: Int,
    itemsConfig: ItemsWidgetConfig? = null
) {
    update { current ->
        val defaultCols = if (type == BuiltinWidgetType.EMPTY) 2 else 4
        val minC = type.minHomeColSpan(current.subColumns)
        val minR = type.minHomeRowSpan(current.subRows)
        val subCSpan = (defaultCols * HomeGridConfig.SUBGRID_SCALE).coerceIn(minC, current.subColumns)
        val subRSpan = type.defaultHomeRowSpan.coerceIn(minR, current.subRows)
        val newId = UUID.randomUUID().toString()
        val resolvedItemsCfg = if (type == BuiltinWidgetType.ITEMS) {
            (itemsConfig ?: defaultItemsWidgetConfig(newId)).copy(id = newId, enabled = true)
        } else {
            null
        }
        placeItemWithOverflowPage(
            current = current,
            targetPageIndex = pageIndex,
            colSpan = subCSpan,
            rowSpan = subRSpan,
            preferred = null
        ) { rect ->
            HomeItem.BuiltinWidget(
                id = newId,
                type = type,
                col = rect.col,
                row = rect.row,
                colSpan = rect.colSpan,
                rowSpan = rect.rowSpan,
                itemsConfig = resolvedItemsCfg
            )
        }
    }
}

fun LauncherStateHolder.updateBuiltinItemsWidgetConfig(
    itemId: String,
    config: ItemsWidgetConfig
) {
    update { current ->
        current.copy(
            pages = current.pages.map { page ->
                page.copy(
                    items = page.items.map { item ->
                        if (item is HomeItem.BuiltinWidget && item.id == itemId && item.type == BuiltinWidgetType.ITEMS) {
                            item.copy(itemsConfig = config.copy(id = itemId, enabled = true))
                        } else {
                            item
                        }
                    }
                )
            }
        )
    }
}

fun LauncherStateHolder.bringHomeItemToFront(itemId: String) {
    update { current ->
        current.copy(
            pages = current.pages.map { page ->
                val target = page.items.firstOrNull { it.id == itemId } ?: return@map page
                page.copy(items = page.items.filterNot { it.id == itemId } + target)
            }
        )
    }
}

fun LauncherStateHolder.sendHomeItemToBack(itemId: String) {
    update { current ->
        current.copy(
            pages = current.pages.map { page ->
                val target = page.items.firstOrNull { it.id == itemId } ?: return@map page
                page.copy(items = listOf(target) + page.items.filterNot { it.id == itemId })
            }
        )
    }
}

fun LauncherStateHolder.setHomeItemPinMode(
    itemId: String,
    pinMode: HomeItemPinMode
) {
    update { current ->
        val viewportSubRows = current.subRows
        current.copy(
            pages = current.pages.map { page ->
                page.copy(
                    items = page.items.map { item ->
                        if (item.id != itemId) {
                            item
                        } else {
                            val nextRow = if (pinMode.isPinned) {
                                item.row.coerceIn(0, (viewportSubRows - item.rowSpan).coerceAtLeast(0))
                            } else {
                                item.row
                            }
                            when (item) {
                                is HomeItem.Widget -> item.copy(pinMode = pinMode, row = nextRow)
                                is HomeItem.BuiltinWidget -> item.copy(pinMode = pinMode, row = nextRow)
                                else -> item
                            }
                        }
                    }
                )
            }
        )
    }
}

fun LauncherStateHolder.addWidgetToHome(
    appWidgetId: Int,
    colSpanFullCells: Int,
    rowSpanFullCells: Int,
    pageIndex: Int,
    providerComponent: String?
) {
    update { current ->
        val subCSpan = (colSpanFullCells * HomeGridConfig.SUBGRID_SCALE).coerceIn(1, current.subColumns)
        val subRSpan = (rowSpanFullCells * HomeGridConfig.SUBGRID_SCALE).coerceIn(1, current.subRows)
        placeItemWithOverflowPage(
            current = current,
            targetPageIndex = pageIndex,
            colSpan = subCSpan,
            rowSpan = subRSpan,
            preferred = null
        ) { rect ->
            HomeItem.Widget(
                id = UUID.randomUUID().toString(),
                appWidgetId = appWidgetId,
                col = rect.col,
                row = rect.row,
                colSpan = rect.colSpan,
                rowSpan = rect.rowSpan,
                providerComponent = providerComponent
            )
        }
    }
}

fun LauncherStateHolder.updateBoundHomeWidgetId(
    itemId: String,
    newAppWidgetId: Int,
    providerComponent: String?
): Boolean {
    val existing = state.pages
        .asSequence()
        .flatMap { it.items.asSequence() }
        .filterIsInstance<HomeItem.Widget>()
        .firstOrNull { it.id == itemId }
        ?: return false
    if (existing.appWidgetId != newAppWidgetId) {
        safeDeleteWidgetId(existing.appWidgetId)
    }
    var updated = false
    update { current ->
        val nextPages = current.pages.map { page ->
            page.copy(
                items = page.items.map { item ->
                    if (item is HomeItem.Widget && item.id == itemId) {
                        updated = true
                        item.copy(
                            appWidgetId = newAppWidgetId,
                            providerComponent = providerComponent ?: item.providerComponent
                        )
                    } else {
                        item
                    }
                }
            )
        }
        current.copy(pages = nextPages)
    }
    return updated
}

fun LauncherStateHolder.resizeWidgetRect(
    itemId: String,
    targetRect: GridRect
): Boolean {
    val pageIdx = state.pages.indexOfFirst { page -> page.items.any { it.id == itemId } }
    if (pageIdx == -1) return false
    val page = state.pages[pageIdx]
    val existing = page.items.firstOrNull { it.id == itemId } ?: return false
    val subCols = state.subColumns
    val subRows = if (existing.pinMode.isPinned) state.subRows else state.pageMaxSubRows(page)

    val (minColSpan, minRowSpan) = when (existing) {
        is HomeItem.Widget -> 1 to 1 // 0.5 x 0.5 cell minimum
        is HomeItem.BuiltinWidget ->
            existing.type.minHomeColSpan(subCols) to existing.type.minHomeRowSpan(subRows)
        is HomeItem.FolderRef -> HomeGridConfig.SUBGRID_SCALE to HomeGridConfig.SUBGRID_SCALE // 1.0 x 1.0 cell minimum
        else -> return false
    }

    val clampedLeft = targetRect.col.coerceIn(0, (subCols - minColSpan).coerceAtLeast(0))
    val clampedRight = (targetRect.col + targetRect.colSpan).coerceIn(clampedLeft + minColSpan, subCols)
    val clampedTop = targetRect.row.coerceIn(0, (subRows - minRowSpan).coerceAtLeast(0))
    val clampedBottom = (targetRect.row + targetRect.rowSpan).coerceIn(clampedTop + minRowSpan, subRows)

    val desired = GridRect(
        col = clampedLeft,
        row = clampedTop,
        colSpan = clampedRight - clampedLeft,
        rowSpan = clampedBottom - clampedTop
    )

    val existingRect = existing.gridRect()
    if (desired == existingRect) return false

    val candidate = if (state.settings.allowOverlappingWidgets) {
        desired
    } else {
        resolveClosestValidResizeRect(
            existingRect = existingRect,
            desiredRect = desired,
            items = page.items,
            subColumns = subCols,
            subRows = subRows,
            ignoreItemId = itemId
        )
    }

    if (candidate == existingRect) return false

    update { current ->
        val nextPages = current.pages.mapIndexed { idx, p ->
            if (idx != pageIdx) {
                p
            } else {
                p.copy(
                    items = p.items.map { item ->
                        if (item.id == itemId) withPosition(item, candidate) else item
                    }
                )
            }
        }
        current.copy(pages = nextPages)
    }
    return true
}


