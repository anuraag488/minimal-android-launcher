package com.anu.launcher.data

import com.anu.launcher.model.FreeformBounds
import com.anu.launcher.model.FreeformConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HomeItemPinMode
import com.anu.launcher.model.LauncherState

/**
 * Total Launcher-style freeform placement, resize, auto-packing, and precision nudge operations
 * for all [HomeItem] subtypes (widgets, built-in widgets, folders, apps, shortcuts, and contacts).
 */

internal fun withFreeformBounds(
    item: HomeItem,
    bounds: FreeformBounds,
    subColumns: Int,
    subRows: Int,
    maxSubRows: Int,
    referenceViewportHeightDp: Float = FreeformConfig.DEFAULT_REFERENCE_VIEWPORT_HEIGHT_DP
): HomeItem {
    val clean = bounds.sanitized(
        minWFrac = item.minFreeformWFrac(),
        minHDp = item.minFreeformHDp()
    )
    val legacy = FreeformConfig.toLegacyGridRect(
        bounds = clean,
        subColumns = subColumns,
        subRows = subRows,
        maxSubRows = maxSubRows,
        referenceViewportHeightDp = referenceViewportHeightDp
    )
    return when (item) {
        is HomeItem.AppShortcut -> item.copy(col = legacy.col, row = legacy.row, freeform = clean)
        is HomeItem.PinnedShortcutRef -> item.copy(col = legacy.col, row = legacy.row, freeform = clean)
        is HomeItem.ContactRef -> item.copy(col = legacy.col, row = legacy.row, freeform = clean)
        is HomeItem.FolderRef -> item.copy(
            col = legacy.col,
            row = legacy.row,
            colSpan = legacy.colSpan,
            rowSpan = legacy.rowSpan,
            freeform = clean
        )
        is HomeItem.Widget -> item.copy(
            col = legacy.col,
            row = legacy.row,
            colSpan = legacy.colSpan,
            rowSpan = legacy.rowSpan,
            freeform = clean
        )
        is HomeItem.BuiltinWidget -> item.copy(
            col = legacy.col,
            row = legacy.row,
            colSpan = legacy.colSpan,
            rowSpan = legacy.rowSpan,
            freeform = clean
        )
    }
}

internal fun findFreeFreeformBounds(
    items: List<HomeItem>,
    desiredWFrac: Float,
    desiredHDp: Float,
    subColumns: Int,
    subRows: Int,
    maxBottomDp: Float,
    stepDp: Float = 16f,
    preferredXFrac: Float? = null,
    preferredYDp: Float? = null
): FreeformBounds {
    val safeW = desiredWFrac.coerceIn(0.10f, 1f)
    val safeH = desiredHDp.coerceIn(44f, maxBottomDp.coerceAtLeast(44f))
    val maxX = (1f - safeW).coerceAtLeast(0f)
    val maxY = (maxBottomDp - safeH).coerceAtLeast(0f)
    val existingBounds = items.map { it.resolvedFreeform(subColumns, subRows) }

    if (preferredXFrac != null && preferredYDp != null) {
        return FreeformBounds(
            xFrac = preferredXFrac.coerceIn(0f, maxX),
            yDp = preferredYDp.coerceIn(0f, maxY),
            wFrac = safeW,
            hDp = safeH
        )
    }

    val safeStepY = stepDp.coerceAtLeast(8f)
    val xSteps = if (maxX <= 0.005f) {
        listOf(0f)
    } else {
        val count = ((1f / safeW).toInt().coerceIn(1, 8)) * 2
        (0..count).map { idx -> (idx.toFloat() / count.toFloat() * maxX).coerceIn(0f, maxX) }.distinct()
    }

    var y = 0f
    while (y <= maxY + 0.5f) {
        val clampedY = y.coerceAtMost(maxY)
        for (x in xSteps) {
            val candidate = FreeformBounds(xFrac = x, yDp = clampedY, wFrac = safeW, hDp = safeH)
            if (existingBounds.none { it.overlaps(candidate) }) {
                return candidate
            }
        }
        y += safeStepY
    }

    // Total Launcher-style fallback: allow overlap with a subtle cascade offset so adding never fails
    val cascadeIdx = items.size % 6
    val cascadeX = (0.04f * cascadeIdx).coerceIn(0f, maxX)
    val cascadeY = (24f * cascadeIdx).coerceIn(0f, maxY)
    return FreeformBounds(xFrac = cascadeX, yDp = cascadeY, wFrac = safeW, hDp = safeH)
}

fun LauncherStateHolder.moveHomeItemFreeform(
    itemId: String,
    targetPageIndex: Int,
    targetBounds: FreeformBounds,
    viewportHeightDp: Float = FreeformConfig.DEFAULT_REFERENCE_VIEWPORT_HEIGHT_DP
): Boolean {
    val sourcePageIndex = state.pages.indexOfFirst { page -> page.items.any { it.id == itemId } }
    if (sourcePageIndex == -1) return false
    val item = state.pages[sourcePageIndex].items.firstOrNull { it.id == itemId } ?: return false
    val targetIdx = safePageIndex(state, targetPageIndex)
    if (sourcePageIndex != targetIdx && pageContainsDuplicateOf(state.pages[targetIdx], item)) {
        return false
    }
    val targetPage = state.pages[targetIdx]
    val maxBottomDp = if (targetPage.verticalScrollEnabled && !item.pinMode.isPinned) {
        FreeformConfig.MAX_CANVAS_HEIGHT_DP
    } else {
        viewportHeightDp.coerceAtLeast(240f)
    }
    val cleanBounds = targetBounds.sanitized(
        minWFrac = item.minFreeformWFrac(),
        minHDp = item.minFreeformHDp(),
        maxBottomDp = maxBottomDp
    )
    val movedItem = withFreeformBounds(
        item = item,
        bounds = cleanBounds,
        subColumns = state.subColumns,
        subRows = state.subRows,
        maxSubRows = if (item.pinMode.isPinned) state.subRows else state.pageMaxSubRows(targetPage),
        referenceViewportHeightDp = viewportHeightDp
    )

    update { current ->
        val safeTarget = safePageIndex(current, targetIdx)
        current.copy(
            pages = current.pages.mapIndexed { idx, page ->
                when {
                    idx == sourcePageIndex && idx == safeTarget ->
                        page.copy(items = page.items.map { if (it.id == itemId) movedItem else it })
                    idx == sourcePageIndex ->
                        page.copy(items = page.items.filterNot { it.id == itemId })
                    idx == safeTarget ->
                        page.copy(items = page.items + movedItem)
                    else -> page
                }
            }
        )
    }
    return true
}

fun LauncherStateHolder.resizeHomeItemFreeform(
    itemId: String,
    targetBounds: FreeformBounds,
    viewportHeightDp: Float = FreeformConfig.DEFAULT_REFERENCE_VIEWPORT_HEIGHT_DP
): Boolean {
    val pageIdx = state.pages.indexOfFirst { page -> page.items.any { it.id == itemId } }
    if (pageIdx == -1) return false
    val page = state.pages[pageIdx]
    val existing = page.items.firstOrNull { it.id == itemId } ?: return false
    val maxBottomDp = if (page.verticalScrollEnabled && !existing.pinMode.isPinned) {
        FreeformConfig.MAX_CANVAS_HEIGHT_DP
    } else {
        viewportHeightDp.coerceAtLeast(240f)
    }
    val cleanBounds = targetBounds.sanitized(
        minWFrac = existing.minFreeformWFrac(),
        minHDp = existing.minFreeformHDp(),
        maxBottomDp = maxBottomDp
    )
    val existingBounds = existing.resolvedFreeform(state.subColumns, state.subRows)
    if (cleanBounds == existingBounds && existing.freeform != null) return false

    val resized = withFreeformBounds(
        item = existing,
        bounds = cleanBounds,
        subColumns = state.subColumns,
        subRows = state.subRows,
        maxSubRows = if (existing.pinMode.isPinned) state.subRows else state.pageMaxSubRows(page),
        referenceViewportHeightDp = viewportHeightDp
    )
    update { current ->
        current.copy(
            pages = current.pages.mapIndexed { idx, p ->
                if (idx != pageIdx) p
                else p.copy(items = p.items.map { if (it.id == itemId) resized else it })
            }
        )
    }
    return true
}

fun LauncherStateHolder.nudgeHomeItemFreeform(
    itemId: String,
    dxDp: Float = 0f,
    dyDp: Float = 0f,
    dwDp: Float = 0f,
    dhDp: Float = 0f,
    pageWidthDp: Float,
    viewportHeightDp: Float = FreeformConfig.DEFAULT_REFERENCE_VIEWPORT_HEIGHT_DP
): Boolean {
    val pageIdx = state.pages.indexOfFirst { page -> page.items.any { it.id == itemId } }
    if (pageIdx == -1 || pageWidthDp <= 1f) return false
    val existing = state.pages[pageIdx].items.firstOrNull { it.id == itemId } ?: return false
    val cur = existing.resolvedFreeform(state.subColumns, state.subRows)
    val next = FreeformBounds(
        xFrac = cur.xFrac + (dxDp / pageWidthDp),
        yDp = cur.yDp + dyDp,
        wFrac = cur.wFrac + (dwDp / pageWidthDp),
        hDp = cur.hDp + dhDp
    )
    return resizeHomeItemFreeform(itemId, next, viewportHeightDp)
}

fun LauncherStateHolder.setFreeformSnapDp(snapDp: Int) {
    val clamped = FreeformConfig.sanitizeSnapDp(snapDp)
    updateSettings { copy(freeformSnapDp = clamped) }
}

fun LauncherStateHolder.setFreeformShowGuides(enabled: Boolean) {
    updateSettings { copy(freeformShowGuides = enabled) }
}
