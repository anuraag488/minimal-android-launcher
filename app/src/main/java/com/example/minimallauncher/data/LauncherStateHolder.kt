package com.example.minimallauncher.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.minimallauncher.model.HomeItem
import com.example.minimallauncher.model.LauncherFolder
import com.example.minimallauncher.model.LauncherState
import java.util.UUID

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

    fun createHomeFolder(name: String, appKeys: List<String>): LauncherFolder {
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
            current.copy(
                folders = current.folders + (folder.id to folder),
                homeItems = current.homeItems + homeRef
            )
        }
        return folder
    }

    /**
     * Links an existing folder (e.g., dragged from the App Drawer) onto the Home Screen.
     * Both locations reference the exact same [folderId] in [LauncherState.folders].
     * Returns true if newly linked, false if already linked on Home.
     */
    fun linkFolderToHome(folderId: String): Boolean {
        if (folderId !in state.folders) return false
        if (state.isFolderOnHome(folderId)) return false
        val ref = HomeItem.FolderRef(
            id = UUID.randomUUID().toString(),
            folderId = folderId
        )
        update { current ->
            current.copy(homeItems = current.homeItems + ref)
        }
        return true
    }

    /**
     * Links an existing Home Screen folder into the App Drawer.
     */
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
        val existing = state.folders[folderId] ?: return
        if (appKey in existing.appKeys) return
        updateFolderApps(folderId, existing.appKeys + appKey)
    }

    fun removeAppFromFolder(folderId: String, appKey: String) {
        val existing = state.folders[folderId] ?: return
        updateFolderApps(folderId, existing.appKeys - appKey)
    }

    fun unlinkFolderFromHome(folderId: String) {
        update { current ->
            val nextHome = current.homeItems.filterNot {
                it is HomeItem.FolderRef && it.folderId == folderId
            }
            val stillInDrawer = folderId in current.drawerFolderIds
            val nextFolders = if (stillInDrawer) current.folders else current.folders - folderId
            current.copy(
                folders = nextFolders,
                homeItems = nextHome
            )
        }
    }

    fun unlinkFolderFromDrawer(folderId: String) {
        update { current ->
            val nextDrawer = current.drawerFolderIds.filterNot { it == folderId }
            val stillOnHome = current.homeItems.any { it is HomeItem.FolderRef && it.folderId == folderId }
            val nextFolders = if (stillOnHome) current.folders else current.folders - folderId
            current.copy(
                folders = nextFolders,
                drawerFolderIds = nextDrawer
            )
        }
    }

    fun deleteFolderEverywhere(folderId: String) {
        update { current ->
            current.copy(
                folders = current.folders - folderId,
                drawerFolderIds = current.drawerFolderIds.filterNot { it == folderId },
                homeItems = current.homeItems.filterNot {
                    it is HomeItem.FolderRef && it.folderId == folderId
                }
            )
        }
    }

    fun addAppToHome(appKey: String): Boolean {
        val alreadyExists = state.homeItems.any { it is HomeItem.AppShortcut && it.appKey == appKey }
        if (alreadyExists) return false
        val shortcut = HomeItem.AppShortcut(
            id = UUID.randomUUID().toString(),
            appKey = appKey
        )
        update { current ->
            current.copy(homeItems = current.homeItems + shortcut)
        }
        return true
    }

    fun removeHomeItem(itemId: String) {
        val target = state.homeItems.firstOrNull { it.id == itemId } ?: return
        when (target) {
            is HomeItem.FolderRef -> unlinkFolderFromHome(target.folderId)
            is HomeItem.Widget -> {
                onDeleteWidgetId(target.appWidgetId)
                update { current ->
                    current.copy(homeItems = current.homeItems.filterNot { it.id == itemId })
                }
            }
            is HomeItem.AppShortcut -> {
                update { current ->
                    current.copy(homeItems = current.homeItems.filterNot { it.id == itemId })
                }
            }
        }
    }

    fun addWidgetToHome(appWidgetId: Int, heightDp: Int) {
        val widgetItem = HomeItem.Widget(
            id = UUID.randomUUID().toString(),
            appWidgetId = appWidgetId,
            heightDp = heightDp.coerceIn(100, 480)
        )
        update { current ->
            current.copy(homeItems = listOf(widgetItem) + current.homeItems)
        }
    }

    fun resizeWidget(itemId: String, deltaDp: Int) {
        update { current ->
            current.copy(
                homeItems = current.homeItems.map { item ->
                    if (item is HomeItem.Widget && item.id == itemId) {
                        item.copy(heightDp = (item.heightDp + deltaDp).coerceIn(90, 560))
                    } else {
                        item
                    }
                }
            )
        }
    }

    fun moveWidget(itemId: String, direction: Int) {
        val widgets = state.homeItems.filterIsInstance<HomeItem.Widget>()
        val idx = widgets.indexOfFirst { it.id == itemId }
        val targetIdx = idx + direction
        if (idx == -1 || targetIdx !in widgets.indices) return
        val otherId = widgets[targetIdx].id

        update { current ->
            val list = current.homeItems.toMutableList()
            val posA = list.indexOfFirst { it.id == itemId }
            val posB = list.indexOfFirst { it.id == otherId }
            if (posA != -1 && posB != -1) {
                val tmp = list[posA]
                list[posA] = list[posB]
                list[posB] = tmp
            }
            current.copy(homeItems = list)
        }
    }
}
