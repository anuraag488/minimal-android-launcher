package com.anu.launcher.data

import com.anu.launcher.model.GridCell
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HomePage
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.LauncherState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherStateGridEngineTest {

    @Test
    fun gridRectOverlapAndBoundsChecksWork() {
        val a = GridRect(0, 0, 2, 2)
        val adjacent = GridRect(2, 0, 2, 2)
        val overlapping = GridRect(1, 1, 2, 2)

        assertFalse(a.overlaps(adjacent))
        assertTrue(a.overlaps(overlapping))
        assertTrue(a.isWithinGrid(subColumns = 8, subRows = 12))
        assertFalse(GridRect(7, 0, 2, 2).isWithinGrid(subColumns = 8, subRows = 12))
    }

    @Test
    fun findFreeCellPrefersFullCellAlignedSlot() {
        val occupied = listOf(
            HomeItem.AppShortcut(id = "1", appKey = "pkg.a/Main", col = 0, row = 0)
        )
        val slot = findFreeCellInList(
            items = occupied,
            subColumns = 8,
            subRows = 8,
            colSpan = HomeGridConfig.SUBGRID_SCALE,
            rowSpan = HomeGridConfig.SUBGRID_SCALE
        )
        assertEquals(GridRect(2, 0, 2, 2), slot)
    }

    @Test
    fun placeItemWithOverflowPageCreatesNewPageOnlyWhenAllPagesFull() {
        val iconSpan = HomeGridConfig.SUBGRID_SCALE
        val fullPageItems = buildList {
            var id = 0
            for (r in 0 until 8 step iconSpan) {
                for (c in 0 until 6 step iconSpan) {
                    add(HomeItem.AppShortcut(id = "i${id++}", appKey = "pkg.$id/A", col = c, row = r))
                }
            }
        }
        val state = LauncherState(
            settings = LauncherSettings(homeColumns = 3, homeRows = 4),
            pages = listOf(HomePage(id = "p0", items = fullPageItems))
        )

        val next = placeItemWithOverflowPage(
            current = state,
            targetPageIndex = 0,
            colSpan = iconSpan,
            rowSpan = iconSpan
        ) { rect ->
            HomeItem.AppShortcut(id = "new_item", appKey = "pkg.new/A", col = rect.col, row = rect.row)
        }

        assertEquals(2, next.pages.size)
        assertEquals(1, next.pages[1].items.size)
        assertEquals("new_item", next.pages[1].items.first().id)
    }

    @Test
    fun resolveClosestValidResizeRectStopsBeforeObstacle() {
        val widget = HomeItem.Widget(id = "w1", appWidgetId = 10, col = 0, row = 0, colSpan = 4, rowSpan = 2)
        val blocker = HomeItem.AppShortcut(id = "a1", appKey = "pkg.b/A", col = 6, row = 0)

        val resolved = resolveClosestValidResizeRect(
            existingRect = widget.gridRect(),
            desiredRect = GridRect(0, 0, 8, 2),
            items = listOf(widget, blocker),
            subColumns = 8,
            subRows = 8,
            ignoreItemId = widget.id
        )

        assertEquals(GridRect(0, 0, 6, 2), resolved)
        assertFalse(resolved.overlaps(blocker.gridRect()))
    }

    @Test
    fun reflowHomeGridSizePreservesAllItemsWithoutOverlap() {
        val items = listOf(
            HomeItem.AppShortcut(id = "a1", appKey = "pkg.1/A", col = 0, row = 0),
            HomeItem.AppShortcut(id = "a2", appKey = "pkg.2/A", col = 8, row = 10),
            HomeItem.AppShortcut(id = "a3", appKey = "pkg.3/A", col = 6, row = 8)
        )
        val state = LauncherState(
            settings = LauncherSettings(homeColumns = 5, homeRows = 6),
            pages = listOf(HomePage(id = "p0", items = items))
        )

        val reflowed = reflowHomeGridSize(state, clampedCols = 3, clampedRows = 4)
        val allPlaced = reflowed.pages.flatMap { it.items }

        assertEquals(3, allPlaced.size)
        assertEquals(3, reflowed.settings.homeColumns)
        assertEquals(4, reflowed.settings.homeRows)
        reflowed.pages.forEach { page ->
            val subCols = reflowed.subColumns
            val subRows = reflowed.pageMaxSubRows(page)
            page.items.forEachIndexed { idx, first ->
                assertTrue(first.gridRect().isWithinGrid(subCols, subRows))
                for (j in (idx + 1) until page.items.size) {
                    assertFalse(first.gridRect().overlaps(page.items[j].gridRect()))
                }
            }
        }
    }

    @Test
    fun reflowPageVerticalScrollDisabledMovesOffscreenItemsIntoBounds() {
        val state = LauncherState(
            settings = LauncherSettings(homeColumns = 4, homeRows = 4),
            pages = listOf(
                HomePage(
                    id = "p0",
                    verticalScrollEnabled = true,
                    items = listOf(
                        HomeItem.AppShortcut(id = "top", appKey = "pkg.1/A", col = 0, row = 0),
                        HomeItem.AppShortcut(id = "far_below", appKey = "pkg.2/A", col = 0, row = 14)
                    )
                )
            )
        )

        val next = reflowPageVerticalScrollDisabled(state, pageIndex = 0)
        val page = next.pages.first()
        assertFalse(page.verticalScrollEnabled)
        assertEquals(2, next.pages.flatMap { it.items }.size)
        val moved = next.pages.flatMap { it.items }.firstOrNull { it.id == "far_below" }
        assertNotNull(moved)
        assertTrue(moved!!.gridRect().isWithinGrid(next.subColumns, next.subRows))
    }
}
