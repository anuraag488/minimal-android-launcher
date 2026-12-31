package com.anu.launcher.data

import com.anu.launcher.model.FreeformBounds
import com.anu.launcher.model.FreeformConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HomePage
import com.anu.launcher.model.LauncherState

internal fun safePageIndex(current: LauncherState, requested: Int): Int {
    return requested.coerceIn(0, (current.pages.size - 1).coerceAtLeast(0))
}

internal fun pageContainsDuplicateOf(page: HomePage, item: HomeItem): Boolean = when (item) {
    is HomeItem.AppShortcut -> page.items.any { it is HomeItem.AppShortcut && it.appKey == item.appKey }
    is HomeItem.PinnedShortcutRef -> page.items.any { it is HomeItem.PinnedShortcutRef && it.shortcutId == item.shortcutId }
    is HomeItem.ContactRef -> page.items.any { it is HomeItem.ContactRef && it.lookupKey == item.lookupKey }
    is HomeItem.FolderRef -> page.items.any { it is HomeItem.FolderRef && it.folderId == item.folderId }
    else -> false
}

/**
 * Freeform item placement on the target page.
 * Scans top-down for the first non-overlapping spot in freeform coordinates, and falls back to
 * a subtle cascade offset on the same page so adding items never unexpectedly spawns extra pages.
 */
internal fun placeFreeformItem(
    current: LauncherState,
    targetPageIndex: Int,
    desiredWFrac: Float = FreeformConfig.DEFAULT_ICON_W_FRAC,
    desiredHDp: Float = FreeformConfig.DEFAULT_ICON_H_DP,
    preferredBounds: FreeformBounds? = null,
    builder: (FreeformBounds) -> HomeItem
): LauncherState {
    val idxSafe = safePageIndex(current, targetPageIndex)
    val targetPage = current.pages[idxSafe]
    val maxBottomDp = if (targetPage.verticalScrollEnabled) {
        FreeformConfig.MAX_CANVAS_HEIGHT_DP
    } else {
        FreeformConfig.DEFAULT_REFERENCE_VIEWPORT_HEIGHT_DP
    }
    val chosenBounds = findFreeFreeformBounds(
        items = targetPage.items,
        desiredWFrac = preferredBounds?.wFrac ?: desiredWFrac,
        desiredHDp = preferredBounds?.hDp ?: desiredHDp,
        maxBottomDp = maxBottomDp,
        preferredXFrac = preferredBounds?.xFrac,
        preferredYDp = preferredBounds?.yDp
    )
    val built = builder(chosenBounds)
    val placed = withFreeformBounds(item = built, bounds = chosenBounds)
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
    val clampedItems = page.items.map { item ->
        val clampedBounds = item.freeform.sanitized(
            minWFrac = item.minFreeformWFrac(),
            minHDp = item.minFreeformHDp(),
            maxBottomDp = FreeformConfig.DEFAULT_REFERENCE_VIEWPORT_HEIGHT_DP
        )
        withFreeformBounds(item = item, bounds = clampedBounds)
    }
    val nextPages = current.pages.mapIndexed { idx, p ->
        if (idx == pageIndex) p.copy(items = clampedItems, verticalScrollEnabled = false) else p
    }
    return current.copy(pages = nextPages)
}
