package com.anu.launcher.drag

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import com.anu.launcher.model.ActiveDrag
import com.anu.launcher.model.DragOrigin
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.DraggedEntity
import com.anu.launcher.model.FreeformBounds
import com.anu.launcher.model.FreeformConfig
import com.anu.launcher.model.FreeformSnapGuides
import com.anu.launcher.model.HomeItemPinMode
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HomePage
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.SmartFolders
import kotlin.math.abs
import kotlin.math.roundToInt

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
    topPagePillBounds: Map<String, Rect> = emptyMap(),
    displayDensity: Float = 1f,
    canUninstallDraggedApp: Boolean = true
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
    hitTestTopBar(pos, payload, state, rootSize, topZoneHeightPx, topPagePillBounds, canUninstallDraggedApp)?.let { return it }

    val page = state.pages.getOrNull(currentPageIndex) ?: return null

    val workspaceScale = if (drag.isOverHomeCanvas) DRAG_WORKSPACE_SCALE else 1f

    // 3. Existing Home items (inner-55% merge apps, drop into folder)
    if (gridBounds != null && gridBounds.width >= 1f && gridBounds.height >= 1f) {
        hitTestHomePageItems(pos, payload, page, gridBounds, pageScrollY, displayDensity, workspaceScale)?.let { return it }
    }

    // 4. Visible folders inside Items / App Drawer widgets on Home
    if (!isFullDrawerOpen && payload !is DragPayload.HomeFolder && (payload !is DragPayload.HomeResizable || payload is DragPayload.HomeWidget)) {
        hitTestVisibleFolderBounds(pos, payload, state, drawerTileBounds, widgetFolderBounds, false)?.let { return it }
    }

    // 5. Total Launcher-style freeform drop ghost with magnetic edge/center snapping
    if (gridBounds != null) {
        return hitTestHomeFreeformSlot(pos, payload, state, page, gridBounds, pageScrollY, displayDensity, workspaceScale)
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
    topPagePillBounds: Map<String, Rect>,
    canUninstallDraggedApp: Boolean = true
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
        is DragOrigin.Home -> if (payload.entity is DraggedEntity.App && canUninstallDraggedApp && isRightHalf) {
            HoverTarget.TopUninstallZone
        } else {
            HoverTarget.TopRemoveZone
        }
    }
}

private fun hitTestHomePageItems(
    pos: Offset,
    payload: DragPayload,
    page: HomePage,
    gridBounds: Rect,
    pageScrollY: Float,
    displayDensity: Float = 1f,
    workspaceScale: Float = 1f
): HoverTarget? {
    val homeOrigin = payload.origin as? DragOrigin.Home
    val isEnlargedHomeFolder = homeOrigin != null && payload.entity is DraggedEntity.Folder && homeOrigin.isEnlarged
    if (payload is DragPayload.DrawerFolder || isEnlargedHomeFolder) return null
    if (payload is DragPayload.HomeResizable && payload !is DragPayload.HomeWidget) return null

    val excludedItemId = payload.homeItemIdOrNull
    val srcFolderId = payload.sourceFolderIdOrNull
    val draggedFolderId = payload.draggedFolderIdOrNull
    val d = displayDensity.coerceAtLeast(0.5f)
    val scaledD = d * workspaceScale.coerceIn(0.25f, 1f)

    val scrollYDp = (if (page.verticalScrollEnabled) pageScrollY else 0f) / d
    for (idx in page.items.lastIndex downTo 0) {
        val item = page.items[idx]
        if (item.id == excludedItemId) continue
        if (item !is HomeItem.AppShortcut && item !is HomeItem.FolderRef) continue
        val ff = item.freeform
        val itemScrollDp = if (item.pinMode.isPinned) 0f else scrollYDp
        val left = gridBounds.left + ff.xFrac * gridBounds.width
        val top = gridBounds.top + (ff.yDp - itemScrollDp) * scaledD
        val rect = Rect(left, top, left + ff.wFrac * gridBounds.width, top + ff.hDp * scaledD)
        if (!rect.contains(pos)) continue

        when (item) {
            is HomeItem.AppShortcut -> {
                // Freeform inner-core (center 55%): avoids accidental folder creation when placing icons closely
                val draggedAppKey = (payload.entity as? DraggedEntity.App)?.appKey
                if (payload.entity is DraggedEntity.App && draggedAppKey != item.appKey && rect.insetByFraction(0.225f).contains(pos)) {
                    return HoverTarget.HomeApp(item.id, item.appKey)
                }
            }
            is HomeItem.FolderRef -> {
                if (
                    !SmartFolders.isSmartFolder(item.folderId) &&
                    item.folderId != srcFolderId &&
                    item.folderId != draggedFolderId &&
                    !(payload is DragPayload.HomeFolder && item.isEnlargedCard) &&
                    rect.insetByFraction(0.18f).contains(pos)
                ) {
                    return HoverTarget.HomeFolder(item.id, item.folderId)
                }
            }
            is HomeItem.Resizable,
            is HomeItem.PinnedShortcutRef,
            is HomeItem.ContactRef -> Unit
        }
    }
    return null
}

private fun Rect.insetByFraction(fraction: Float): Rect =
    Rect(left + width * fraction, top + height * fraction, right - width * fraction, bottom - height * fraction)

private fun hitTestHomeFreeformSlot(
    pos: Offset,
    payload: DragPayload,
    state: LauncherState,
    page: HomePage,
    gridBounds: Rect,
    pageScrollY: Float,
    displayDensity: Float,
    workspaceScale: Float = 1f
): HoverTarget.HomeFreeformSlot? {
    if (gridBounds.width < 1f || gridBounds.height < 1f) return null
    if (pos.y < gridBounds.top - 24f) return null

    val d = displayDensity.coerceAtLeast(0.5f)
    val scaledD = d * workspaceScale.coerceIn(0.25f, 1f)
    val pageWidthDp = (gridBounds.width / scaledD).coerceAtLeast(180f)
    val viewportHeightDp = (gridBounds.height / scaledD).coerceAtLeast(240f)

    val homeOrigin = payload.origin as? DragOrigin.Home
    val sourceItem = homeOrigin?.let { src ->
        state.pages.getOrNull(src.pageIndex)?.items?.firstOrNull { it.id == src.itemId }
            ?: state.pages.asSequence().flatMap { it.items.asSequence() }.firstOrNull { it.id == src.itemId }
    }
    val itemBounds = sourceItem?.freeform
    val minW = sourceItem?.minFreeformWFrac() ?: FreeformConfig.MIN_ICON_W_FRAC
    val minH = sourceItem?.minFreeformHDp() ?: FreeformConfig.MIN_ICON_H_DP
    val wFrac = (itemBounds?.wFrac ?: FreeformConfig.DEFAULT_ICON_W_FRAC)
        .coerceIn(minW, 1f)
    val hDp = (itemBounds?.hDp ?: FreeformConfig.DEFAULT_ICON_H_DP)
        .coerceIn(minH, FreeformConfig.MAX_ITEM_H_DP)
    val isPinned = sourceItem?.pinMode?.isPinned == true
    val scrollYDp = (if (page.verticalScrollEnabled && !isPinned) pageScrollY else 0f) / d
    val maxCanvasDp = if (page.verticalScrollEnabled && !isPinned) {
        state.pageCanvasHeightDp(page, viewportHeightDp, includeEditBuffer = true)
    } else {
        viewportHeightDp
    }

    val pointerXFrac = ((pos.x - gridBounds.left) / gridBounds.width).coerceIn(0f, 1f)
    val pointerYDp = ((pos.y - gridBounds.top) / scaledD + scrollYDp).coerceIn(0f, maxCanvasDp)

    val stepDp = state.settings.freeformSnapDp.toFloat().coerceAtLeast(1f)
    val rawLeftDp = ((pointerXFrac - wFrac * 0.5f) * pageWidthDp)
        .coerceIn(0f, ((1f - wFrac) * pageWidthDp).coerceAtLeast(0f))
    val rawTopDp = (pointerYDp - hDp * 0.5f)
        .coerceIn(0f, (maxCanvasDp - hDp).coerceAtLeast(0f))

    var snappedLeftDp = if (stepDp > 0.5f) (rawLeftDp / stepDp).roundToInt() * stepDp else rawLeftDp
    var snappedTopDp = if (stepDp > 0.5f) (rawTopDp / stepDp).roundToInt() * stepDp else rawTopDp
    val wDp = wFrac * pageWidthDp

    val verticalGuides = mutableListOf<Float>()
    val horizontalGuides = mutableListOf<Float>()
    val magnetDp = 6f
    val ignoredId = payload.homeItemIdOrNull
    val siblings = page.items.filter { it.id != ignoredId && (it.pinMode == (sourceItem?.pinMode ?: HomeItemPinMode.NONE)) }
        .map { it.freeform }

    // Horizontal magnetic snap: left, center, right against page edges/center & siblings
    val xTargetDps = buildList {
        add(0f)
        add(pageWidthDp * 0.5f)
        add(pageWidthDp)
        siblings.forEach { sib ->
            add(sib.xFrac * pageWidthDp)
            add(sib.centerXFrac * pageWidthDp)
            add(sib.rightFrac * pageWidthDp)
        }
    }
    var bestXDelta = magnetDp + 1f
    var matchedXGuideDp: Float? = null
    for (target in xTargetDps) {
        val dl = target - snappedLeftDp
        if (abs(dl) <= magnetDp && abs(dl) < abs(bestXDelta)) {
            bestXDelta = dl
            matchedXGuideDp = target
        }
        val dc = target - (snappedLeftDp + wDp * 0.5f)
        if (abs(dc) <= magnetDp && abs(dc) < abs(bestXDelta)) {
            bestXDelta = dc
            matchedXGuideDp = target
        }
        val dr = target - (snappedLeftDp + wDp)
        if (abs(dr) <= magnetDp && abs(dr) < abs(bestXDelta)) {
            bestXDelta = dr
            matchedXGuideDp = target
        }
    }
    if (matchedXGuideDp != null) {
        snappedLeftDp = (snappedLeftDp + bestXDelta).coerceIn(0f, (pageWidthDp - wDp).coerceAtLeast(0f))
        verticalGuides.add((matchedXGuideDp / pageWidthDp).coerceIn(0f, 1f))
    }

    // Vertical magnetic snap: top, viewport bottom & siblings
    val yTargetDps = buildList {
        add(0f)
        add(viewportHeightDp)
        siblings.forEach { sib ->
            add(sib.yDp)
            add(sib.centerYDp)
            add(sib.bottomDp)
        }
    }
    var bestYDelta = magnetDp + 1f
    var matchedYGuideDp: Float? = null
    for (target in yTargetDps) {
        val dt = target - snappedTopDp
        if (abs(dt) <= magnetDp && abs(dt) < abs(bestYDelta)) {
            bestYDelta = dt
            matchedYGuideDp = target
        }
        val dc = target - (snappedTopDp + hDp * 0.5f)
        if (abs(dc) <= magnetDp && abs(dc) < abs(bestYDelta)) {
            bestYDelta = dc
            matchedYGuideDp = target
        }
        val db = target - (snappedTopDp + hDp)
        if (abs(db) <= magnetDp && abs(db) < abs(bestYDelta)) {
            bestYDelta = db
            matchedYGuideDp = target
        }
    }
    if (matchedYGuideDp != null) {
        snappedTopDp = (snappedTopDp + bestYDelta).coerceIn(0f, (maxCanvasDp - hDp).coerceAtLeast(0f))
        horizontalGuides.add(matchedYGuideDp.coerceAtLeast(0f))
    }

    val finalBounds = FreeformBounds(
        xFrac = (snappedLeftDp / pageWidthDp).coerceIn(0f, (1f - wFrac).coerceAtLeast(0f)),
        yDp = snappedTopDp.coerceIn(0f, (maxCanvasDp - hDp).coerceAtLeast(0f)),
        wFrac = wFrac,
        hDp = hDp
    )
    return HoverTarget.HomeFreeformSlot(
        bounds = finalBounds,
        canPlace = true,
        snapGuides = FreeformSnapGuides(
            verticalXFracs = verticalGuides,
            horizontalYDps = horizontalGuides
        )
    )
}



