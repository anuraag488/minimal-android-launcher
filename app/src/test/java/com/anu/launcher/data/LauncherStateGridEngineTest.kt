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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherStateGridEngineTest {

    @Test
    fun canPlaceChecksBoundsOverlapsAndIgnoreId() {
        val existing = listOf(
            HomeItem.AppShortcut(id = "a1", appKey = "pkg/a", col = 0, row = 0)
        )
        assertFalse(canPlaceInList(existing, GridRect(0, 0, 2, 2), subColumns = 8, subRows = 10))
        assertTrue(canPlaceInList(existing, GridRect(0, 0, 2, 2), subColumns = 8, subRows = 10, ignoreItemId = "a1"))
        assertTrue(canPlaceInList(existing, GridRect(2, 0, 2, 2), subColumns = 8, subRows = 10))
        assertFalse(canPlaceInList(existing, GridRect(7, 0, 2, 2), subColumns = 8, subRows = 10))
    }

    @Test
    fun findFreeCellPrefersWholeCellsAndFallsBackToSubGrid() {
        val items = listOf(
            HomeItem.AppShortcut(id = "a1", appKey = "pkg/a", col = 0, row = 0)
        )
        val slot = findFreeCellInList(
            items = items,
            subColumns = 4,
            subRows = 4,
            colSpan = 2,
            rowSpan = 2,
            preferred = GridCell(0, 0)
        )
        assertNotNull(slot)
        assertEquals(0, slot!!.col % HomeGridConfig.SUBGRID_SCALE)
        assertEquals(0, slot.row % HomeGridConfig.SUBGRID_SCALE)
        assertFalse(slot.overlaps(GridRect(0, 0, 2, 2)))

        // Fill a 2x2 sub-column grid completely -> null
        val full = findFreeCellInList(
            items = items,
            subColumns = 2,
            subRows = 2,
            colSpan = 2,
            rowSpan = 2
        )
        assertNull(full)
    }

    @Test
    fun resolveClosestValidResizeStopsFlushAgainstObstacle() {
        val widget = HomeItem.NotificationCard(id = "w1", col = 0, row = 0, colSpan = 4, rowSpan = 4)
        val blocker = HomeItem.AppShortcut(id = "b1", appKey = "pkg/b", col = 6, row = 0)
        val resolved = resolveClosestValidResizeRect(
            existingRect = widget.gridRect(),
            desiredRect = GridRect(0, 0, 8, 4),
            items = listOf(widget, blocker),
            subColumns = 8,
            subRows = 10,
            ignoreItemId = "w1"
        )
        assertEquals(GridRect(0, 0, 6, 4), resolved)
    }

    @Test
    fun placeItemWithOverflowCreatesNewPageWhenFull() {
        val settings = LauncherSettings(homeColumns = 2, homeRows = 2)
        val fullPageItems = listOf(
            HomeItem.AppShortcut(id = "i1", appKey = "p/1", col = 0, row = 0),
            HomeItem.AppShortcut(id = "i2", appKey = "p/2", col = 2, row = 0),
            HomeItem.AppShortcut(id = "i3", appKey = "p/3", col = 0, row = 2),
            HomeItem.AppShortcut(id = "i4", appKey = "p/4", col = 2, row = 2)
        )
        val state = LauncherState(
            pages = listOf(HomePage(id = "p0", items = fullPageItems)),
            settings = settings
        )
        val next = placeItemWithOverflowPage(
            current = state,
            targetPageIndex = 0,
            colSpan = 2,
            rowSpan = 2
        ) { rect ->
            HomeItem.AppShortcut(id = "i5", appKey = "p/5", col = rect.col, row = rect.row)
        }
        assertEquals(2, next.pages.size)
        assertEquals(1, next.pages[1].items.size)
        assertEquals("i5", next.pages[1].items.first().id)
    }

    @Test
    fun reflowHomeGridSizeKeepsAllItemsNonOverlapping() {
        val items = (0 until 12).map { i ->
            val col = (i % 4) * 2
            val row = (i / 4) * 2
            HomeItem.AppShortcut(id = "app_$i", appKey = "pkg/a$i", col = col, row = row)
        }
        val state = LauncherState(
            pages = listOf(HomePage(id = "p0", items = items)),
            settings = LauncherSettings(homeColumns = 4, homeRows = 4)
        )
        val shrunk = reflowHomeGridSize(state, clampedCols = 3, clampedRows = 3)
        val totalPlaced = shrunk.pages.sumOf { it.items.size }
        assertEquals(12, totalPlaced)
        shrunk.pages.forEach { page ->
            for (i in page.items.indices) {
                val r1 = page.items[i].gridRect()
                assertTrue(r1.isWithinGrid(shrunk.subColumns, shrunk.subRows))
                for (j in (i + 1) until page.items.size) {
                    assertFalse(r1.overlaps(page.items[j].gridRect()))
                }
            }
        }
    }

    @Test
    fun reflowPageVerticalScrollDisabledMovesOverflowItemsOffPage() {
        val state = LauncherState(
            pages = listOf(
                HomePage(
                    id = "p0",
                    verticalScrollEnabled = true,
                    items = listOf(
                        HomeItem.AppShortcut(id = "top", appKey = "pkg/top", col = 0, row = 0),
                        HomeItem.AppShortcut(id = "deep", appKey = "pkg/deep", col = 0, row = 16)
                    )
                )
            ),
            settings = LauncherSettings(homeColumns = 4, homeRows = 4)
        )
        val result = reflowPageVerticalScrollDisabled(state, pageIndex = 0)
        assertFalse(result.pages[0].verticalScrollEnabled)
        val allIds = result.pages.flatMap { p -> p.items.map { it.id } }.toSet()
        assertEquals(setOf("top", "deep"), allIds)
        result.pages[0].items.forEach { item ->
            assertTrue(item.gridRect().isWithinGrid(result.subColumns, result.subRows))
        }
    }
}
