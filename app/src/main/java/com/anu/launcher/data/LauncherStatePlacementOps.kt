package com.anu.launcher.data

import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.DrawerAzRailPosition
import com.anu.launcher.model.DrawerLayoutStyle
import com.anu.launcher.model.DrawerPinnedItemKeys
import com.anu.launcher.model.DrawerSearchBarPosition
import com.anu.launcher.model.NotificationCardSearchPosition
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.DrawerHiddenItemKeys
import com.anu.launcher.model.FolderItemOrderKeys
import com.anu.launcher.model.GridCell
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HomeGestureAction
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.MostUsedKeys
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.RecentSearchItem
import com.anu.launcher.model.SmartFolders
import java.util.UUID


internal fun LauncherStateHolder.addAppToHomeImpl(
    appKey: String,
    pageIndex: Int,
    preferredCell: GridCell?
): Boolean {
    val targetIdx = safePageIndex(state, pageIndex)
    val alreadyOnPage = state.pages[targetIdx].items.any {
        it is HomeItem.AppShortcut && it.appKey == appKey
    }
    if (alreadyOnPage) return false
    val iconSpan = HomeGridConfig.SUBGRID_SCALE
    update { current ->
        placeItemWithOverflowPage(
            current = current,
            targetPageIndex = pageIndex,
            colSpan = iconSpan,
            rowSpan = iconSpan,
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

internal fun LauncherStateHolder.moveHomeItemToCellImpl(
    itemId: String,
    targetPageIndex: Int,
    targetCell: GridCell
): Boolean {
    val sourcePageIndex = state.pages.indexOfFirst { page -> page.items.any { it.id == itemId } }
    if (sourcePageIndex == -1) return false
    val item = state.pages[sourcePageIndex].items.firstOrNull { it.id == itemId } ?: return false
    val targetIdx = safePageIndex(state, targetPageIndex)
    val subCols = state.subColumns
    val subRows = state.pageMaxSubRows(state.pages[targetIdx])
    if (item.colSpan > subCols || item.rowSpan > subRows) return false

    val clampedCol = targetCell.col.coerceIn(0, subCols - item.colSpan)
    val clampedRow = targetCell.row.coerceIn(0, subRows - item.rowSpan)
    val desiredRect = GridRect(clampedCol, clampedRow, item.colSpan, item.rowSpan)

    val targetItems = state.pages[targetIdx].items
    val finalRect = if (canPlaceInList(targetItems, desiredRect, subCols, subRows, ignoreItemId = itemId)) {
        desiredRect
    } else if (sourcePageIndex != targetIdx) {
        findFreeCellInList(
            items = targetItems,
            subColumns = subCols,
            subRows = subRows,
            colSpan = item.colSpan,
            rowSpan = item.rowSpan,
            preferred = GridCell(clampedCol, clampedRow),
            ignoreItemId = itemId
        ) ?: return false
    } else {
        return false
    }

    val movedItem = withPosition(item, finalRect)
    update(pruneEmptyPages = true) { current ->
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

internal fun LauncherStateHolder.moveHomeItemToPageImpl(itemId: String, targetPageIndex: Int): Boolean {
    val sourcePageIndex = state.pages.indexOfFirst { page -> page.items.any { it.id == itemId } }
    if (sourcePageIndex == -1) return false
    val targetIdx = safePageIndex(state, targetPageIndex)
    if (sourcePageIndex == targetIdx) return false
    val item = state.pages[sourcePageIndex].items.firstOrNull { it.id == itemId } ?: return false
    return moveHomeItemToCell(itemId, targetIdx, GridCell(item.col, item.row))
}

internal fun LauncherStateHolder.swapHomeItemsOnPageImpl(
    pageIndex: Int,
    itemIdA: String,
    itemIdB: String
) {
    if (itemIdA == itemIdB) return
    if (pageIndex !in state.pages.indices) return
    val page = state.pages[pageIndex]
    val itemA = page.items.firstOrNull { it.id == itemIdA } ?: return
    val itemB = page.items.firstOrNull { it.id == itemIdB } ?: return
    if (itemA.colSpan != itemB.colSpan || itemA.rowSpan != itemB.rowSpan) return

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

internal fun LauncherStateHolder.addPinnedShortcutToHomeImpl(
    shortcut: PinnedShortcut,
    pageIndex: Int,
    preferredCell: GridCell?
): Boolean {
    val existing = findExistingMatchingShortcut(state, shortcut)
    val canonicalId = existing?.id ?: shortcut.id
    val targetIdx = safePageIndex(state, pageIndex)
    val alreadyOnPage = state.pages[targetIdx].items.any {
        it is HomeItem.PinnedShortcutRef && it.shortcutId == canonicalId
    }
    val iconSpan = HomeGridConfig.SUBGRID_SCALE
    update { current ->
        val liveExisting = findExistingMatchingShortcut(current, shortcut)
        val resolvedId = liveExisting?.id ?: shortcut.id
        val merged = if (liveExisting != null) {
            liveExisting.copy(
                label = shortcut.label.ifBlank { liveExisting.label },
                iconBase64 = shortcut.iconBase64 ?: liveExisting.iconBase64
            )
        } else {
            shortcut
        }
        val nextDrawer = if (resolvedId in current.drawerShortcutIds) {
            current.drawerShortcutIds
        } else {
            current.drawerShortcutIds + resolvedId
        }
        val withShortcut = current.copy(
            pinnedShortcuts = current.pinnedShortcuts + (resolvedId to merged),
            drawerShortcutIds = nextDrawer
        )
        val idxSafe = safePageIndex(withShortcut, pageIndex)
        val onPageNow = withShortcut.pages[idxSafe].items.any {
            it is HomeItem.PinnedShortcutRef && it.shortcutId == resolvedId
        }
        if (onPageNow) {
            withShortcut
        } else {
            placeItemWithOverflowPage(
                current = withShortcut,
                targetPageIndex = pageIndex,
                colSpan = iconSpan,
                rowSpan = iconSpan,
                preferred = preferredCell
            ) { rect ->
                HomeItem.PinnedShortcutRef(
                    id = UUID.randomUUID().toString(),
                    shortcutId = resolvedId,
                    col = rect.col,
                    row = rect.row
                )
            }
        }
    }
    return !alreadyOnPage
}

internal fun LauncherStateHolder.addPinnedShortcutToFolderImpl(shortcut: PinnedShortcut, folderId: String): Boolean {
    if (SmartFolders.isSmartFolder(folderId)) return false
    if (folderId !in state.folders) return false
    update { current ->
        val folder = current.folders[folderId] ?: return@update current
        val liveExisting = findExistingMatchingShortcut(current, shortcut)
        val resolvedId = liveExisting?.id ?: shortcut.id
        val merged = if (liveExisting != null) {
            liveExisting.copy(
                label = shortcut.label.ifBlank { liveExisting.label },
                iconBase64 = shortcut.iconBase64 ?: liveExisting.iconBase64
            )
        } else {
            shortcut
        }
        val nextIds = if (resolvedId in folder.shortcutIds) folder.shortcutIds else folder.shortcutIds + resolvedId
        val nextDrawer = if (resolvedId in current.drawerShortcutIds) {
            current.drawerShortcutIds
        } else {
            current.drawerShortcutIds + resolvedId
        }
        current.copy(
            pinnedShortcuts = current.pinnedShortcuts + (resolvedId to merged),
            drawerShortcutIds = nextDrawer,
            folders = current.folders + (folderId to folder.copy(shortcutIds = nextIds))
        )
    }
    return true
}

internal fun LauncherStateHolder.addPinnedShortcutToDrawerReturningIdImpl(shortcut: PinnedShortcut): Pair<String, Boolean> {
    var resolvedId = shortcut.id
    var newlyAdded = false
    update { current ->
        val liveExisting = findExistingMatchingShortcut(current, shortcut)
        resolvedId = liveExisting?.id ?: shortcut.id
        newlyAdded = resolvedId !in current.drawerShortcutIds
        val merged = if (liveExisting != null) {
            liveExisting.copy(
                label = shortcut.label.ifBlank { liveExisting.label },
                iconBase64 = shortcut.iconBase64 ?: liveExisting.iconBase64
            )
        } else {
            shortcut
        }
        val nextDrawer = if (resolvedId in current.drawerShortcutIds) {
            current.drawerShortcutIds
        } else {
            current.drawerShortcutIds + resolvedId
        }
        current.copy(
            pinnedShortcuts = current.pinnedShortcuts + (resolvedId to merged),
            drawerShortcutIds = nextDrawer
        )
    }
    return resolvedId to newlyAdded
}

internal fun LauncherStateHolder.addPinnedShortcutToDrawerImpl(shortcut: PinnedShortcut): Boolean =
    addPinnedShortcutToDrawerReturningId(shortcut).second

internal fun LauncherStateHolder.linkPinnedShortcutToDrawerImpl(shortcutId: String): Boolean {
    if (shortcutId !in state.pinnedShortcuts) return false
    if (shortcutId in state.drawerShortcutIds) return false
    update { current ->
        current.copy(drawerShortcutIds = current.drawerShortcutIds + shortcutId)
    }
    return true
}

internal fun LauncherStateHolder.deleteShortcutEverywhereImpl(shortcutId: String) {
    if (shortcutId.isBlank()) return
    update(pruneEmptyPages = true) { current ->
        val pinToken = DrawerPinnedItemKeys.forShortcut(shortcutId)
        val hiddenToken = DrawerHiddenItemKeys.forShortcut(shortcutId)
        val orderToken = FolderItemOrderKeys.forShortcut(shortcutId)
        val nextPages = current.pages.map { page ->
            page.copy(items = page.items.filterNot { it is HomeItem.PinnedShortcutRef && it.shortcutId == shortcutId })
        }
        val nextFolders = current.folders.mapValues { (_, f) ->
            if (shortcutId in f.shortcutIds || orderToken in f.customItemOrder) {
                f.copy(
                    shortcutIds = f.shortcutIds.filterNot { it == shortcutId },
                    customItemOrder = f.customItemOrder.filterNot { it == orderToken }
                )
            } else {
                f
            }
        }
        val curSettings = current.settings
        val nextSettings = curSettings.copy(
            doubleTapHomeAction = if (curSettings.doubleTapHomeAction == HomeGestureAction.LAUNCH_SHORTCUT && curSettings.doubleTapHomeTarget == shortcutId) HomeGestureAction.NONE else curSettings.doubleTapHomeAction,
            doubleTapHomeTarget = if (curSettings.doubleTapHomeAction == HomeGestureAction.LAUNCH_SHORTCUT && curSettings.doubleTapHomeTarget == shortcutId) "" else curSettings.doubleTapHomeTarget,
            swipeUpHomeAction = if (curSettings.swipeUpHomeAction == HomeGestureAction.LAUNCH_SHORTCUT && curSettings.swipeUpHomeTarget == shortcutId) HomeGestureAction.NONE else curSettings.swipeUpHomeAction,
            swipeUpHomeTarget = if (curSettings.swipeUpHomeAction == HomeGestureAction.LAUNCH_SHORTCUT && curSettings.swipeUpHomeTarget == shortcutId) "" else curSettings.swipeUpHomeTarget,
            swipeDownHomeAction = if (curSettings.swipeDownHomeAction == HomeGestureAction.LAUNCH_SHORTCUT && curSettings.swipeDownHomeTarget == shortcutId) HomeGestureAction.NONE else curSettings.swipeDownHomeAction,
            swipeDownHomeTarget = if (curSettings.swipeDownHomeAction == HomeGestureAction.LAUNCH_SHORTCUT && curSettings.swipeDownHomeTarget == shortcutId) "" else curSettings.swipeDownHomeTarget
        )
        pruneDeletedTokensFromHubs(
            current.copy(
                settings = nextSettings,
                pages = nextPages,
                folders = nextFolders,
                drawerShortcutIds = current.drawerShortcutIds.filterNot { it == shortcutId },
                pinnedDrawerShortcutIds = current.pinnedDrawerShortcutIds.filterNot { it == shortcutId },
                pinnedDrawerItemOrder = current.pinnedDrawerItemOrder.filterNot { it == pinToken },
                hiddenDrawerItemKeys = current.hiddenDrawerItemKeys - hiddenToken,
                appUsageStats = current.appUsageStats - MostUsedKeys.forShortcut(shortcutId),
                recentSearchItems = current.recentSearchItems.filterNot {
                    it is RecentSearchItem.Shortcut && it.shortcutId == shortcutId
                },
                pinnedShortcuts = current.pinnedShortcuts - shortcutId
            ),
            deletedShortcutIds = setOf(shortcutId)
        )
    }
}

internal fun LauncherStateHolder.pinDrawerShortcutToHomeImpl(
    shortcutId: String,
    pageIndex: Int,
    preferredCell: GridCell?
): Boolean {
    if (shortcutId !in state.pinnedShortcuts) return false
    val targetIdx = safePageIndex(state, pageIndex)
    val alreadyOnPage = state.pages[targetIdx].items.any {
        it is HomeItem.PinnedShortcutRef && it.shortcutId == shortcutId
    }
    if (alreadyOnPage) return false
    val iconSpan = HomeGridConfig.SUBGRID_SCALE
    update { current ->
        placeItemWithOverflowPage(
            current = current,
            targetPageIndex = pageIndex,
            colSpan = iconSpan,
            rowSpan = iconSpan,
            preferred = preferredCell
        ) { rect ->
            HomeItem.PinnedShortcutRef(
                id = UUID.randomUUID().toString(),
                shortcutId = shortcutId,
                col = rect.col,
                row = rect.row
            )
        }
    }
    return true
}

internal fun LauncherStateHolder.dropPinnedShortcutIntoFolderImpl(
    folderId: String,
    shortcutId: String,
    draggedHomeItemId: String?,
    removeFromDrawer: Boolean
): Boolean {
    if (SmartFolders.isSmartFolder(folderId)) return false
    if (folderId !in state.folders || shortcutId !in state.pinnedShortcuts) return false
    update(pruneEmptyPages = draggedHomeItemId != null) { current ->
        val folder = current.folders[folderId] ?: return@update current
        val nextIds = if (shortcutId in folder.shortcutIds) folder.shortcutIds else folder.shortcutIds + shortcutId
        val nextPages = if (draggedHomeItemId != null) {
            current.pages.map { page ->
                page.copy(items = page.items.filterNot { it.id == draggedHomeItemId })
            }
        } else {
            current.pages
        }
        val nextDrawer = if (removeFromDrawer) {
            current.drawerShortcutIds.filterNot { it == shortcutId }
        } else {
            current.drawerShortcutIds
        }
        val scToken = DrawerPinnedItemKeys.forShortcut(shortcutId)
        val nextPinnedDrawer = if (removeFromDrawer) {
            current.pinnedDrawerShortcutIds.filterNot { it == shortcutId }
        } else {
            current.pinnedDrawerShortcutIds
        }
        val nextPinnedOrder = if (removeFromDrawer) {
            current.pinnedDrawerItemOrder.filterNot { it == scToken }
        } else {
            current.pinnedDrawerItemOrder
        }
        current.copy(
            folders = current.folders + (folderId to folder.copy(shortcutIds = nextIds)),
            drawerShortcutIds = nextDrawer,
            pinnedDrawerShortcutIds = nextPinnedDrawer,
            pinnedDrawerItemOrder = nextPinnedOrder,
            pages = nextPages
        )
    }
    return true
}

internal fun LauncherStateHolder.moveFolderAppToHomeImpl(
    sourceFolderId: String,
    appKey: String,
    targetPageIndex: Int,
    preferredCell: GridCell?,
    removeFromSourceFolder: Boolean
): Boolean {
    val targetIdx = safePageIndex(state, targetPageIndex)
    val alreadyOnPage = state.pages[targetIdx].items.any {
        it is HomeItem.AppShortcut && it.appKey == appKey
    }
    val iconSpan = HomeGridConfig.SUBGRID_SCALE
    update { current ->
        val afterRemove = if (removeFromSourceFolder && !SmartFolders.isSmartFolder(sourceFolderId)) {
            val src = current.folders[sourceFolderId]
            if (src != null) {
                val orderToken = FolderItemOrderKeys.forApp(appKey)
                current.copy(
                    folders = current.folders + (
                        sourceFolderId to src.copy(
                            appKeys = src.appKeys.filterNot { it == appKey },
                            customItemOrder = src.customItemOrder.filterNot { it == orderToken }
                        )
                    )
                )
            } else {
                current
            }
        } else {
            current
        }
        if (alreadyOnPage) {
            afterRemove
        } else {
            placeItemWithOverflowPage(
                current = afterRemove,
                targetPageIndex = targetPageIndex,
                colSpan = iconSpan,
                rowSpan = iconSpan,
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
    }
    return !alreadyOnPage
}

internal fun LauncherStateHolder.moveFolderAppToFolderImpl(
    sourceFolderId: String,
    targetFolderId: String,
    appKey: String,
    removeFromSourceFolder: Boolean
): Boolean {
    if (sourceFolderId == targetFolderId || SmartFolders.isSmartFolder(targetFolderId)) return false
    if (targetFolderId !in state.folders) return false
    update { current ->
        var nextFolders = current.folders
        if (removeFromSourceFolder && !SmartFolders.isSmartFolder(sourceFolderId)) {
            val src = nextFolders[sourceFolderId]
            if (src != null) {
                val orderToken = FolderItemOrderKeys.forApp(appKey)
                nextFolders = nextFolders + (
                    sourceFolderId to src.copy(
                        appKeys = src.appKeys.filterNot { it == appKey },
                        customItemOrder = src.customItemOrder.filterNot { it == orderToken }
                    )
                )
            }
        }
        val dst = nextFolders[targetFolderId] ?: return@update current
        val nextDstKeys = if (appKey in dst.appKeys) dst.appKeys else dst.appKeys + appKey
        nextFolders = nextFolders + (targetFolderId to dst.copy(appKeys = nextDstKeys))
        current.copy(folders = nextFolders)
    }
    return true
}

internal fun LauncherStateHolder.moveFolderShortcutToHomeImpl(
    folderId: String,
    shortcutId: String,
    targetPageIndex: Int,
    preferredCell: GridCell?,
    removeFromSourceFolder: Boolean
): Boolean {
    if (shortcutId !in state.pinnedShortcuts) return false
    val targetIdx = safePageIndex(state, targetPageIndex)
    val alreadyOnPage = state.pages[targetIdx].items.any {
        it is HomeItem.PinnedShortcutRef && it.shortcutId == shortcutId
    }
    val iconSpan = HomeGridConfig.SUBGRID_SCALE
    update { current ->
        val folder = current.folders[folderId]
        val withoutInFolder = if (removeFromSourceFolder && !SmartFolders.isSmartFolder(folderId) && folder != null) {
            val orderToken = FolderItemOrderKeys.forShortcut(shortcutId)
            current.copy(
                folders = current.folders + (
                    folderId to folder.copy(
                        shortcutIds = folder.shortcutIds.filterNot { it == shortcutId },
                        customItemOrder = folder.customItemOrder.filterNot { it == orderToken }
                    )
                )
            )
        } else {
            current
        }
        if (alreadyOnPage) {
            withoutInFolder
        } else {
            placeItemWithOverflowPage(
                current = withoutInFolder,
                targetPageIndex = targetPageIndex,
                colSpan = iconSpan,
                rowSpan = iconSpan,
                preferred = preferredCell
            ) { rect ->
                HomeItem.PinnedShortcutRef(
                    id = UUID.randomUUID().toString(),
                    shortcutId = shortcutId,
                    col = rect.col,
                    row = rect.row
                )
            }
        }
    }
    return !alreadyOnPage
}

internal fun LauncherStateHolder.moveFolderShortcutToFolderImpl(
    sourceFolderId: String,
    targetFolderId: String,
    shortcutId: String,
    removeFromSourceFolder: Boolean
): Boolean {
    if (sourceFolderId == targetFolderId || SmartFolders.isSmartFolder(targetFolderId)) return false
    if (targetFolderId !in state.folders || shortcutId !in state.pinnedShortcuts) return false
    update { current ->
        var nextFolders = current.folders
        if (removeFromSourceFolder && !SmartFolders.isSmartFolder(sourceFolderId)) {
            val src = nextFolders[sourceFolderId]
            if (src != null) {
                val orderToken = FolderItemOrderKeys.forShortcut(shortcutId)
                nextFolders = nextFolders + (
                    sourceFolderId to src.copy(
                        shortcutIds = src.shortcutIds.filterNot { it == shortcutId },
                        customItemOrder = src.customItemOrder.filterNot { it == orderToken }
                    )
                )
            }
        }
        val dst = nextFolders[targetFolderId] ?: return@update current
        val nextDstIds = if (shortcutId in dst.shortcutIds) dst.shortcutIds else dst.shortcutIds + shortcutId
        nextFolders = nextFolders + (targetFolderId to dst.copy(shortcutIds = nextDstIds))
        current.copy(folders = nextFolders)
    }
    return true
}

internal fun LauncherStateHolder.addContactToHomeImpl(
    contact: CachedContact,
    pageIndex: Int,
    preferredCell: GridCell?
): Boolean {
    if (contact.lookupKey.isBlank()) return false
    val canonicalKey = findExistingContactLookupKey(state, contact) ?: contact.lookupKey
    val targetIdx = safePageIndex(state, pageIndex)
    val alreadyOnPage = state.pages[targetIdx].items.any {
        it is HomeItem.ContactRef && it.lookupKey == canonicalKey
    }
    if (alreadyOnPage) return false
    val iconSpan = HomeGridConfig.SUBGRID_SCALE
    update { current ->
        val resolvedKey = findExistingContactLookupKey(current, contact) ?: contact.lookupKey
        val merged = contact.copy(lookupKey = resolvedKey)
        val nextDrawer = if (resolvedKey in current.drawerContactLookupKeys) {
            current.drawerContactLookupKeys
        } else {
            current.drawerContactLookupKeys + resolvedKey
        }
        val withContact = current.copy(
            cachedContacts = current.cachedContacts + (resolvedKey to merged),
            drawerContactLookupKeys = nextDrawer
        )
        placeItemWithOverflowPage(
            current = withContact,
            targetPageIndex = pageIndex,
            colSpan = iconSpan,
            rowSpan = iconSpan,
            preferred = preferredCell
        ) { rect ->
            HomeItem.ContactRef(
                id = UUID.randomUUID().toString(),
                lookupKey = resolvedKey,
                col = rect.col,
                row = rect.row
            )
        }
    }
    return true
}

internal fun LauncherStateHolder.pinCachedContactToHomeImpl(
    lookupKey: String,
    pageIndex: Int,
    preferredCell: GridCell?
): Boolean {
    val contact = state.cachedContacts[lookupKey] ?: return false
    return addContactToHome(contact, pageIndex, preferredCell)
}

internal fun LauncherStateHolder.addContactToFolderImpl(contact: CachedContact, folderId: String): Boolean {
    if (contact.lookupKey.isBlank() || SmartFolders.isSmartFolder(folderId)) return false
    if (folderId !in state.folders) return false
    update { current ->
        val folder = current.folders[folderId] ?: return@update current
        val resolvedKey = findExistingContactLookupKey(current, contact) ?: contact.lookupKey
        val merged = contact.copy(lookupKey = resolvedKey)
        val nextKeys = if (resolvedKey in folder.contactLookupKeys) {
            folder.contactLookupKeys
        } else {
            folder.contactLookupKeys + resolvedKey
        }
        val nextDrawer = if (resolvedKey in current.drawerContactLookupKeys) {
            current.drawerContactLookupKeys
        } else {
            current.drawerContactLookupKeys + resolvedKey
        }
        current.copy(
            cachedContacts = current.cachedContacts + (resolvedKey to merged),
            drawerContactLookupKeys = nextDrawer,
            folders = current.folders + (folderId to folder.copy(contactLookupKeys = nextKeys))
        )
    }
    return true
}

internal fun LauncherStateHolder.addContactToDrawerReturningKeyImpl(contact: CachedContact): Pair<String, Boolean> {
    if (contact.lookupKey.isBlank()) return "" to false
    var resolvedKey = contact.lookupKey
    var newlyAdded = false
    update { current ->
        resolvedKey = findExistingContactLookupKey(current, contact) ?: contact.lookupKey
        newlyAdded = resolvedKey !in current.drawerContactLookupKeys
        val merged = contact.copy(lookupKey = resolvedKey)
        val nextDrawer = if (resolvedKey in current.drawerContactLookupKeys) {
            current.drawerContactLookupKeys
        } else {
            current.drawerContactLookupKeys + resolvedKey
        }
        current.copy(
            cachedContacts = current.cachedContacts + (resolvedKey to merged),
            drawerContactLookupKeys = nextDrawer
        )
    }
    return resolvedKey to newlyAdded
}

internal fun LauncherStateHolder.addContactToDrawerImpl(contact: CachedContact): Boolean =
    addContactToDrawerReturningKey(contact).second

internal fun LauncherStateHolder.linkContactToDrawerImpl(lookupKey: String): Boolean {
    if (lookupKey !in state.cachedContacts) return false
    if (lookupKey in state.drawerContactLookupKeys) return false
    update { current ->
        current.copy(drawerContactLookupKeys = current.drawerContactLookupKeys + lookupKey)
    }
    return true
}

internal fun LauncherStateHolder.deleteContactEverywhereImpl(lookupKey: String) {
    if (lookupKey.isBlank()) return
    update(pruneEmptyPages = true) { current ->
        val hiddenToken = DrawerHiddenItemKeys.forContact(lookupKey)
        val orderToken = FolderItemOrderKeys.forContact(lookupKey)
        val nextPages = current.pages.map { page ->
            page.copy(items = page.items.filterNot { it is HomeItem.ContactRef && it.lookupKey == lookupKey })
        }
        val nextFolders = current.folders.mapValues { (_, f) ->
            if (lookupKey in f.contactLookupKeys || orderToken in f.customItemOrder) {
                f.copy(
                    contactLookupKeys = f.contactLookupKeys.filterNot { it == lookupKey },
                    customItemOrder = f.customItemOrder.filterNot { it == orderToken }
                )
            } else {
                f
            }
        }
        pruneDeletedTokensFromHubs(
            current.copy(
                pages = nextPages,
                folders = nextFolders,
                drawerContactLookupKeys = current.drawerContactLookupKeys.filterNot { it == lookupKey },
                hiddenDrawerItemKeys = current.hiddenDrawerItemKeys - hiddenToken,
                appUsageStats = current.appUsageStats - MostUsedKeys.forContact(lookupKey),
                recentSearchItems = current.recentSearchItems.filterNot {
                    it is RecentSearchItem.Contact && it.lookupKey == lookupKey
                },
                cachedContacts = current.cachedContacts - lookupKey
            ),
            deletedContactKeys = setOf(lookupKey)
        )
    }
}

internal fun LauncherStateHolder.removeContactFromFolderImpl(folderId: String, lookupKey: String) {
    if (SmartFolders.isSmartFolder(folderId)) return
    val existing = state.folders[folderId] ?: return
    if (lookupKey !in existing.contactLookupKeys) return
    val orderToken = FolderItemOrderKeys.forContact(lookupKey)
    update { current ->
        val cur = current.folders[folderId] ?: return@update current
        current.copy(
            folders = current.folders + (
                folderId to cur.copy(
                    contactLookupKeys = cur.contactLookupKeys.filterNot { it == lookupKey },
                    customItemOrder = cur.customItemOrder.filterNot { it == orderToken }
                )
            )
        )
    }
}

internal fun LauncherStateHolder.dropContactIntoFolderImpl(
    folderId: String,
    lookupKey: String,
    draggedHomeItemId: String?,
    sourceFolderId: String?,
    removeFromDrawer: Boolean
): Boolean {
    if (SmartFolders.isSmartFolder(folderId)) return false
    if (folderId !in state.folders || lookupKey !in state.cachedContacts) return false
    if (sourceFolderId != null && sourceFolderId == folderId) return false
    update(pruneEmptyPages = draggedHomeItemId != null) { current ->
        var nextFolders = current.folders
        if (sourceFolderId != null && !SmartFolders.isSmartFolder(sourceFolderId)) {
            val src = nextFolders[sourceFolderId]
            if (src != null) {
                val orderToken = FolderItemOrderKeys.forContact(lookupKey)
                nextFolders = nextFolders + (
                    sourceFolderId to src.copy(
                        contactLookupKeys = src.contactLookupKeys.filterNot { it == lookupKey },
                        customItemOrder = src.customItemOrder.filterNot { it == orderToken }
                    )
                )
            }
        }
        val dst = nextFolders[folderId] ?: return@update current
        val nextKeys = if (lookupKey in dst.contactLookupKeys) {
            dst.contactLookupKeys
        } else {
            dst.contactLookupKeys + lookupKey
        }
        nextFolders = nextFolders + (folderId to dst.copy(contactLookupKeys = nextKeys))

        val nextPages = if (draggedHomeItemId != null) {
            current.pages.map { page ->
                page.copy(items = page.items.filterNot { it.id == draggedHomeItemId })
            }
        } else {
            current.pages
        }
        val nextDrawer = if (removeFromDrawer) {
            current.drawerContactLookupKeys.filterNot { it == lookupKey }
        } else {
            current.drawerContactLookupKeys
        }
        current.copy(
            folders = nextFolders,
            drawerContactLookupKeys = nextDrawer,
            pages = nextPages
        )
    }
    return true
}

internal fun LauncherStateHolder.moveFolderContactToHomeImpl(
    folderId: String,
    lookupKey: String,
    targetPageIndex: Int,
    preferredCell: GridCell?,
    removeFromSourceFolder: Boolean
): Boolean {
    if (lookupKey !in state.cachedContacts) return false
    val targetIdx = safePageIndex(state, targetPageIndex)
    val alreadyOnPage = state.pages[targetIdx].items.any {
        it is HomeItem.ContactRef && it.lookupKey == lookupKey
    }
    val iconSpan = HomeGridConfig.SUBGRID_SCALE
    update { current ->
        val folder = current.folders[folderId]
        val withoutInFolder = if (removeFromSourceFolder && !SmartFolders.isSmartFolder(folderId) && folder != null) {
            val orderToken = FolderItemOrderKeys.forContact(lookupKey)
            current.copy(
                folders = current.folders + (
                    folderId to folder.copy(
                        contactLookupKeys = folder.contactLookupKeys.filterNot { it == lookupKey },
                        customItemOrder = folder.customItemOrder.filterNot { it == orderToken }
                    )
                )
            )
        } else {
            current
        }
        if (alreadyOnPage) {
            withoutInFolder
        } else {
            placeItemWithOverflowPage(
                current = withoutInFolder,
                targetPageIndex = targetPageIndex,
                colSpan = iconSpan,
                rowSpan = iconSpan,
                preferred = preferredCell
            ) { rect ->
                HomeItem.ContactRef(
                    id = UUID.randomUUID().toString(),
                    lookupKey = lookupKey,
                    col = rect.col,
                    row = rect.row
                )
            }
        }
    }
    return !alreadyOnPage
}

internal fun LauncherStateHolder.removeShortcutFromFolderImpl(folderId: String, shortcutId: String) {
    if (SmartFolders.isSmartFolder(folderId)) return
    val existing = state.folders[folderId] ?: return
    if (shortcutId !in existing.shortcutIds) return
    val orderToken = FolderItemOrderKeys.forShortcut(shortcutId)
    update { current ->
        val cur = current.folders[folderId] ?: return@update current
        val next = current.copy(
            folders = current.folders + (
                folderId to cur.copy(
                    shortcutIds = cur.shortcutIds.filterNot { it == shortcutId },
                    customItemOrder = cur.customItemOrder.filterNot { it == orderToken }
                )
            )
        )
        if (isShortcutPinnedAnywhere(next, shortcutId)) {
            next
        } else {
            next.copy(
                appUsageStats = next.appUsageStats - MostUsedKeys.forShortcut(shortcutId),
                recentSearchItems = next.recentSearchItems.filterNot {
                    it is RecentSearchItem.Shortcut && it.shortcutId == shortcutId
                }
            )
        }
    }
}

internal fun LauncherStateHolder.removeHomeItemImpl(itemId: String) {
    val target = state.pages.asSequence().flatMap { it.items.asSequence() }.firstOrNull { it.id == itemId }
        ?: return
    when (target) {
        is HomeItem.FolderRef -> unlinkFolderFromHome(target.folderId)
        is HomeItem.Widget -> {
            safeDeleteWidgetId(target.appWidgetId)
            update(pruneEmptyPages = true) { current ->
                val nextPages = current.pages.map { page ->
                    page.copy(items = page.items.filterNot { it.id == itemId })
                }
                current.copy(pages = nextPages)
            }
        }
        is HomeItem.NotificationCard -> {
            update(pruneEmptyPages = true) { current ->
                val nextPages = current.pages.map { page ->
                    page.copy(items = page.items.filterNot { it.id == itemId })
                }
                pruneOrphanedDisabledHubSections(
                    current = current.copy(pages = nextPages),
                    candidateContainerIds = target.enabledContainerIdsOverride.orEmpty().toSet(),
                    candidateWidgetIds = target.enabledHubWidgetIdsOverride.orEmpty().toSet()
                )
            }
        }
        is HomeItem.AppShortcut,
        is HomeItem.WeatherCalendarWidget,
        is HomeItem.NotificationsWidget,
        is HomeItem.AppDrawerWidget,
        is HomeItem.ContactRef -> {
            update(pruneEmptyPages = true) { current ->
                val nextPages = current.pages.map { page ->
                    page.copy(items = page.items.filterNot { it.id == itemId })
                }
                current.copy(pages = nextPages)
            }
        }
        is HomeItem.PinnedShortcutRef -> {
            update(pruneEmptyPages = true) { current ->
                val nextPages = current.pages.map { page ->
                    page.copy(items = page.items.filterNot { it.id == itemId })
                }
                val next = current.copy(pages = nextPages)
                if (isShortcutPinnedAnywhere(next, target.shortcutId)) {
                    next
                } else {
                    next.copy(
                        appUsageStats = next.appUsageStats - MostUsedKeys.forShortcut(target.shortcutId),
                        recentSearchItems = next.recentSearchItems.filterNot {
                            it is RecentSearchItem.Shortcut && it.shortcutId == target.shortcutId
                        }
                    )
                }
            }
        }
    }
}

internal fun LauncherStateHolder.addWidgetToHomeImpl(
    appWidgetId: Int,
    heightDp: Int,
    colSpanFullCells: Int,
    rowSpanFullCells: Int,
    pageIndex: Int,
    providerComponent: String?
) {
    update { current ->
        val subCSpan = (colSpanFullCells * HomeGridConfig.SUBGRID_SCALE).coerceIn(1, current.subColumns)
        val subRSpan = (rowSpanFullCells * HomeGridConfig.SUBGRID_SCALE).coerceIn(1, current.subRows)
        placeItemWithOverflowPage(
            current = current,
            targetPageIndex = pageIndex,
            colSpan = subCSpan,
            rowSpan = subRSpan,
            preferred = null
        ) { rect ->
            HomeItem.Widget(
                id = UUID.randomUUID().toString(),
                appWidgetId = appWidgetId,
                col = rect.col,
                row = rect.row,
                colSpan = rect.colSpan,
                rowSpan = rect.rowSpan,
                heightDp = heightDp.coerceIn(100, 480),
                providerComponent = providerComponent
            )
        }
    }
}

internal fun LauncherStateHolder.updateBoundHomeWidgetIdImpl(
    itemId: String,
    newAppWidgetId: Int,
    providerComponent: String?
): Boolean {
    val existing = state.pages
        .asSequence()
        .flatMap { it.items.asSequence() }
        .filterIsInstance<HomeItem.Widget>()
        .firstOrNull { it.id == itemId }
        ?: return false
    if (existing.appWidgetId != newAppWidgetId) {
        safeDeleteWidgetId(existing.appWidgetId)
    }
    var updated = false
    update { current ->
        val nextPages = current.pages.map { page ->
            page.copy(
                items = page.items.map { item ->
                    if (item is HomeItem.Widget && item.id == itemId) {
                        updated = true
                        item.copy(
                            appWidgetId = newAppWidgetId,
                            providerComponent = providerComponent ?: item.providerComponent
                        )
                    } else {
                        item
                    }
                }
            )
        }
        current.copy(pages = nextPages)
    }
    return updated
}

internal fun LauncherStateHolder.addNotificationCardToHomeImpl(pageIndex: Int) {
    update { current ->
        val hasExisting = current.pages.any { page -> page.items.any { it is HomeItem.NotificationCard } }
        val defaultRowSpan = (2 * HomeGridConfig.SUBGRID_SCALE).coerceIn(2, current.subRows)
        placeItemWithOverflowPage(
            current = current,
            targetPageIndex = pageIndex,
            colSpan = current.subColumns,
            rowSpan = defaultRowSpan,
            preferred = null
        ) { rect ->
            if (hasExisting) {
                HomeItem.NotificationCard(
                    id = UUID.randomUUID().toString(),
                    col = rect.col,
                    row = rect.row,
                    colSpan = rect.colSpan,
                    rowSpan = rect.rowSpan,
                    showNotificationsOverride = false,
                    pinNotificationsOverride = false,
                    showCardHeaderOverride = true,
                    showWeatherCalendarOverride = false,
                    pinWeatherCalendarOverride = false,
                    hideCardBackgroundOverride = false,
                    searchPositionOverride = NotificationCardSearchPosition.OFF,
                    enabledContainerIdsOverride = emptyList(),
                    enabledHubWidgetIdsOverride = emptyList(),
                    sectionOrderOverride = null,
                    notificationIncludePackagesOverride = emptyList(),
                    notificationExcludePackagesOverride = emptyList(),
                    showAppDrawerOverride = false
                )
            } else {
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
}

internal fun LauncherStateHolder.addWeatherCalendarWidgetToHomeImpl(pageIndex: Int) {
    update { current ->
        val defaultColSpan = (5 * HomeGridConfig.SUBGRID_SCALE).coerceIn(2, current.subColumns)
        val defaultRowSpan = (2 * HomeGridConfig.SUBGRID_SCALE).coerceIn(2, current.subRows)
        placeItemWithOverflowPage(
            current = current,
            targetPageIndex = pageIndex,
            colSpan = defaultColSpan,
            rowSpan = defaultRowSpan,
            preferred = null
        ) { rect ->
            HomeItem.WeatherCalendarWidget(
                id = UUID.randomUUID().toString(),
                col = rect.col,
                row = rect.row,
                colSpan = rect.colSpan,
                rowSpan = rect.rowSpan
            )
        }
    }
}

internal fun LauncherStateHolder.addNotificationsWidgetToHomeImpl(pageIndex: Int) {
    update { current ->
        val hasExisting = current.pages.any { page -> page.items.any { it is HomeItem.NotificationsWidget } }
        val defaultRowSpan = (2 * HomeGridConfig.SUBGRID_SCALE).coerceIn(2, current.subRows)
        placeItemWithOverflowPage(
            current = current,
            targetPageIndex = pageIndex,
            colSpan = current.subColumns,
            rowSpan = defaultRowSpan,
            preferred = null
        ) { rect ->
            if (hasExisting) {
                HomeItem.NotificationsWidget(
                    id = UUID.randomUUID().toString(),
                    col = rect.col,
                    row = rect.row,
                    colSpan = rect.colSpan,
                    rowSpan = rect.rowSpan,
                    showCardHeaderOverride = true,
                    hideCardBackgroundOverride = false,
                    notificationIncludePackagesOverride = emptyList(),
                    notificationExcludePackagesOverride = emptyList(),
                    groupNotificationsOverride = false,
                    maxVisibleCountOverride = NotificationWidgetConfig.DEFAULT_MAX_VISIBLE_COUNT
                )
            } else {
                HomeItem.NotificationsWidget(
                    id = UUID.randomUUID().toString(),
                    col = rect.col,
                    row = rect.row,
                    colSpan = rect.colSpan,
                    rowSpan = rect.rowSpan
                )
            }
        }
    }
}

internal fun LauncherStateHolder.addAppDrawerWidgetToHomeImpl(pageIndex: Int) {
    update { current ->
        val hasExisting = current.pages.any { page -> page.items.any { it is HomeItem.AppDrawerWidget } }
        val defaultRowSpan = (3 * HomeGridConfig.SUBGRID_SCALE).coerceIn(2, current.subRows)
        placeItemWithOverflowPage(
            current = current,
            targetPageIndex = pageIndex,
            colSpan = current.subColumns,
            rowSpan = defaultRowSpan,
            preferred = null
        ) { rect ->
            if (hasExisting) {
                HomeItem.AppDrawerWidget(
                    id = UUID.randomUUID().toString(),
                    col = rect.col,
                    row = rect.row,
                    colSpan = rect.colSpan,
                    rowSpan = rect.rowSpan,
                    layoutStyleOverride = DrawerLayoutStyle.ICON_GRID,
                    columnsOverride = HomeGridConfig.DEFAULT_DRAWER_COLUMNS,
                    searchBarPositionOverride = DrawerSearchBarPosition.TOP,
                    showBottomBarOverride = true,
                    showSectionsOverride = false,
                    hiddenSectionsOverride = emptySet(),
                    hideHomeAppsOverride = false,
                    azRailPositionOverride = DrawerAzRailPosition.OFF
                )
            } else {
                HomeItem.AppDrawerWidget(
                    id = UUID.randomUUID().toString(),
                    col = rect.col,
                    row = rect.row,
                    colSpan = rect.colSpan,
                    rowSpan = rect.rowSpan
                )
            }
        }
    }
}

internal fun LauncherStateHolder.resizeWidgetRectImpl(itemId: String, targetRect: GridRect): Boolean {
    val pageIdx = state.pages.indexOfFirst { page -> page.items.any { it.id == itemId } }
    if (pageIdx == -1) return false
    val page = state.pages[pageIdx]
    val existing = page.items.firstOrNull { it.id == itemId } ?: return false
    val subCols = state.subColumns
    val subRows = state.pageMaxSubRows(page)

    val (minColSpan, minRowSpan) = when (existing) {
        is HomeItem.Widget -> 1 to 1 // 0.5 x 0.5 cell minimum
        is HomeItem.NotificationCard,
        is HomeItem.WeatherCalendarWidget,
        is HomeItem.NotificationsWidget,
        is HomeItem.AppDrawerWidget -> 3 to 2 // 1.5 x 1.0 cell minimum
        else -> return false
    }

    val clampedLeft = targetRect.col.coerceIn(0, (subCols - minColSpan).coerceAtLeast(0))
    val clampedRight = (targetRect.col + targetRect.colSpan).coerceIn(clampedLeft + minColSpan, subCols)
    val clampedTop = targetRect.row.coerceIn(0, (subRows - minRowSpan).coerceAtLeast(0))
    val clampedBottom = (targetRect.row + targetRect.rowSpan).coerceIn(clampedTop + minRowSpan, subRows)

    val desired = GridRect(
        col = clampedLeft,
        row = clampedTop,
        colSpan = clampedRight - clampedLeft,
        rowSpan = clampedBottom - clampedTop
    )

    val existingRect = existing.gridRect()
    if (desired == existingRect) return false

    val candidate = resolveClosestValidResizeRect(
        existingRect = existingRect,
        desiredRect = desired,
        items = page.items,
        subColumns = subCols,
        subRows = subRows,
        ignoreItemId = itemId
    )

    if (candidate == existingRect) return false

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
                                heightDp = (candidate.rowSpan * 48).coerceIn(90, 560)
                            )
                            item is HomeItem.NotificationCard -> item.copy(
                                col = candidate.col,
                                row = candidate.row,
                                colSpan = candidate.colSpan,
                                rowSpan = candidate.rowSpan
                            )
                            item is HomeItem.WeatherCalendarWidget -> item.copy(
                                col = candidate.col,
                                row = candidate.row,
                                colSpan = candidate.colSpan,
                                rowSpan = candidate.rowSpan
                            )
                            item is HomeItem.NotificationsWidget -> item.copy(
                                col = candidate.col,
                                row = candidate.row,
                                colSpan = candidate.colSpan,
                                rowSpan = candidate.rowSpan
                            )
                            item is HomeItem.AppDrawerWidget -> item.copy(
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
