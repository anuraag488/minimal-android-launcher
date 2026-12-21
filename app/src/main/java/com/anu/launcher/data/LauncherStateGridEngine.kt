package com.anu.launcher.data

import com.anu.launcher.model.GridCell
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HomePage
import com.anu.launcher.model.LauncherState
import java.util.UUID
import kotlin.math.abs

internal fun safePageIndex(current: LauncherState, requested: Int): Int {
    return requested.coerceIn(0, (current.pages.size - 1).coerceAtLeast(0))
}

internal fun canPlaceInList(
    items: List<HomeItem>,
    rect: GridRect,
    subColumns: Int,
    subRows: Int,
    ignoreItemId: String? = null
): Boolean {
    if (!rect.isWithinGrid(subColumns, subRows)) return false
    return items.none { it.id != ignoreItemId && it.gridRect().overlaps(rect) }
}

internal fun findFreeCellInList(
    items: List<HomeItem>,
    subColumns: Int,
    subRows: Int,
    colSpan: Int = HomeGridConfig.SUBGRID_SCALE,
    rowSpan: Int = HomeGridConfig.SUBGRID_SCALE,
    preferred: GridCell? = null,
    ignoreItemId: String? = null
): GridRect? {
    val cSpan = colSpan.coerceIn(1, subColumns)
    val rSpan = rowSpan.coerceIn(1, subRows)

    if (preferred != null) {
        val c = preferred.col.coerceIn(0, subColumns - cSpan)
        val r = preferred.row.coerceIn(0, subRows - rSpan)
        val direct = GridRect(c, r, cSpan, rSpan)
        if (canPlaceInList(items, direct, subColumns, subRows, ignoreItemId)) return direct
    }

    // First scan full-cell aligned positions so newly added icons line up cleanly
    val wholeCandidates = mutableListOf<GridRect>()
    run {
        var r = 0
        while (r <= subRows - rSpan) {
            var c = 0
            while (c <= subColumns - cSpan) {
                val rect = GridRect(c, r, cSpan, rSpan)
                if (canPlaceInList(items, rect, subColumns, subRows, ignoreItemId)) {
                    wholeCandidates.add(rect)
                }
                c += HomeGridConfig.SUBGRID_SCALE
            }
            r += HomeGridConfig.SUBGRID_SCALE
        }
    }
    val pool = if (wholeCandidates.isNotEmpty()) {
        wholeCandidates
    } else {
        // Fall back to any half-cell sub-grid slot
        buildList {
            for (r in 0..(subRows - rSpan)) {
                for (c in 0..(subColumns - cSpan)) {
                    val rect = GridRect(c, r, cSpan, rSpan)
                    if (canPlaceInList(items, rect, subColumns, subRows, ignoreItemId)) {
                        add(rect)
                    }
                }
            }
        }
    }
    if (pool.isEmpty()) return null
    if (preferred == null) return pool.first()
    return pool.minByOrNull { rect ->
        val dc = rect.col - preferred.col
        val dr = rect.row - preferred.row
        dc * dc + dr * dr
    }
}

internal fun placeItemWithOverflowPage(
    current: LauncherState,
    targetPageIndex: Int,
    colSpan: Int,
    rowSpan: Int,
    preferred: GridCell? = null,
    builder: (GridRect) -> HomeItem
): LauncherState {
    val subCols = current.subColumns
    val idxSafe = safePageIndex(current, targetPageIndex)
    val safeCSpan = colSpan.coerceIn(1, subCols)

    // 1. Try the requested page first (honoring preferred cell if supplied)
    val targetPage = current.pages[idxSafe]
    val targetSubRows = current.pageMaxSubRows(targetPage)
    val targetRSpan = rowSpan.coerceIn(1, targetSubRows)
    val directSlot = findFreeCellInList(targetPage.items, subCols, targetSubRows, safeCSpan, targetRSpan, preferred)
    if (directSlot != null) {
        val item = builder(directSlot)
        val nextPages = current.pages.mapIndexed { idx, page ->
            if (idx == idxSafe) page.copy(items = page.items + item) else page
        }
        return current.copy(pages = nextPages)
    }

    // 2. Scan all other existing pages for empty cells before creating a new page
    val probeItem = builder(GridRect(0, 0, safeCSpan, 1))
    val fallbackPageOrder = ((idxSafe + 1) until current.pages.size) + (0 until idxSafe)
    for (pageIdx in fallbackPageOrder) {
        val candidatePage = current.pages[pageIdx]
        if (pageContainsDuplicateOf(candidatePage, probeItem)) continue
        val candidateSubRows = current.pageMaxSubRows(candidatePage)
        val candidateRSpan = rowSpan.coerceIn(1, candidateSubRows)
        val slot = findFreeCellInList(candidatePage.items, subCols, candidateSubRows, safeCSpan, candidateRSpan, preferred = null)
        if (slot != null) {
            val item = builder(slot)
            val nextPages = current.pages.mapIndexed { idx, page ->
                if (idx == pageIdx) page.copy(items = page.items + item) else page
            }
            return current.copy(pages = nextPages)
        }
    }

    // 3. Append a new page if below MAX_PAGES; otherwise auto-expand target page vertically
    if (current.pages.size < HomeGridConfig.MAX_PAGES) {
        val newPageRSpan = rowSpan.coerceIn(1, current.subRows)
        val item = builder(GridRect(0, 0, safeCSpan, newPageRSpan))
        val newPage = HomePage(id = UUID.randomUUID().toString(), items = listOf(item))
        return current.copy(pages = current.pages + newPage)
    }
    val expandedSubRows = maxOf(current.subRows, HomeGridConfig.MAX_SCROLLABLE_SUB_ROWS)
    val expandedRSpan = rowSpan.coerceIn(1, expandedSubRows)
    val expandedSlot = findFreeCellInList(
        items = targetPage.items,
        subColumns = subCols,
        subRows = expandedSubRows,
        colSpan = safeCSpan,
        rowSpan = expandedRSpan,
        preferred = null
    ) ?: return current
    val item = builder(expandedSlot)
    val nextPages = current.pages.mapIndexed { idx, page ->
        if (idx == idxSafe) page.copy(items = page.items + item, verticalScrollEnabled = true) else page
    }
    return current.copy(pages = nextPages)
}

internal fun resolveClosestValidResizeRect(
    existingRect: GridRect,
    desiredRect: GridRect,
    items: List<HomeItem>,
    subColumns: Int,
    subRows: Int,
    ignoreItemId: String
): GridRect {
    if (canPlaceInList(items, desiredRect, subColumns, subRows, ignoreItemId)) {
        return desiredRect
    }

    fun stepHorizontal(base: GridRect): GridRect {
        var best = base
        val desiredLeft = desiredRect.col
        val desiredRight = desiredRect.col + desiredRect.colSpan
        val baseLeft = base.col
        val baseRight = base.col + base.colSpan

        if (desiredLeft != baseLeft) {
            val dir = if (desiredLeft < baseLeft) -1 else 1
            var c = baseLeft
            while (c != desiredLeft) {
                val nextC = c + dir
                val next = GridRect(nextC, best.row, baseRight - nextC, best.rowSpan)
                if (next.colSpan >= 1 && canPlaceInList(items, next, subColumns, subRows, ignoreItemId)) {
                    best = next
                    c = nextC
                } else {
                    break
                }
            }
        } else if (desiredRight != baseRight) {
            val dir = if (desiredRight > baseRight) 1 else -1
            var r = baseRight
            while (r != desiredRight) {
                val nextR = r + dir
                val next = GridRect(best.col, best.row, nextR - best.col, best.rowSpan)
                if (next.colSpan >= 1 && canPlaceInList(items, next, subColumns, subRows, ignoreItemId)) {
                    best = next
                    r = nextR
                } else {
                    break
                }
            }
        }
        return best
    }

    fun stepVertical(base: GridRect): GridRect {
        var best = base
        val desiredTop = desiredRect.row
        val desiredBottom = desiredRect.row + desiredRect.rowSpan
        val baseTop = base.row
        val baseBottom = base.row + base.rowSpan

        if (desiredTop != baseTop) {
            val dir = if (desiredTop < baseTop) -1 else 1
            var t = baseTop
            while (t != desiredTop) {
                val nextT = t + dir
                val next = GridRect(best.col, nextT, best.colSpan, baseBottom - nextT)
                if (next.rowSpan >= 1 && canPlaceInList(items, next, subColumns, subRows, ignoreItemId)) {
                    best = next
                    t = nextT
                } else {
                    break
                }
            }
        } else if (desiredBottom != baseBottom) {
            val dir = if (desiredBottom > baseBottom) 1 else -1
            var b = baseBottom
            while (b != desiredBottom) {
                val nextB = b + dir
                val next = GridRect(best.col, best.row, best.colSpan, nextB - best.row)
                if (next.rowSpan >= 1 && canPlaceInList(items, next, subColumns, subRows, ignoreItemId)) {
                    best = next
                    b = nextB
                } else {
                    break
                }
            }
        }
        return best
    }

    fun edgeDistance(rect: GridRect): Int {
        val dl = abs(rect.col - desiredRect.col)
        val dr = abs((rect.col + rect.colSpan) - (desiredRect.col + desiredRect.colSpan))
        val dt = abs(rect.row - desiredRect.row)
        val db = abs((rect.row + rect.rowSpan) - (desiredRect.row + desiredRect.rowSpan))
        return dl + dr + dt + db
    }

    val horizThenVert = stepVertical(stepHorizontal(existingRect))
    val vertThenHoriz = stepHorizontal(stepVertical(existingRect))
    return if (edgeDistance(horizThenVert) <= edgeDistance(vertThenHoriz)) {
        horizThenVert
    } else {
        vertThenHoriz
    }
}

internal fun withPosition(item: HomeItem, rect: GridRect): HomeItem = when (item) {
    is HomeItem.AppShortcut -> item.copy(col = rect.col, row = rect.row)
    is HomeItem.FolderRef -> item.copy(
        col = rect.col,
        row = rect.row,
        colSpan = rect.colSpan,
        rowSpan = rect.rowSpan
    )
    is HomeItem.Widget -> item.copy(
        col = rect.col,
        row = rect.row,
        colSpan = rect.colSpan,
        rowSpan = rect.rowSpan
    )
    is HomeItem.SmartHub -> item.copy(
        col = rect.col,
        row = rect.row,
        colSpan = rect.colSpan,
        rowSpan = rect.rowSpan
    )
    is HomeItem.WeatherCalendarWidget -> item.copy(
        col = rect.col,
        row = rect.row,
        colSpan = rect.colSpan,
        rowSpan = rect.rowSpan
    )
    is HomeItem.NotificationsWidget -> item.copy(
        col = rect.col,
        row = rect.row,
        colSpan = rect.colSpan,
        rowSpan = rect.rowSpan
    )
    is HomeItem.AppDrawerWidget -> item.copy(
        col = rect.col,
        row = rect.row,
        colSpan = rect.colSpan,
        rowSpan = rect.rowSpan
    )
    is HomeItem.PinnedShortcutRef -> item.copy(col = rect.col, row = rect.row)
    is HomeItem.ContactRef -> item.copy(col = rect.col, row = rect.row)
}

internal fun reflowHomeGridSize(
    current: LauncherState,
    clampedCols: Int,
    clampedRows: Int
): LauncherState {
    val nextSettings = current.settings.copy(homeColumns = clampedCols, homeRows = clampedRows)
    val subCols = nextSettings.subColumns
    val subRows = nextSettings.subRows

    val overflowItems = mutableListOf<HomeItem>()
    val reflowedPages = current.pages.map { page ->
        val pageSubRows = if (page.verticalScrollEnabled) {
            maxOf(subRows, HomeGridConfig.MAX_SCROLLABLE_SUB_ROWS)
        } else {
            subRows
        }
        val placedOnPage = mutableListOf<HomeItem>()
        page.items.forEach { item ->
            val cSpan = item.colSpan.coerceIn(1, subCols)
            val rSpan = item.rowSpan.coerceIn(1, pageSubRows)
            val slot = findFreeCellInList(
                items = placedOnPage,
                subColumns = subCols,
                subRows = pageSubRows,
                colSpan = cSpan,
                rowSpan = rSpan,
                preferred = GridCell(item.col, item.row)
            )
            if (slot != null) {
                placedOnPage.add(withPosition(item, slot))
            } else {
                overflowItems.add(withPosition(item, GridRect(0, 0, cSpan, rSpan)))
            }
        }
        page.copy(items = placedOnPage)
    }

    var result = current.copy(settings = nextSettings, pages = reflowedPages)
    overflowItems.forEach { item ->
        result = placeOverflowItemWithoutDuplicate(result, item)
    }
    return result
}

private fun pageContainsDuplicateOf(page: HomePage, candidate: HomeItem): Boolean = when (candidate) {
    is HomeItem.AppShortcut -> page.items.any { it is HomeItem.AppShortcut && it.appKey == candidate.appKey }
    is HomeItem.FolderRef -> page.items.any { it is HomeItem.FolderRef && it.folderId == candidate.folderId }
    is HomeItem.PinnedShortcutRef -> page.items.any { it is HomeItem.PinnedShortcutRef && it.shortcutId == candidate.shortcutId }
    is HomeItem.ContactRef -> page.items.any { it is HomeItem.ContactRef && it.lookupKey == candidate.lookupKey }
    else -> false
}

private fun placeOverflowItemWithoutDuplicate(
    current: LauncherState,
    item: HomeItem
): LauncherState {
    val subCols = current.subColumns
    val safeCSpan = item.colSpan.coerceIn(1, subCols)
    val pageOrder = if (current.pages.isEmpty()) {
        emptyList()
    } else {
        listOf(current.pages.lastIndex) + (0 until current.pages.lastIndex)
    }

    for (pageIdx in pageOrder) {
        val candidatePage = current.pages[pageIdx]
        if (pageContainsDuplicateOf(candidatePage, item)) continue
        val candidateSubRows = current.pageMaxSubRows(candidatePage)
        val candidateRSpan = item.rowSpan.coerceIn(1, candidateSubRows)
        val slot = findFreeCellInList(
            items = candidatePage.items,
            subColumns = subCols,
            subRows = candidateSubRows,
            colSpan = safeCSpan,
            rowSpan = candidateRSpan,
            preferred = null
        )
        if (slot != null) {
            val placed = withPosition(item, slot)
            val nextPages = current.pages.mapIndexed { idx, p ->
                if (idx == pageIdx) p.copy(items = p.items + placed) else p
            }
            return current.copy(pages = nextPages)
        }
    }

    if (current.pages.size < HomeGridConfig.MAX_PAGES) {
        val newPageRSpan = item.rowSpan.coerceIn(1, current.subRows)
        val placed = withPosition(item, GridRect(0, 0, safeCSpan, newPageRSpan))
        val newPage = HomePage(id = UUID.randomUUID().toString(), items = listOf(placed))
        return current.copy(pages = current.pages + newPage)
    }

    val expandedSubRows = maxOf(current.subRows, HomeGridConfig.MAX_SCROLLABLE_SUB_ROWS)
    val expandedRSpan = item.rowSpan.coerceIn(1, expandedSubRows)
    for (pageIdx in pageOrder) {
        val candidatePage = current.pages[pageIdx]
        if (pageContainsDuplicateOf(candidatePage, item)) continue
        val slot = findFreeCellInList(
            items = candidatePage.items,
            subColumns = subCols,
            subRows = expandedSubRows,
            colSpan = safeCSpan,
            rowSpan = expandedRSpan,
            preferred = null
        )
        if (slot != null) {
            val placed = withPosition(item, slot)
            val nextPages = current.pages.mapIndexed { idx, p ->
                if (idx == pageIdx) p.copy(items = p.items + placed, verticalScrollEnabled = true) else p
            }
            return current.copy(pages = nextPages)
        }
    }
    return current
}

internal fun reflowPageVerticalScrollDisabled(
    current: LauncherState,
    pageIndex: Int
): LauncherState {
    val page = current.pages.getOrNull(pageIndex) ?: return current
    val subCols = current.subColumns
    val subRows = current.subRows
    val kept = mutableListOf<HomeItem>()
    val overflow = mutableListOf<HomeItem>()
    val (inBounds, outOfBounds) = page.items.partition {
        it.row + it.rowSpan <= subRows && it.col + it.colSpan <= subCols
    }
    kept.addAll(inBounds)
    outOfBounds.forEach { item ->
        val cSpan = item.colSpan.coerceIn(1, subCols)
        val rSpan = item.rowSpan.coerceIn(1, subRows)
        val slot = findFreeCellInList(
            items = kept,
            subColumns = subCols,
            subRows = subRows,
            colSpan = cSpan,
            rowSpan = rSpan,
            preferred = GridCell(item.col, item.row.coerceAtMost(subRows - rSpan))
        )
        if (slot != null) {
            kept.add(withPosition(item, slot))
        } else {
            overflow.add(withPosition(item, GridRect(0, 0, cSpan, rSpan)))
        }
    }
    val nextPages = current.pages.mapIndexed { idx, p ->
        if (idx == pageIndex) p.copy(items = kept, verticalScrollEnabled = false) else p
    }
    var result = current.copy(pages = nextPages)
    overflow.forEach { item ->
        result = placeOverflowItemWithoutDuplicate(result, item)
    }
    return result
}
