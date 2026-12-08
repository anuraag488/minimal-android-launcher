package com.example.minimallauncher.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
    // Backup & Restore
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

        val restoredWidgetIds = cleanedPages
            .asSequence()
            .flatMap { it.items.asSequence() }
            .filterIsInstance<HomeItem.Widget>()
            .map { it.appWidgetId }
            .toSet()

        // Clean up any widgets currently on Home that are not part of the restored layout
        state.pages
            .asSequence()
            .flatMap { it.items.asSequence() }
            .filterIsInstance<HomeItem.Widget>()
            .map { it.appWidgetId }
            .filterNot { it in restoredWidgetIds }
            .forEach { onDeleteWidgetId(it) }

        val cleanedState = restoredRaw.copy(pages = cleanedPages)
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
            val nextPages = current.pages.mapIndexedNotNull { idx, page ->
                when (idx) {
                    pageIndex -> null
                    fallbackIndex -> page.copy(items = page.items + targetPage.items)
                    else -> page
                }
            }
            current.copy(pages = nextPages)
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

    fun createHomeFolder(name: String, appKeys: List<String>, pageIndex: Int): LauncherFolder {
        val folder = LauncherFolder(
            id = UUID.randomUUID().toString(),
            name = name.trim().ifEmpty { "Folder" },
            appKeys = appKeys.distinct()
        )
        val homeRef = HomeItem.FolderRef(
            id = UUID.randomUUID().toString(),
            folderId = folder.id
        )
        update { current ->
            val targetIdx = safePageIndex(current, pageIndex)
            val nextPages = current.pages.mapIndexed { idx, page ->
                if (idx == targetIdx) page.copy(items = page.items + homeRef) else page
            }
            current.copy(
                folders = current.folders + (folder.id to folder),
                pages = nextPages
            )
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
        val folderRef = HomeItem.FolderRef(
            id = UUID.randomUUID().toString(),
            folderId = folder.id
        )
        update { current ->
            val targetIdx = safePageIndex(current, targetPageIndex)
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
                        replaced + folderRef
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

    fun linkFolderToHome(folderId: String, pageIndex: Int): Boolean {
        if (folderId !in state.folders) return false
        if (state.isFolderOnHome(folderId)) return false
        val ref = HomeItem.FolderRef(
            id = UUID.randomUUID().toString(),
            folderId = folderId
        )
        update { current ->
            val targetIdx = safePageIndex(current, pageIndex)
            val nextPages = current.pages.mapIndexed { idx, page ->
                if (idx == targetIdx) page.copy(items = page.items + ref) else page
            }
            current.copy(pages = nextPages)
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
        update { current ->
            val nextPages = current.pages.map { page ->
                page.copy(items = page.items.filterNot { it is HomeItem.FolderRef && it.folderId == folderId })
            }
            val stillInDrawer = folderId in current.drawerFolderIds
            val nextFolders = if (stillInDrawer) current.folders else current.folders - folderId
            current.copy(
                folders = nextFolders,
                pages = nextPages
            )
        }
    }

    fun unlinkFolderFromDrawer(folderId: String) {
        update { current ->
            val nextDrawer = current.drawerFolderIds.filterNot { it == folderId }
            val stillOnHome = current.isFolderOnHome(folderId)
            val nextFolders = if (stillOnHome) current.folders else current.folders - folderId
            current.copy(
                folders = nextFolders,
                drawerFolderIds = nextDrawer
            )
        }
    }

    fun deleteFolderEverywhere(folderId: String) {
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
    // Home Screen Items & Widgets
    // -----------------------------------------------------------------------

    fun addAppToHome(appKey: String, pageIndex: Int): Boolean {
        val targetIdx = safePageIndex(state, pageIndex)
        val alreadyOnPage = state.pages[targetIdx].items.any {
            it is HomeItem.AppShortcut && it.appKey == appKey
        }
        if (alreadyOnPage) return false
        val shortcut = HomeItem.AppShortcut(
            id = UUID.randomUUID().toString(),
            appKey = appKey
        )
        update { current ->
            val idxSafe = safePageIndex(current, pageIndex)
            val nextPages = current.pages.mapIndexed { idx, page ->
                if (idx == idxSafe) page.copy(items = page.items + shortcut) else page
            }
            current.copy(pages = nextPages)
        }
        return true
    }

    fun moveHomeItemToPage(itemId: String, targetPageIndex: Int) {
        val sourcePageIndex = state.pages.indexOfFirst { page -> page.items.any { it.id == itemId } }
        if (sourcePageIndex == -1) return
        val targetIdx = safePageIndex(state, targetPageIndex)
        if (sourcePageIndex == targetIdx) return
        val item = state.pages[sourcePageIndex].items.firstOrNull { it.id == itemId } ?: return

        update { current ->
            val nextPages = current.pages.mapIndexed { idx, page ->
                when (idx) {
                    sourcePageIndex -> page.copy(items = page.items.filterNot { it.id == itemId })
                    targetIdx -> page.copy(items = page.items + item)
                    else -> page
                }
            }
            current.copy(pages = nextPages)
        }
    }

    fun swapHomeItemsOnPage(pageIndex: Int, itemIdA: String, itemIdB: String) {
        if (itemIdA == itemIdB) return
        if (pageIndex !in state.pages.indices) return
        update { current ->
            val nextPages = current.pages.mapIndexed { idx, page ->
                if (idx != pageIndex) {
                    page
                } else {
                    val list = page.items.toMutableList()
                    val posA = list.indexOfFirst { it.id == itemIdA }
                    val posB = list.indexOfFirst { it.id == itemIdB }
                    if (posA != -1 && posB != -1) {
                        val tmp = list[posA]
                        list[posA] = list[posB]
                        list[posB] = tmp
                    }
                    page.copy(items = list)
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
            is HomeItem.AppShortcut -> {
                update { current ->
                    val nextPages = current.pages.map { page ->
                        page.copy(items = page.items.filterNot { it.id == itemId })
                    }
                    current.copy(pages = nextPages)
                }
            }
        }
    }

    fun addWidgetToHome(appWidgetId: Int, heightDp: Int, pageIndex: Int) {
        val widgetItem = HomeItem.Widget(
            id = UUID.randomUUID().toString(),
            appWidgetId = appWidgetId,
            heightDp = heightDp.coerceIn(100, 480)
        )
        update { current ->
            val targetIdx = safePageIndex(current, pageIndex)
            val nextPages = current.pages.mapIndexed { idx, page ->
                if (idx == targetIdx) page.copy(items = listOf(widgetItem) + page.items) else page
            }
            current.copy(pages = nextPages)
        }
    }

    fun setWidgetHeight(itemId: String, heightDp: Int) {
        val clamped = heightDp.coerceIn(90, 560)
        update { current ->
            val nextPages = current.pages.map { page ->
                page.copy(
                    items = page.items.map { item ->
                        if (item is HomeItem.Widget && item.id == itemId) {
                            item.copy(heightDp = clamped)
                        } else {
                            item
                        }
                    }
                )
            }
            current.copy(pages = nextPages)
        }
    }

    fun resizeWidgetBy(itemId: String, deltaDp: Int) {
        val existing = state.pages.asSequence()
            .flatMap { it.items.asSequence() }
            .filterIsInstance<HomeItem.Widget>()
            .firstOrNull { it.id == itemId } ?: return
        setWidgetHeight(itemId, existing.heightDp + deltaDp)
    }

    fun moveWidgetOrder(itemId: String, direction: Int) {
        val pageIdx = state.pages.indexOfFirst { page -> page.items.any { it.id == itemId } }
        if (pageIdx == -1) return
        val page = state.pages[pageIdx]
        val widgets = page.items.filterIsInstance<HomeItem.Widget>()
        val idx = widgets.indexOfFirst { it.id == itemId }
        val targetIdx = idx + direction
        if (idx == -1 || targetIdx !in widgets.indices) return
        swapHomeItemsOnPage(pageIdx, itemId, widgets[targetIdx].id)
    }
}
