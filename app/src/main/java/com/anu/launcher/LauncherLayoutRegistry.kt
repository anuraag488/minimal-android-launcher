package com.anu.launcher

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.anu.launcher.model.DragOrigin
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
    val pageScrollOffsetProviders = HashMap<Int, () -> Float>()
    var displayDensity: Float = 1f

    fun resolvePageWidthDp(pageIndex: Int): Float {
        val grid = pageGridBounds[pageIndex] ?: pageGridBounds[-1] ?: return 360f
        return (grid.width / displayDensity.coerceAtLeast(0.5f)).coerceAtLeast(180f)
    }

    fun resolveViewportHeightDp(pageIndex: Int): Float {
        val grid = pageGridBounds[pageIndex] ?: pageGridBounds[-1] ?: return 720f
        return (grid.height / displayDensity.coerceAtLeast(0.5f)).coerceAtLeast(240f)
    }

    fun getPageScrollY(pageIndex: Int): Float =
        pageScrollOffsetProviders[pageIndex]?.invoke() ?: 0f
    val pageScrollControllers = HashMap<String, Pair<() -> Boolean, () -> Unit>>()
    val widgetScrollControllers = HashMap<String, Pair<() -> Boolean, () -> Unit>>()
    val embeddedDrawerBackHandlers = HashMap<String, Pair<() -> Boolean, () -> Unit>>()
    var fullDrawerScrollController: Pair<() -> Boolean, () -> Unit>? = null
    var fullDrawerSearchOverlayCloser: Pair<() -> Boolean, () -> Unit>? = null
    val drawerTileBounds = HashMap<String, Rect>()
    val widgetFolderBounds = HashMap<String, Pair<String, Rect>>()
    var hoveredFolderDropId by mutableStateOf<String?>(null)
    var dragLayoutVersion by mutableIntStateOf(0)
        private set
    val topPagePillBounds = HashMap<String, Rect>()

    fun bumpDragLayoutVersion() {
        dragLayoutVersion++
    }
    var topActionRowBottomY: Float = 0f
    var fullDrawerTopY: Float = 0f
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
        val d = displayDensity.coerceAtLeast(0.5f)
        val ff = item.resolvedFreeform(state.subColumns, state.subRows)
        val scrollY = if (item.pinMode.isPinned) 0f else getPageScrollY(pageIndex)
        val left = grid.left + ff.xFrac * grid.width
        val top = grid.top + ff.yDp * d - scrollY
        val wPx = (ff.wFrac * grid.width).coerceAtLeast(1f)
        val hPx = (ff.hDp * d).coerceAtLeast(1f)
        return Rect(
            left = left,
            top = top,
            right = left + wPx,
            bottom = top + hPx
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
        val homeOrigin = payload.origin as? DragOrigin.Home
        if (homeOrigin != null) {
            return state?.let { resolveHomeItemBoundsById(it, homeOrigin.pageIndex, homeOrigin.itemId) }
                ?: touchFallback
        }
        return when (payload) {
            is DragPayload.DrawerFolder -> closestDrawerRect(
                listOf(
                    drawerTileBounds["hidden_folder:${payload.folderId}"],
                    drawerTileBounds["folder:${payload.folderId}"],
                    drawerTileBounds["frequent_folder:${payload.folderId}"]
                ),
                touchPos
            ) ?: touchFallback
            is DragPayload.DrawerApp -> closestDrawerRect(
                listOf(
                    drawerTileBounds["pinned_app:${payload.appKey}"],
                    drawerTileBounds["new_app:${payload.appKey}"],
                    drawerTileBounds["notified_app:${payload.appKey}"],
                    drawerTileBounds["frequent_app:${payload.appKey}"],
                    drawerTileBounds["app:${payload.appKey}"]
                ),
                touchPos
            ) ?: touchFallback
            is DragPayload.DrawerShortcut -> closestDrawerRect(
                listOf(
                    drawerTileBounds["pinned_sc:${payload.shortcutId}"],
                    drawerTileBounds["frequent_sc:${payload.shortcutId}"],
                    drawerTileBounds["shortcut:${payload.shortcutId}"]
                ),
                touchPos
            ) ?: touchFallback
            is DragPayload.DrawerContact -> closestDrawerRect(
                listOf(
                    drawerTileBounds["pinned_contact:${payload.lookupKey}"],
                    drawerTileBounds["frequent_contact:${payload.lookupKey}"],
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
        return resolveHomeItemBounds(state, pageIndex, ref)
    }
}


