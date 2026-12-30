package com.anu.launcher.data

import com.anu.launcher.model.FreeformConfig
import com.anu.launcher.model.GridCell
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HomePage
import com.anu.launcher.model.LauncherState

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
    for (r in 0..(subRows - rSpan)) {
        for (c in 0..(subColumns - cSpan)) {
            val rect = GridRect(c, r, cSpan, rSpan)
            if (canPlaceInList(items, rect, subColumns, subRows, ignoreItemId)) return rect
        }
    }
    return null
}

internal fun pageContainsDuplicateOf(page: HomePage, item: HomeItem): Boolean = when (item) {
    is HomeItem.AppShortcut -> page.items.any { it is HomeItem.AppShortcut && it.appKey == item.appKey }
    is HomeItem.PinnedShortcutRef -> page.items.any { it is HomeItem.PinnedShortcutRef && it.shortcutId == item.shortcutId }
    is HomeItem.ContactRef -> page.items.any { it is HomeItem.ContactRef && it.lookupKey == item.lookupKey }
    is HomeItem.FolderRef -> page.items.any { it is HomeItem.FolderRef && it.folderId == item.folderId }
    else -> false
}

internal fun withPosition(item: HomeItem, rect: GridRect): HomeItem = when (item) {
    is HomeItem.AppShortcut -> item.copy(col = rect.col, row = rect.row, freeform = null)
    is HomeItem.FolderRef -> item.copy(
        col = rect.col,
        row = rect.row,
        colSpan = rect.colSpan,
        rowSpan = rect.rowSpan,
        freeform = null
    )
    is HomeItem.Widget -> item.copy(
        col = rect.col,
        row = rect.row,
        colSpan = rect.colSpan,
        rowSpan = rect.rowSpan,
        freeform = null
    )
    is HomeItem.BuiltinWidget -> item.copy(
        col = rect.col,
        row = rect.row,
        colSpan = rect.colSpan,
        rowSpan = rect.rowSpan,
        freeform = null
    )
    is HomeItem.PinnedShortcutRef -> item.copy(col = rect.col, row = rect.row, freeform = null)
    is HomeItem.ContactRef -> item.copy(col = rect.col, row = rect.row, freeform = null)
}

/**
 * Total Launcher-style freeform item placement on the target page.
 * Scans top-down for the first non-overlapping spot in freeform coordinates, and falls back to
 * a subtle cascade offset on the same page so adding items never unexpectedly spawns extra pages.
 */
internal fun placeItemWithOverflowPage(
    current: LauncherState,
    targetPageIndex: Int,
    colSpan: Int,
    rowSpan: Int,
    preferred: GridCell? = null,
    builder: (GridRect) -> HomeItem
): LauncherState {
    val subCols = current.subColumns.coerceAtLeast(1)
    val subRows = current.subRows.coerceAtLeast(1)
    val idxSafe = safePageIndex(current, targetPageIndex)
    val targetPage = current.pages[idxSafe]
    val maxSubRows = current.pageMaxSubRows(targetPage)
    val safeCSpan = colSpan.coerceIn(1, subCols)
    val safeRSpan = rowSpan.coerceIn(1, maxSubRows)

    val defaultRect = GridRect(
        col = preferred?.col?.coerceIn(0, (subCols - safeCSpan).coerceAtLeast(0)) ?: 0,
        row = preferred?.row?.coerceIn(0, (maxSubRows - safeRSpan).coerceAtLeast(0)) ?: 0,
        colSpan = safeCSpan,
        rowSpan = safeRSpan
    )
    val defaultBounds = FreeformConfig.fromGridRect(
        rect = defaultRect,
        subColumns = subCols,
        subRows = subRows
    )
    val maxBottomDp = if (targetPage.verticalScrollEnabled) {
        FreeformConfig.MAX_CANVAS_HEIGHT_DP
    } else {
        FreeformConfig.DEFAULT_REFERENCE_VIEWPORT_HEIGHT_DP
    }
    val chosenBounds = findFreeFreeformBounds(
        items = targetPage.items,
        desiredWFrac = defaultBounds.wFrac,
        desiredHDp = defaultBounds.hDp,
        subColumns = subCols,
        subRows = subRows,
        maxBottomDp = maxBottomDp,
        preferredXFrac = if (preferred != null) defaultBounds.xFrac else null,
        preferredYDp = if (preferred != null) defaultBounds.yDp else null
    )
    val legacyRect = FreeformConfig.toLegacyGridRect(
        bounds = chosenBounds,
        subColumns = subCols,
        subRows = subRows,
        maxSubRows = maxSubRows
    )
    val built = builder(legacyRect)
    val placed = withFreeformBounds(
        item = built,
        bounds = chosenBounds,
        subColumns = subCols,
        subRows = subRows,
        maxSubRows = maxSubRows
    )
    val nextPages = current.pages.mapIndexed { idx, page ->
        if (idx == idxSafe) page.copy(items = page.items + placed) else page
    }
    return current.copy(pages = nextPages)
}

/**
 * When vertical scroll is turned off on a page, clamp every item's freeform bounds cleanly
 * inside the single viewport height instead of discarding freeform positions.
 */
internal fun reflowPageVerticalScrollDisabled(
    current: LauncherState,
    pageIndex: Int
): LauncherState {
    val page = current.pages.getOrNull(pageIndex) ?: return current
    val subCols = current.subColumns
    val subRows = current.subRows
    val clampedItems = page.items.map { item ->
        val clampedBounds = item.resolvedFreeform(subCols, subRows).sanitized(
            minWFrac = item.minFreeformWFrac(),
            minHDp = item.minFreeformHDp(),
            maxBottomDp = FreeformConfig.DEFAULT_REFERENCE_VIEWPORT_HEIGHT_DP
        )
        withFreeformBounds(
            item = item,
            bounds = clampedBounds,
            subColumns = subCols,
            subRows = subRows,
            maxSubRows = subRows
        )
    }
    val nextPages = current.pages.mapIndexed { idx, p ->
        if (idx == pageIndex) p.copy(items = clampedItems, verticalScrollEnabled = false) else p
    }
    return current.copy(pages = nextPages)
}
