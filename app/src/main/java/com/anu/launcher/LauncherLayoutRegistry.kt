package com.anu.launcher

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.LauncherState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf

/**
 * Non-snapshot layout measurement & scroll controller registry separated from [LauncherUiState]
 * so high-frequency bounds updates and scroll registrations never pollute Compose stability.
 */
internal class LauncherLayoutRegistry {
    val pageGridBounds = HashMap<Int, Rect>()
    val pageScrollOffsetsPx = HashMap<Int, Float>()
    val pageScrollOffsetProviders = HashMap<Int, () -> Float>()

    fun getPageScrollY(pageIndex: Int): Float =
        pageScrollOffsetProviders[pageIndex]?.invoke() ?: pageScrollOffsetsPx[pageIndex] ?: 0f
    val pageScrollControllers = HashMap<String, Pair<() -> Boolean, () -> Unit>>()
    val drawerWidgetScrollControllers = HashMap<String, Pair<() -> Boolean, () -> Unit>>()
    val drawerWidgetSearchOverlayClosers = HashMap<String, Pair<() -> Boolean, () -> Unit>>()
    val smartHubScrollControllers = HashMap<String, Pair<() -> Boolean, () -> Unit>>()
    var fullDrawerScrollController: Pair<() -> Boolean, () -> Unit>? = null
    var fullDrawerSearchOverlayCloser: Pair<() -> Boolean, () -> Unit>? = null
    val homeTileBounds = HashMap<String, Rect>()
    val drawerTileBounds = HashMap<String, Rect>()
    val smartHubFolderBounds = HashMap<String, Pair<String, Rect>>()
    var hoveredFolderDropId by mutableStateOf<String?>(null)
    var dragLayoutVersion by mutableIntStateOf(0)
        private set
    val topPagePillBounds = HashMap<String, Rect>()

    fun bumpDragLayoutVersion() {
        dragLayoutVersion++
    }
    var topActionRowBottomY: Float = 0f
    var fullDrawerTopY: Float = 0f
    var embeddedDrawerTopY: Float = 0f
    var lastTouchRootPos: Offset? = null

    private fun closestDrawerRect(candidates: List<Rect?>, touchPos: Offset?): Rect? {
        val valid = candidates.filterNotNull()
        if (valid.isEmpty()) return null
        if (touchPos == null || valid.size == 1) return valid.first()
        return valid.minByOrNull { r ->
            val dx = r.center.x - touchPos.x
            val dy = r.center.y - touchPos.y
            dx * dx + dy * dy
        }
    }

    fun resolveHomeItemBounds(
        state: LauncherState,
        pageIndex: Int,
        item: HomeItem
    ): Rect? {
        val grid = pageGridBounds[pageIndex] ?: pageGridBounds[-1] ?: return null
        if (grid.width < 1f || grid.height < 1f) return null
        val subCols = state.subColumns.coerceAtLeast(1)
        val subRows = state.subRows.coerceAtLeast(1)
        val subCellW = grid.width / subCols
        val subCellH = grid.height / subRows
        val scrollY = getPageScrollY(pageIndex)
        val left = grid.left + item.col * subCellW
        val top = grid.top + item.row * subCellH - scrollY
        return Rect(
            left = left,
            top = top,
            right = left + item.colSpan * subCellW,
            bottom = top + item.rowSpan * subCellH
        )
    }

    fun resolveHomeItemBoundsById(
        state: LauncherState,
        pageIndex: Int,
        itemId: String
    ): Rect? {
        val item = state.pages.getOrNull(pageIndex)?.items?.firstOrNull { it.id == itemId }
            ?: return null
        return resolveHomeItemBounds(state, pageIndex, item)
    }

    fun resolveAnchorRect(
        payload: DragPayload,
        touchPos: Offset? = null,
        state: LauncherState? = null
    ): Rect? {
        val touchFallback = touchPos?.let { Rect(it.x - 42f, it.y - 42f, it.x + 42f, it.y + 42f) }
        return when (payload) {
            is DragPayload.HomeApp ->
                homeTileBounds["${payload.sourcePageIndex}:${payload.itemId}"]
                    ?: state?.let { resolveHomeItemBoundsById(it, payload.sourcePageIndex, payload.itemId) }
                    ?: touchFallback
            is DragPayload.HomeFolder ->
                homeTileBounds["${payload.sourcePageIndex}:${payload.itemId}"]
                    ?: state?.let { resolveHomeItemBoundsById(it, payload.sourcePageIndex, payload.itemId) }
                    ?: touchFallback
            is DragPayload.HomePinnedShortcut ->
                homeTileBounds["${payload.sourcePageIndex}:${payload.itemId}"]
                    ?: state?.let { resolveHomeItemBoundsById(it, payload.sourcePageIndex, payload.itemId) }
                    ?: touchFallback
            is DragPayload.HomeContact ->
                homeTileBounds["${payload.sourcePageIndex}:${payload.itemId}"]
                    ?: state?.let { resolveHomeItemBoundsById(it, payload.sourcePageIndex, payload.itemId) }
                    ?: touchFallback
            is DragPayload.DrawerFolder -> closestDrawerRect(
                listOf(
                    drawerTileBounds["hidden_folder:${payload.folderId}"],
                    drawerTileBounds["folder:${payload.folderId}"],
                    drawerTileBounds["recent_folder:${payload.folderId}"]
                ),
                touchPos
            ) ?: touchFallback
            is DragPayload.DrawerApp -> closestDrawerRect(
                listOf(
                    drawerTileBounds["pinned_app:${payload.appKey}"],
                    drawerTileBounds["new_app:${payload.appKey}"],
                    drawerTileBounds["notified_app:${payload.appKey}"],
                    drawerTileBounds["most_used_app:${payload.appKey}"],
                    drawerTileBounds["recent_app:${payload.appKey}"],
                    drawerTileBounds["app:${payload.appKey}"]
                ),
                touchPos
            ) ?: touchFallback
            is DragPayload.DrawerShortcut -> closestDrawerRect(
                listOf(
                    drawerTileBounds["pinned_sc:${payload.shortcutId}"],
                    drawerTileBounds["most_used_sc:${payload.shortcutId}"],
                    drawerTileBounds["recent_sc:${payload.shortcutId}"],
                    drawerTileBounds["shortcut:${payload.shortcutId}"]
                ),
                touchPos
            ) ?: touchFallback
            is DragPayload.DrawerContact -> closestDrawerRect(
                listOf(
                    drawerTileBounds["pinned_contact:${payload.lookupKey}"],
                    drawerTileBounds["most_used_contact:${payload.lookupKey}"],
                    drawerTileBounds["recent_contact:${payload.lookupKey}"],
                    drawerTileBounds["contact:${payload.lookupKey}"]
                ),
                touchPos
            ) ?: touchFallback
            is DragPayload.FolderApp,
            is DragPayload.FolderShortcut,
            is DragPayload.FolderContact,
            is DragPayload.FolderSubfolder -> touchFallback
            else -> touchFallback
        }
    }

    fun resolveHomeFolderRect(state: LauncherState, pageIndex: Int, folderId: String): Rect? {
        val ref = state.pages.getOrNull(pageIndex)?.items
            ?.firstOrNull { it is HomeItem.FolderRef && it.folderId == folderId }
            ?: return null
        return homeTileBounds["$pageIndex:${ref.id}"] ?: resolveHomeItemBounds(state, pageIndex, ref)
    }
}
