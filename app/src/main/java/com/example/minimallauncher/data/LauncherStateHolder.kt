package com.example.minimallauncher.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.minimallauncher.model.FolderWidget
import com.example.minimallauncher.model.GridCell
import com.example.minimallauncher.model.GridRect
import com.example.minimallauncher.model.HomeGridConfig
import com.example.minimallauncher.model.HomeItem
import com.example.minimallauncher.model.HomePage
import com.example.minimallauncher.model.LauncherFolder
import com.example.minimallauncher.model.LauncherState
import java.util.UUID

data class RestoreSummary(
    val pageCount: Int,
    val folderCount: Int,
    val skippedUnboundWidgets: Int
)

class LauncherStateHolder(
    private val storage: LauncherStorage,
    private val onDeleteWidgetId: (Int) -> Unit
) {
    var state by mutableStateOf(storage.load())
        private set

    private fun update(transform: (LauncherState) -> LauncherState) {
        val next = transform(state)
        state = next
        storage.save(next)
    }

    private fun safePageIndex(current: LauncherState, requested: Int): Int {
        return requested.coerceIn(0, (current.pages.size - 1).coerceAtLeast(0))
    }

    // -----------------------------------------------------------------------
    // Grid Collision & Free Slot Helpers
    // -----------------------------------------------------------------------

    fun canPlaceOnPage(
        pageIndex: Int,
        rect: GridRect,
        ignoreItemId: String? = null
    ): Boolean {
        if (!rect.isWithinGrid()) return false
        val page = state.pages.getOrNull(pageIndex) ?: return false
        return page.items.none { it.id != ignoreItemId && it.gridRect().overlaps(rect) }
    }

    private fun canPlaceInList(
        items: List<HomeItem>,
        rect: GridRect,
        ignoreItemId: String? = null
    ): Boolean {
        if (!rect.isWithinGrid()) return false
        return items.none { it.id != ignoreItemId && it.gridRect().overlaps(rect) }
    }

    private fun findFreeCellInList(
        items: List<HomeItem>,
        colSpan: Int = 1,
        rowSpan: Int = 1,
        preferred: GridCell? = null,
        ignoreItemId: String? = null
    ): GridRect? {
        val cSpan = colSpan.coerceIn(1, HomeGridConfig.COLUMNS)
        val rSpan = rowSpan.coerceIn(1, HomeGridConfig.ROWS)

        if (preferred != null) {
            val c = preferred.col.coerceIn(0, HomeGridConfig.COLUMNS - cSpan)
            val r = preferred.row.coerceIn(0, HomeGridConfig.ROWS - rSpan)
            val direct = GridRect(c, r, cSpan, rSpan)
            if (canPlaceInList(items, direct, ignoreItemId)) return direct
        }

        // Otherwise search closest free slot if preferred is given, or top-left scan
        val candidates = mutableListOf<GridRect>()
        for (r in 0..(HomeGridConfig.ROWS - rSpan)) {
            for (c in 0..(HomeGridConfig.COLUMNS - cSpan)) {
                val rect = GridRect(c, r, cSpan, rSpan)
                if (canPlaceInList(items, rect, ignoreItemId)) {
                    candidates.add(rect)
                }
            }
        }
        if (candidates.isEmpty()) return null
        if (preferred == null) return candidates.first()
        return candidates.minByOrNull { rect ->
            val dc = rect.col - preferred.col
            val dr = rect.row - preferred.row
            dc * dc + dr * dr
        }
    }

    /**
     * Places [item] onto [targetPageIndex] at [preferred] if free, or nearest free slot on that page;
     * if [targetPageIndex] has no room for the item's span, appends a new page and places it there.
     */
    private fun placeItemWithOverflowPage(
        current: LauncherState,
        targetPageIndex: Int,
        colSpan: Int,
        rowSpan: Int,
        preferred: GridCell? = null,
        builder: (GridRect) -> HomeItem
    ): LauncherState {
        val idxSafe = safePageIndex(current, targetPageIndex)
        val targetPage = current.pages[idxSafe]
        val slot = findFreeCellInList(targetPage.items, colSpan, rowSpan, preferred)
        return if (slot != null) {
            val item = builder(slot)
            val nextPages = current.pages.mapIndexed { idx, page ->
                if (idx == idxSafe) page.copy(items = page.items + item) else page
            }
            current.copy(pages = nextPages)
        } else {
            val item = builder(GridRect(0, 0, colSpan.coerceIn(1, HomeGridConfig.COLUMNS), rowSpan.coerceIn(1, HomeGridConfig.ROWS)))
            val newPage = HomePage(id = UUID.randomUUID().toString(), items = listOf(item))
            current.copy(pages = current.pages + newPage)
        }
    }

    // -----------------------------------------------------------------------
    // Backup & Restore (includes folder widgets)
    // -----------------------------------------------------------------------

    fun exportBackupJson(): String = storage.exportBackupJson(state)

    fun restoreFromBackupJson(
        rawJson: String,
        isWidgetBound: (Int) -> Boolean
    ): Result<RestoreSummary> {
        val parsed = storage.parseBackupJson(rawJson)
        val restoredRaw = parsed.getOrElse { return Result.failure(it) }

        var skippedWidgets = 0
        val cleanedPages = restoredRaw.pages.map { page ->
            val keptItems = page.items.filter { item ->
                if (item is HomeItem.Widget) {
                    val bound = isWidgetBound(item.appWidgetId)
                    if (!bound) skippedWidgets++
                    bound
                } else {
                    true
                }
            }
            page.copy(items = keptItems)
        }.ifEmpty { listOf(HomePage(id = "page_default")) }

        val cleanedFolders = restoredRaw.folders.mapValues { (_, folder) ->
            val keptWidgets = folder.widgets.filter { fw ->
                val bound = isWidgetBound(fw.appWidgetId)
                if (!bound) skippedWidgets++
                bound
            }
            folder.copy(widgets = keptWidgets)
        }

        val restoredWidgetIds = buildSet {
            cleanedPages.forEach { page ->
                page.items.filterIsInstance<HomeItem.Widget>().forEach { add(it.appWidgetId) }
            }
            cleanedFolders.values.forEach { folder ->
                folder.widgets.forEach { add(it.appWidgetId) }
            }
        }

        // Delete any currently bound widgets that are not present in the restored layout
        val existingWidgetIds = buildSet {
            state.pages.forEach { page ->
                page.items.filterIsInstance<HomeItem.Widget>().forEach { add(it.appWidgetId) }
            }
            state.folders.values.forEach { folder ->
                folder.widgets.forEach { add(it.appWidgetId) }
            }
        }
        existingWidgetIds
            .filterNot { it in restoredWidgetIds }
            .forEach { onDeleteWidgetId(it) }

        val cleanedState = restoredRaw.copy(
            folders = cleanedFolders,
            pages = cleanedPages
        )
        state = cleanedState
        storage.save(cleanedState)

        return Result.success(
            RestoreSummary(
                pageCount = cleanedState.pages.size,
                folderCount = cleanedState.folders.size,
                skippedUnboundWidgets = skippedWidgets
            )
        )
    }

    // -----------------------------------------------------------------------
    // Settings
    // -----------------------------------------------------------------------

    fun setShowClockAndDate(show: Boolean) {
        update { it.copy(settings = it.settings.copy(showClockAndDate = show)) }
    }

    fun setHideAppsInDrawerFolders(hide: Boolean) {
        update { it.copy(settings = it.settings.copy(hideAppsInDrawerFolders = hide)) }
    }

    // -----------------------------------------------------------------------
    // Multi-page Home management
    // -----------------------------------------------------------------------

    fun addHomePage(): Int {
        var newIndex = 0
        update { current ->
            val newPage = HomePage(id = UUID.randomUUID().toString())
            val nextPages = current.pages + newPage
            newIndex = nextPages.lastIndex
            current.copy(pages = nextPages)
        }
        return newIndex
    }

    fun removeHomePage(pageIndex: Int): Boolean {
        if (state.pages.size <= 1) return false
        if (pageIndex !in state.pages.indices) return false
        update { current ->
            val targetPage = current.pages[pageIndex]
            val fallbackIndex = if (pageIndex > 0) pageIndex - 1 else 1
            var mergedState = current.copy(
                pages = current.pages.filterIndexed { idx, _ -> idx != pageIndex }
            )
            val destinationIndex = if (fallbackIndex > pageIndex) fallbackIndex - 1 else fallbackIndex
            targetPage.items.forEach { item ->
                mergedState = placeItemWithOverflowPage(
                    current = mergedState,
                    targetPageIndex = destinationIndex,
                    colSpan = item.colSpan,
                    rowSpan = item.rowSpan,
                    preferred = GridCell(item.col, item.row)
                ) { rect ->
                    withPosition(item, rect)
                }
            }
            mergedState
        }
        return true
    }

    // -----------------------------------------------------------------------
    // Folder Creation, Merging, Linking & Editing
    // -----------------------------------------------------------------------

    fun createDrawerFolder(name: String, appKeys: List<String>): LauncherFolder {
        val folder = LauncherFolder(
            id = UUID.randomUUID().toString(),
            name = name.trim().ifEmpty { "Folder" },
            appKeys = appKeys.distinct()
        )
        update { current ->
            current.copy(
                folders = current.folders + (folder.id to folder),
                drawerFolderIds = current.drawerFolderIds + folder.id
            )
        }
        return folder
    }

    fun createHomeFolder(
        name: String,
        appKeys: List<String>,
        pageIndex: Int,
        preferredCell: GridCell? = null
    ): LauncherFolder {
        val folder = LauncherFolder(
            id = UUID.randomUUID().toString(),
            name = name.trim().ifEmpty { "Folder" },
            appKeys = appKeys.distinct()
        )
        update { current ->
            val withFolder = current.copy(folders = current.folders + (folder.id to folder))
            placeItemWithOverflowPage(
                current = withFolder,
                targetPageIndex = pageIndex,
                colSpan = 1,
                rowSpan = 1,
                preferred = preferredCell
            ) { rect ->
                HomeItem.FolderRef(
                    id = UUID.randomUUID().toString(),
                    folderId = folder.id,
                    col = rect.col,
                    row = rect.row
                )
            }
        }
        return folder
    }

    fun mergeAppsIntoHomeFolder(
        draggedAppKey: String,
        draggedHomeItemId: String?,
        targetHomeItemId: String,
        targetAppKey: String,
        targetPageIndex: Int,
        folderName: String = "Folder"
    ): LauncherFolder? {
        if (draggedAppKey == targetAppKey) return null
        val folder = LauncherFolder(
            id = UUID.randomUUID().toString(),
            name = folderName.trim().ifEmpty { "Folder" },
            appKeys = listOf(targetAppKey, draggedAppKey).distinct()
        )
        update { current ->
            val targetIdx = safePageIndex(current, targetPageIndex)
            val targetItem = current.pages[targetIdx].items.firstOrNull { it.id == targetHomeItemId }
            val col = targetItem?.col ?: 0
            val row = targetItem?.row ?: 0
            val folderRef = HomeItem.FolderRef(
                id = UUID.randomUUID().toString(),
                folderId = folder.id,
                col = col,
                row = row
            )

            val nextPages = current.pages.mapIndexed { idx, page ->
                val withoutDragged = if (draggedHomeItemId != null) {
                    page.items.filterNot { it.id == draggedHomeItemId }
                } else {
                    page.items
                }
                if (idx == targetIdx) {
                    val replaced = withoutDragged.map { item ->
                        if (item.id == targetHomeItemId) folderRef else item
                    }
                    val finalItems = if (replaced.any { it.id == folderRef.id }) {
                        replaced
                    } else {
                        val slot = findFreeCellInList(replaced, 1, 1, GridCell(col, row)) ?: GridRect(0, 0, 1, 1)
                        replaced + folderRef.copy(col = slot.col, row = slot.row)
                    }
                    page.copy(items = finalItems)
                } else {
                    page.copy(items = withoutDragged)
                }
            }
            current.copy(
                folders = current.folders + (folder.id to folder),
                pages = nextPages
            )
        }
        return folder
    }

    fun mergeAppsIntoDrawerFolder(
        firstAppKey: String,
        secondAppKey: String,
        folderName: String = "Folder"
    ): LauncherFolder? {
        if (firstAppKey == secondAppKey) return null
        return createDrawerFolder(
            name = folderName,
            appKeys = listOf(firstAppKey, secondAppKey)
        )
    }

    fun dropAppIntoFolder(
        folderId: String,
        appKey: String,
        draggedHomeItemId: String? = null
    ) {
        val existing = state.folders[folderId] ?: return
        val updatedFolder = if (appKey in existing.appKeys) {
            existing
        } else {
            existing.copy(appKeys = existing.appKeys + appKey)
        }
        update { current ->
            val nextPages = if (draggedHomeItemId != null) {
                current.pages.map { page ->
                    page.copy(items = page.items.filterNot { it.id == draggedHomeItemId })
                }
            } else {
                current.pages
            }
            current.copy(
                folders = current.folders + (folderId to updatedFolder),
                pages = nextPages
            )
        }
    }

    fun linkFolderToHome(
        folderId: String,
        pageIndex: Int,
        preferredCell: GridCell? = null
    ): Boolean {
        if (folderId !in state.folders) return false
        if (state.isFolderOnHome(folderId)) return false
        update { current ->
            placeItemWithOverflowPage(
                current = current,
                targetPageIndex = pageIndex,
                colSpan = 1,
                rowSpan = 1,
                preferred = preferredCell
            ) { rect ->
                HomeItem.FolderRef(
                    id = UUID.randomUUID().toString(),
                    folderId = folderId,
                    col = rect.col,
                    row = rect.row
                )
            }
        }
        return true
    }

    fun linkFolderToDrawer(folderId: String): Boolean {
        if (folderId !in state.folders) return false
        if (state.isFolderInDrawer(folderId)) return false
        update { current ->
            current.copy(drawerFolderIds = current.drawerFolderIds + folderId)
        }
        return true
    }

    fun renameFolder(folderId: String, newName: String) {
        val cleaned = newName.trim()
        if (cleaned.isEmpty()) return
        val existing = state.folders[folderId] ?: return
        update { current ->
            current.copy(
                folders = current.folders + (folderId to existing.copy(name = cleaned))
            )
        }
    }

    fun updateFolderApps(folderId: String, appKeys: List<String>) {
        val existing = state.folders[folderId] ?: return
        update { current ->
            current.copy(
                folders = current.folders + (folderId to existing.copy(appKeys = appKeys.distinct()))
            )
        }
    }

    fun addAppToFolder(folderId: String, appKey: String) {
        dropAppIntoFolder(folderId = folderId, appKey = appKey, draggedHomeItemId = null)
    }

    fun unlinkFolderFromHome(folderId: String) {
        val existing = state.folders[folderId]
        val stillInDrawer = folderId in state.drawerFolderIds
        if (!stillInDrawer && existing != null) {
            existing.widgets.forEach { onDeleteWidgetId(it.appWidgetId) }
        }
        update { current ->
            val nextPages = current.pages.map { page ->
                page.copy(items = page.items.filterNot { it is HomeItem.FolderRef && it.folderId == folderId })
            }
            val nextFolders = if (folderId in current.drawerFolderIds) {
                current.folders
            } else {
                current.folders - folderId
            }
            current.copy(
                folders = nextFolders,
                pages = nextPages
            )
        }
    }

    fun unlinkFolderFromDrawer(folderId: String) {
        val existing = state.folders[folderId]
        val stillOnHome = state.isFolderOnHome(folderId)
        if (!stillOnHome && existing != null) {
            existing.widgets.forEach { onDeleteWidgetId(it.appWidgetId) }
        }
        update { current ->
            val nextDrawer = current.drawerFolderIds.filterNot { it == folderId }
            val nextFolders = if (current.isFolderOnHome(folderId)) {
                current.folders
            } else {
                current.folders - folderId
            }
            current.copy(
                folders = nextFolders,
                drawerFolderIds = nextDrawer
            )
        }
    }

    fun deleteFolderEverywhere(folderId: String) {
        state.folders[folderId]?.widgets?.forEach { onDeleteWidgetId(it.appWidgetId) }
        update { current ->
            val nextPages = current.pages.map { page ->
                page.copy(items = page.items.filterNot { it is HomeItem.FolderRef && it.folderId == folderId })
            }
            current.copy(
                folders = current.folders - folderId,
                drawerFolderIds = current.drawerFolderIds.filterNot { it == folderId },
                pages = nextPages
            )
        }
    }

    // -----------------------------------------------------------------------
    // Folder Widgets (Add, Resize, Remove, Move Home <-> Folder)
    // -----------------------------------------------------------------------

    fun addWidgetToFolder(folderId: String, appWidgetId: Int, heightDp: Int) {
        val folder = state.folders[folderId] ?: return
        val fw = FolderWidget(
            id = UUID.randomUUID().toString(),
            appWidgetId = appWidgetId,
            heightDp = heightDp.coerceIn(100, 420)
        )
        update { current ->
            val currentFolder = current.folders[folderId] ?: return@update current
            current.copy(
                folders = current.folders + (folderId to currentFolder.copy(widgets = currentFolder.widgets + fw))
            )
        }
    }

    fun resizeFolderWidget(folderId: String, folderWidgetId: String, deltaDp: Int) {
        update { current ->
            val folder = current.folders[folderId] ?: return@update current
            val nextWidgets = folder.widgets.map { fw ->
                if (fw.id == folderWidgetId) {
                    fw.copy(heightDp = (fw.heightDp + deltaDp).coerceIn(90, 460))
                } else {
                    fw
                }
            }
            current.copy(folders = current.folders + (folderId to folder.copy(widgets = nextWidgets)))
        }
    }

    fun removeWidgetFromFolder(folderId: String, folderWidgetId: String) {
        val target = state.folders[folderId]?.widgets?.firstOrNull { it.id == folderWidgetId } ?: return
        onDeleteWidgetId(target.appWidgetId)
        update { current ->
            val folder = current.folders[folderId] ?: return@update current
            current.copy(
                folders = current.folders + (
                    folderId to folder.copy(widgets = folder.widgets.filterNot { it.id == folderWidgetId })
                )
            )
        }
    }

    /**
     * Moves an existing bound widget from a Home page directly into a folder without unbinding it.
     */
    fun moveHomeWidgetToFolder(widgetItemId: String, targetFolderId: String): Boolean {
        val folder = state.folders[targetFolderId] ?: return false
        val widget = state.pages.asSequence()
            .flatMap { it.items.asSequence() }
            .filterIsInstance<HomeItem.Widget>()
            .firstOrNull { it.id == widgetItemId } ?: return false

        val folderWidget = FolderWidget(
            id = UUID.randomUUID().toString(),
            appWidgetId = widget.appWidgetId,
            heightDp = widget.heightDp.coerceIn(110, 420)
        )

        update { current ->
            val currentFolder = current.folders[targetFolderId] ?: return@update current
            val nextPages = current.pages.map { page ->
                page.copy(items = page.items.filterNot { it.id == widgetItemId })
            }
            current.copy(
                folders = current.folders + (
                    targetFolderId to currentFolder.copy(widgets = currentFolder.widgets + folderWidget)
                ),
                pages = nextPages
            )
        }
        return true
    }

    /**
     * Moves an existing bound widget out of a folder back onto the specified Home page.
     */
    fun moveFolderWidgetToHome(
        folderId: String,
        folderWidgetId: String,
        targetPageIndex: Int
    ): Boolean {
        val fw = state.folders[folderId]?.widgets?.firstOrNull { it.id == folderWidgetId } ?: return false
        val rowSpan = (fw.heightDp / 95f).toInt().coerceIn(1, 3)

        update { current ->
            val currentFolder = current.folders[folderId] ?: return@update current
            val withoutFolderWidget = current.copy(
                folders = current.folders + (
                    folderId to currentFolder.copy(widgets = currentFolder.widgets.filterNot { it.id == folderWidgetId })
                )
            )
            placeItemWithOverflowPage(
                current = withoutFolderWidget,
                targetPageIndex = targetPageIndex,
                colSpan = HomeGridConfig.COLUMNS,
                rowSpan = rowSpan,
                preferred = null
            ) { rect ->
                HomeItem.Widget(
                    id = UUID.randomUUID().toString(),
                    appWidgetId = fw.appWidgetId,
                    col = rect.col,
                    row = rect.row,
                    colSpan = rect.colSpan,
                    rowSpan = rect.rowSpan,
                    heightDp = fw.heightDp
                )
            }
        }
        return true
    }

    // -----------------------------------------------------------------------
    // Home Screen Free-Grid Placement, Movement & Resizing
    // -----------------------------------------------------------------------

    fun addAppToHome(
        appKey: String,
        pageIndex: Int,
        preferredCell: GridCell? = null
    ): Boolean {
        val targetIdx = safePageIndex(state, pageIndex)
        val alreadyOnPage = state.pages[targetIdx].items.any {
            it is HomeItem.AppShortcut && it.appKey == appKey
        }
        if (alreadyOnPage) return false
        update { current ->
            placeItemWithOverflowPage(
                current = current,
                targetPageIndex = pageIndex,
                colSpan = 1,
                rowSpan = 1,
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

    /**
     * Moves any Home item (app, folder, or widget) to exact grid cell [targetCell] on [targetPageIndex].
     * Returns true if placed (at exact cell or nearest free cell when moving across pages), false if blocked.
     */
    fun moveHomeItemToCell(
        itemId: String,
        targetPageIndex: Int,
        targetCell: GridCell
    ): Boolean {
        val sourcePageIndex = state.pages.indexOfFirst { page -> page.items.any { it.id == itemId } }
        if (sourcePageIndex == -1) return false
        val item = state.pages[sourcePageIndex].items.firstOrNull { it.id == itemId } ?: return false
        val targetIdx = safePageIndex(state, targetPageIndex)

        val clampedCol = targetCell.col.coerceIn(0, HomeGridConfig.COLUMNS - item.colSpan)
        val clampedRow = targetCell.row.coerceIn(0, HomeGridConfig.ROWS - item.rowSpan)
        val desiredRect = GridRect(clampedCol, clampedRow, item.colSpan, item.rowSpan)

        val targetItems = state.pages[targetIdx].items
        val finalRect = if (canPlaceInList(targetItems, desiredRect, ignoreItemId = itemId)) {
            desiredRect
        } else if (sourcePageIndex != targetIdx) {
            findFreeCellInList(targetItems, item.colSpan, item.rowSpan, GridCell(clampedCol, clampedRow), itemId)
                ?: return false
        } else {
            return false
        }

        val movedItem = withPosition(item, finalRect)
        update { current ->
            val nextPages = current.pages.mapIndexed { idx, page ->
                when {
                    sourcePageIndex == targetIdx && idx == targetIdx -> {
                        page.copy(items = page.items.map { if (it.id == itemId) movedItem else it })
                    }
                    idx == sourcePageIndex -> {
                        page.copy(items = page.items.filterNot { it.id == itemId })
                    }
                    idx == targetIdx -> {
                        page.copy(items = page.items + movedItem)
                    }
                    else -> page
                }
            }
            current.copy(pages = nextPages)
        }
        return true
    }

    fun moveHomeItemToPage(itemId: String, targetPageIndex: Int): Boolean {
        val sourcePageIndex = state.pages.indexOfFirst { page -> page.items.any { it.id == itemId } }
        if (sourcePageIndex == -1) return false
        val targetIdx = safePageIndex(state, targetPageIndex)
        if (sourcePageIndex == targetIdx) return false
        val item = state.pages[sourcePageIndex].items.firstOrNull { it.id == itemId } ?: return false
        return moveHomeItemToCell(itemId, targetIdx, GridCell(item.col, item.row))
    }

    fun swapHomeItemsOnPage(pageIndex: Int, itemIdA: String, itemIdB: String) {
        if (itemIdA == itemIdB) return
        if (pageIndex !in state.pages.indices) return
        val page = state.pages[pageIndex]
        val itemA = page.items.firstOrNull { it.id == itemIdA } ?: return
        val itemB = page.items.firstOrNull { it.id == itemIdB } ?: return
        if (itemA.colSpan != 1 || itemA.rowSpan != 1 || itemB.colSpan != 1 || itemB.rowSpan != 1) return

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

    fun removeHomeItem(itemId: String) {
        val target = state.pages.asSequence().flatMap { it.items.asSequence() }.firstOrNull { it.id == itemId }
            ?: return
        when (target) {
            is HomeItem.FolderRef -> unlinkFolderFromHome(target.folderId)
            is HomeItem.Widget -> {
                onDeleteWidgetId(target.appWidgetId)
                update { current ->
                    val nextPages = current.pages.map { page ->
                        page.copy(items = page.items.filterNot { it.id == itemId })
                    }
                    current.copy(pages = nextPages)
                }
            }
            is HomeItem.AppShortcut,
            is HomeItem.NotificationCard,
            is HomeItem.LockScreenShortcut -> {
                update { current ->
                    val nextPages = current.pages.map { page ->
                        page.copy(items = page.items.filterNot { it.id == itemId })
                    }
                    current.copy(pages = nextPages)
                }
            }
        }
    }

    fun addWidgetToHome(
        appWidgetId: Int,
        heightDp: Int,
        colSpan: Int,
        rowSpan: Int,
        pageIndex: Int
    ) {
        val safeColSpan = colSpan.coerceIn(1, HomeGridConfig.COLUMNS)
        val safeRowSpan = rowSpan.coerceIn(1, HomeGridConfig.ROWS)
        update { current ->
            placeItemWithOverflowPage(
                current = current,
                targetPageIndex = pageIndex,
                colSpan = safeColSpan,
                rowSpan = safeRowSpan,
                preferred = null
            ) { rect ->
                HomeItem.Widget(
                    id = UUID.randomUUID().toString(),
                    appWidgetId = appWidgetId,
                    col = rect.col,
                    row = rect.row,
                    colSpan = rect.colSpan,
                    rowSpan = rect.rowSpan,
                    heightDp = heightDp.coerceIn(100, 480)
                )
            }
        }
    }

    /**
     * Resizes a Home widget in grid cells (colSpan 1..4, rowSpan 1..6).
     * Automatically shifts left/up by 1 cell if needed at the grid edge and space is available.
     * Returns true if resized, false if blocked by another item.
     */
    fun addNotificationCardToHome(pageIndex: Int) {
        update { current ->
            placeItemWithOverflowPage(
                current = current,
                targetPageIndex = pageIndex,
                colSpan = HomeGridConfig.COLUMNS,
                rowSpan = 2,
                preferred = null
            ) { rect ->
                HomeItem.NotificationCard(
                    id = UUID.randomUUID().toString(),
                    col = rect.col,
                    row = rect.row,
                    colSpan = rect.colSpan,
                    rowSpan = rect.rowSpan
                )
            }
        }
    }

    fun addLockShortcutToHome(pageIndex: Int, preferredCell: GridCell? = null) {
        update { current ->
            placeItemWithOverflowPage(
                current = current,
                targetPageIndex = pageIndex,
                colSpan = 1,
                rowSpan = 1,
                preferred = preferredCell
            ) { rect ->
                HomeItem.LockScreenShortcut(
                    id = UUID.randomUUID().toString(),
                    col = rect.col,
                    row = rect.row
                )
            }
        }
    }

    /**
     * Resizes a Home widget or built-in Notification card in grid cells.
     */
    fun resizeWidgetSpan(
        itemId: String,
        newColSpan: Int,
        newRowSpan: Int
    ): Boolean {
        val pageIdx = state.pages.indexOfFirst { page -> page.items.any { it.id == itemId } }
        if (pageIdx == -1) return false
        val page = state.pages[pageIdx]
        val existing = page.items.firstOrNull { it.id == itemId } ?: return false
        val minColSpan = when (existing) {
            is HomeItem.Widget -> 1
            is HomeItem.NotificationCard -> 2
            else -> return false
        }

        val targetColSpan = newColSpan.coerceIn(minColSpan, HomeGridConfig.COLUMNS)
        val targetRowSpan = newRowSpan.coerceIn(1, HomeGridConfig.ROWS)
        if (targetColSpan == existing.colSpan && targetRowSpan == existing.rowSpan) return true

        val clampedCol = existing.col.coerceIn(0, HomeGridConfig.COLUMNS - targetColSpan)
        val clampedRow = existing.row.coerceIn(0, HomeGridConfig.ROWS - targetRowSpan)
        val candidate = GridRect(clampedCol, clampedRow, targetColSpan, targetRowSpan)

        if (!canPlaceInList(page.items, candidate, ignoreItemId = itemId)) {
            return false
        }

        update { current ->
            val nextPages = current.pages.mapIndexed { idx, p ->
                if (idx != pageIdx) {
                    p
                } else {
                    p.copy(
                        items = p.items.map { item ->
                            when {
                                item.id != itemId -> item
                                item is HomeItem.Widget -> item.copy(
                                    col = candidate.col,
                                    row = candidate.row,
                                    colSpan = candidate.colSpan,
                                    rowSpan = candidate.rowSpan,
                                    heightDp = (candidate.rowSpan * 96).coerceIn(90, 560)
                                )
                                item is HomeItem.NotificationCard -> item.copy(
                                    col = candidate.col,
                                    row = candidate.row,
                                    colSpan = candidate.colSpan,
                                    rowSpan = candidate.rowSpan
                                )
                                else -> item
                            }
                        }
                    )
                }
            }
            current.copy(pages = nextPages)
        }
        return true
    }

    private fun withPosition(item: HomeItem, rect: GridRect): HomeItem = when (item) {
        is HomeItem.AppShortcut -> item.copy(col = rect.col, row = rect.row)
        is HomeItem.FolderRef -> item.copy(col = rect.col, row = rect.row)
        is HomeItem.Widget -> item.copy(
            col = rect.col,
            row = rect.row,
            colSpan = rect.colSpan,
            rowSpan = rect.rowSpan
        )
        is HomeItem.NotificationCard -> item.copy(
            col = rect.col,
            row = rect.row,
            colSpan = rect.colSpan,
            rowSpan = rect.rowSpan
        )
        is HomeItem.LockScreenShortcut -> item.copy(col = rect.col, row = rect.row)
    }
}
