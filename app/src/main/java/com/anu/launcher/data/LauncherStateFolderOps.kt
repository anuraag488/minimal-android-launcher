package com.anu.launcher.data

import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.DrawerHiddenItemKeys
import com.anu.launcher.model.FolderGridConfig
import com.anu.launcher.model.FreeformBounds
import com.anu.launcher.model.FreeformConfig
import com.anu.launcher.model.FolderItemOrderKeys
import com.anu.launcher.model.FolderSortMode
import com.anu.launcher.model.BuiltinWidgetType
import com.anu.launcher.model.FolderWidget
import com.anu.launcher.model.ItemsWidgetConfig
import com.anu.launcher.model.ItemsWidgetStyle
import kotlin.math.roundToInt
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HomePage
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.UsageKeys
import com.anu.launcher.model.SmartFolders
import java.util.UUID

internal fun pruneOrphanShortcutStats(
    cleaned: LauncherState,
    candidateShortcutIds: Collection<String>
): LauncherState {
    if (candidateShortcutIds.isEmpty()) return cleaned
    val orphanShortcutIds = candidateShortcutIds
        .asSequence()
        .distinct()
        .filterTo(HashSet()) { sid -> !isShortcutPinnedAnywhere(cleaned, sid) }
    if (orphanShortcutIds.isEmpty()) return cleaned
    val orphanUsageKeys = orphanShortcutIds.mapTo(HashSet()) { UsageKeys.forShortcut(it) }
    return cleaned.copy(usageStats = cleaned.usageStats - orphanUsageKeys)
}

internal fun pruneOrphanContactStats(
    cleaned: LauncherState,
    candidateContactKeys: Collection<String>
): LauncherState {
    if (candidateContactKeys.isEmpty()) return cleaned
    val orphanContactKeys = candidateContactKeys
        .asSequence()
        .distinct()
        .filterTo(HashSet()) { lk -> !isContactPinnedAnywhere(cleaned, lk) }
    if (orphanContactKeys.isEmpty()) return cleaned
    val orphanUsageKeys = orphanContactKeys.mapTo(HashSet()) { UsageKeys.forContact(it) }
    return cleaned.copy(usageStats = cleaned.usageStats - orphanUsageKeys)
}

fun LauncherStateHolder.removeHomePage(pageIndex: Int, removeContents: Boolean = false): Boolean {
    if (state.pages.size <= 1) return false
    if (pageIndex !in state.pages.indices) return false
    val targetPageSnapshot = state.pages[pageIndex]
    val foldersToDelete = if (removeContents) {
        val otherPageFolderIds = state.pages
            .filterIndexed { idx, _ -> idx != pageIndex }
            .asSequence()
            .flatMap { it.items.asSequence() }
            .filterIsInstance<HomeItem.FolderRef>()
            .mapTo(HashSet()) { it.folderId }
        buildSet {
            targetPageSnapshot.items
                .filterIsInstance<HomeItem.FolderRef>()
                .forEach { ref ->
                    val fid = ref.folderId
                    val keptElsewhere = fid in state.drawerFolderIds ||
                        state.isFolderNestedInAnyParent(fid) ||
                        fid in otherPageFolderIds
                    if (!keptElsewhere && fid in state.folders) {
                        addAll(collectExclusivelyOwnedSubtree(state, fid))
                    }
                }
        }
    } else {
        emptySet()
    }
    val widgetIdsToDelete = mutableListOf<Int>()
    update { current ->
        val targetPage = current.pages.getOrNull(pageIndex) ?: return@update current
        val fallbackIndex = if (pageIndex > 0) pageIndex - 1 else 1
        if (removeContents) {
            targetPage.items
                .filterIsInstance<HomeItem.Widget>()
                .forEach { widgetIdsToDelete.add(it.appWidgetId) }
            foldersToDelete.forEach { delId ->
                current.folders[delId]?.widgets?.forEach { widgetIdsToDelete.add(it.appWidgetId) }
            }
        }
        val nextPages = current.pages.filterIndexed { idx, _ -> idx != pageIndex }
        val nextPrimary = when {
            pageIndex < current.safePrimaryPageIndex -> (current.safePrimaryPageIndex - 1).coerceAtLeast(0)
            else -> current.safePrimaryPageIndex.coerceIn(0, (nextPages.size - 1).coerceAtLeast(0))
        }
        if (removeContents) {
            var cleaned = current.copy(
                pages = nextPages,
                primaryPageIndex = nextPrimary
            )
            if (foldersToDelete.isNotEmpty()) {
                val deletedFolderHiddenTokens = foldersToDelete.mapTo(HashSet()) { DrawerHiddenItemKeys.forFolder(it) }
                val deletedFolderUsageKeys = foldersToDelete.mapTo(HashSet()) { UsageKeys.forFolder(it) }
                cleaned = pruneDeletedTokensFromWidgets(
                    cleaned.copy(
                        folders = cleaned.folders - foldersToDelete,
                        hiddenDrawerItemKeys = cleaned.hiddenDrawerItemKeys - deletedFolderHiddenTokens,
                        usageStats = cleaned.usageStats - deletedFolderUsageKeys
                    ),
                    deletedFolderIds = foldersToDelete
                )
            }
            val removedShortcutIds = buildList {
                targetPage.items
                    .filterIsInstance<HomeItem.PinnedShortcutRef>()
                    .forEach { add(it.shortcutId) }
                foldersToDelete.forEach { delId ->
                    current.folders[delId]?.shortcutIds?.forEach { add(it) }
                }
            }.distinct()
            cleaned = pruneOrphanShortcutStats(cleaned, removedShortcutIds)
            val removedContactKeys = buildList {
                targetPage.items
                    .filterIsInstance<HomeItem.ContactRef>()
                    .forEach { add(it.lookupKey) }
                foldersToDelete.forEach { delId ->
                    current.folders[delId]?.contactLookupKeys?.forEach { add(it) }
                }
            }.distinct()
            cleaned = pruneOrphanContactStats(cleaned, removedContactKeys)
            cleaned
        } else {
            var mergedState = current.copy(
                pages = nextPages,
                primaryPageIndex = nextPrimary
            )
            val preferredDest = if (fallbackIndex > pageIndex) fallbackIndex - 1 else fallbackIndex
            val destinationIndex = preferredDest.coerceIn(0, (nextPages.size - 1).coerceAtLeast(0))
            val destItems = mergedState.pages.getOrNull(destinationIndex)?.items.orEmpty()
            val existingAppKeys = destItems.filterIsInstance<HomeItem.AppShortcut>().mapTo(HashSet()) { it.appKey }
            val existingFolderIds = destItems.filterIsInstance<HomeItem.FolderRef>().mapTo(HashSet()) { it.folderId }
            val existingShortcutIds = destItems.filterIsInstance<HomeItem.PinnedShortcutRef>().mapTo(HashSet()) { it.shortcutId }
            val existingContactKeys = destItems.filterIsInstance<HomeItem.ContactRef>().mapTo(HashSet()) { it.lookupKey }
            targetPage.items.forEach { item ->
                val isDuplicate = when (item) {
                    is HomeItem.AppShortcut -> !existingAppKeys.add(item.appKey)
                    is HomeItem.FolderRef -> !existingFolderIds.add(item.folderId)
                    is HomeItem.PinnedShortcutRef -> !existingShortcutIds.add(item.shortcutId)
                    is HomeItem.ContactRef -> !existingContactKeys.add(item.lookupKey)
                    else -> false
                }
                if (!isDuplicate) {
                    mergedState = placeFreeformItem(
                        current = mergedState,
                        targetPageIndex = destinationIndex,
                        desiredWFrac = item.freeform.wFrac,
                        desiredHDp = item.freeform.hDp
                    ) { bounds ->
                        withFreeformBounds(item, bounds)
                    }
                }
            }
            mergedState
        }
    }
    widgetIdsToDelete.forEach { safeDeleteWidgetId(it) }
    return true
}

private fun LauncherState.buildSanitizedFolder(
    name: String,
    appKeys: List<String>,
    shortcutIds: List<String>,
    contactLookupKeys: List<String>,
    childFolderIds: List<String>,
    parentFolderId: String? = null
): LauncherFolder {
    val newId = UUID.randomUUID().toString()
    val validChildren = childFolderIds.distinct().filter { cid ->
        cid != newId &&
            cid != parentFolderId &&
            !SmartFolders.isSmartFolder(cid) &&
            cid in folders &&
            (parentFolderId == null || !isDescendantFolder(cid, parentFolderId))
    }
    return LauncherFolder(
        id = newId,
        name = name.trim().ifEmpty { "Folder" },
        appKeys = appKeys.distinct(),
        shortcutIds = shortcutIds.distinct().filter { it in pinnedShortcuts },
        contactLookupKeys = contactLookupKeys.distinct().filter { it in cachedContacts },
        childFolderIds = validChildren
    )
}

fun LauncherStateHolder.createDrawerFolder(
    name: String,
    appKeys: List<String>,
    shortcutIds: List<String> = emptyList(),
    contactLookupKeys: List<String> = emptyList(),
    childFolderIds: List<String> = emptyList()
): LauncherFolder {
    val folder = state.buildSanitizedFolder(name, appKeys, shortcutIds, contactLookupKeys, childFolderIds)
    update { current ->
        current.copy(
            folders = current.folders + (folder.id to folder),
            drawerFolderIds = current.drawerFolderIds + folder.id
        )
    }
    return folder
}

fun LauncherStateHolder.createHomeFolder(
    name: String,
    appKeys: List<String>,
    pageIndex: Int,
    preferredBounds: FreeformBounds? = null,
    shortcutIds: List<String> = emptyList(),
    contactLookupKeys: List<String> = emptyList(),
    childFolderIds: List<String> = emptyList()
): LauncherFolder {
    val folder = state.buildSanitizedFolder(name, appKeys, shortcutIds, contactLookupKeys, childFolderIds)
    update { current ->
        val withFolder = current.copy(
            folders = current.folders + (folder.id to folder),
            drawerFolderIds = if (folder.id in current.drawerFolderIds) current.drawerFolderIds else current.drawerFolderIds + folder.id
        )
        placeFreeformItem(
            current = withFolder,
            targetPageIndex = pageIndex,
            preferredBounds = preferredBounds
        ) { bounds ->
            HomeItem.FolderRef(
                id = UUID.randomUUID().toString(),
                folderId = folder.id,
                freeform = bounds
            )
        }
    }
    return folder
}

fun LauncherStateHolder.createDynamicHomeFolder(
    config: ItemsWidgetConfig,
    pageIndex: Int,
    addToDrawer: Boolean = false
): LauncherFolder {
    val folderId = UUID.randomUUID().toString()
    val cleanTitle = config.title.trim().ifEmpty { "Dynamic Folder" }
    val normalizedCfg = config.copy(id = folderId, title = cleanTitle, enabled = true)
    val folder = LauncherFolder(
        id = folderId,
        name = cleanTitle,
        dynamicConfig = normalizedCfg
    )
    val defaultHDp = if (normalizedCfg.style == ItemsWidgetStyle.HORIZONTAL_ROW && normalizedCfg.stripRows <= 1) {
        120f
    } else {
        BuiltinWidgetType.ITEMS.defaultHDp
    }
    update { current ->
        val withFolder = current.copy(
            folders = current.folders + (folder.id to folder),
            drawerFolderIds = if (addToDrawer && folder.id !in current.drawerFolderIds) {
                current.drawerFolderIds + folder.id
            } else {
                current.drawerFolderIds
            }
        )
        placeFreeformItem(
            current = withFolder,
            targetPageIndex = pageIndex,
            desiredWFrac = BuiltinWidgetType.ITEMS.defaultWFrac,
            desiredHDp = defaultHDp
        ) { bounds ->
            HomeItem.FolderRef(
                id = UUID.randomUUID().toString(),
                folderId = folder.id,
                freeform = bounds
            )
        }
    }
    return folder
}

fun LauncherStateHolder.updateDynamicFolderConfig(
    folderId: String,
    config: ItemsWidgetConfig
) {
    if (folderId !in state.folders) return
    val cleanTitle = config.title.trim().ifEmpty { "Dynamic Folder" }
    val normalizedCfg = config.copy(id = folderId, title = cleanTitle, enabled = true)
    update { current ->
        val existing = current.folders[folderId] ?: return@update current
        current.copy(
            folders = current.folders + (
                folderId to existing.copy(
                    name = cleanTitle,
                    dynamicConfig = normalizedCfg
                )
            )
        )
    }
}

fun LauncherStateHolder.convertItemsWidgetToDynamicFolder(itemId: String): LauncherFolder? {
    val existingWidget = state.pages.asSequence()
        .flatMap { it.items.asSequence() }
        .filterIsInstance<HomeItem.BuiltinWidget>()
        .firstOrNull { it.id == itemId && it.type == BuiltinWidgetType.ITEMS }
        ?: return null
    val folderId = UUID.randomUUID().toString()
    val rawCfg = existingWidget.itemsConfig ?: defaultItemsWidgetConfig(folderId)
    val cleanTitle = rawCfg.title.trim().ifEmpty { "Dynamic Folder" }
    val normalizedCfg = rawCfg.copy(id = folderId, title = cleanTitle, enabled = true)
    val folder = LauncherFolder(
        id = folderId,
        name = cleanTitle,
        dynamicConfig = normalizedCfg
    )
    val replacement = HomeItem.FolderRef(
        id = existingWidget.id,
        folderId = folderId,
        pinMode = existingWidget.pinMode,
        freeform = existingWidget.freeform
    )
    update { current ->
        current.copy(
            folders = current.folders + (folderId to folder),
            pages = current.pages.map { page ->
                if (page.items.none { it.id == itemId }) {
                    page
                } else {
                    page.copy(items = page.items.map { if (it.id == itemId) replacement else it })
                }
            }
        )
    }
    return folder
}

fun LauncherStateHolder.mergeAppsIntoHomeFolder(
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
    update(pruneEmptyPages = draggedHomeItemId != null) { current ->
        val targetIdx = safePageIndex(current, targetPageIndex)
        val targetPage = current.pages[targetIdx]
        val targetItem = targetPage.items.firstOrNull { it.id == targetHomeItemId }
        val targetBounds = targetItem?.freeform ?: FreeformBounds()
        val folderRef = HomeItem.FolderRef(
            id = UUID.randomUUID().toString(),
            folderId = folder.id,
            pinMode = targetItem?.pinMode ?: com.anu.launcher.model.HomeItemPinMode.NONE,
            freeform = targetBounds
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
                    val maxBottomDp = if (page.verticalScrollEnabled) {
                        FreeformConfig.MAX_CANVAS_HEIGHT_DP
                    } else {
                        FreeformConfig.DEFAULT_REFERENCE_VIEWPORT_HEIGHT_DP
                    }
                    val chosen = findFreeFreeformBounds(
                        items = replaced,
                        desiredWFrac = targetBounds.wFrac,
                        desiredHDp = targetBounds.hDp,
                        maxBottomDp = maxBottomDp
                    )
                    replaced + withFreeformBounds(item = folderRef, bounds = chosen)
                }
                page.copy(items = finalItems)
            } else {
                page.copy(items = withoutDragged)
            }
        }
        current.copy(
            folders = current.folders + (folder.id to folder),
            drawerFolderIds = if (folder.id in current.drawerFolderIds) current.drawerFolderIds else current.drawerFolderIds + folder.id,
            pages = nextPages
        )
    }
    return folder
}

fun LauncherStateHolder.mergeAppsIntoDrawerFolder(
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

fun LauncherStateHolder.dropAppIntoFolder(
    folderId: String,
    appKey: String,
    draggedHomeItemId: String? = null
) {
    if (SmartFolders.isSmartFolder(folderId)) return
    if (folderId !in state.folders) return
    update(pruneEmptyPages = draggedHomeItemId != null) { current ->
        val cur = current.folders[folderId] ?: return@update current
        val updatedFolder = if (appKey in cur.appKeys) {
            cur
        } else {
            cur.copy(appKeys = cur.appKeys + appKey)
        }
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

fun LauncherStateHolder.linkFolderToHome(
    folderId: String,
    pageIndex: Int,
    preferredBounds: FreeformBounds? = null
): Boolean {
    if (folderId !in state.folders && !SmartFolders.isSmartFolder(folderId)) return false
    if (state.isFolderOnHome(folderId)) return false
    update { current ->
        placeFreeformItem(
            current = current,
            targetPageIndex = pageIndex,
            preferredBounds = preferredBounds
        ) { bounds ->
            HomeItem.FolderRef(
                id = UUID.randomUUID().toString(),
                folderId = folderId,
                freeform = bounds
            )
        }
    }
    return true
}

fun LauncherStateHolder.linkFolderToDrawer(folderId: String): Boolean {
    if (folderId == SmartFolders.FREQUENT_ID) {
        if (state.settings.showFrequentFolderInDrawer) return false
        updateSettings { copy(showFrequentFolderInDrawer = true) }
        return true
    }
    if (folderId == SmartFolders.NOTIFICATIONS_ID) {
        if (state.settings.showNotificationsFolderInDrawer) return false
        updateSettings { copy(showNotificationsFolderInDrawer = true) }
        return true
    }
    if (folderId == SmartFolders.OTHER_APPS_ID) {
        if (state.settings.showOtherAppsFolderInDrawer) return false
        updateSettings { copy(showOtherAppsFolderInDrawer = true) }
        return true
    }
    if (folderId !in state.folders) return false
    if (state.isFolderInDrawer(folderId)) return false
    update { current ->
        current.copy(drawerFolderIds = current.drawerFolderIds + folderId)
    }
    return true
}

fun LauncherStateHolder.removeAppFromFolder(folderId: String, appKey: String) {
    if (SmartFolders.isSmartFolder(folderId)) return
    val existing = state.folders[folderId] ?: return
    if (appKey !in existing.appKeys) return
    val orderToken = FolderItemOrderKeys.forApp(appKey)
    update { current ->
        val cur = current.folders[folderId] ?: return@update current
        current.copy(
            folders = current.folders + (
                folderId to cur.copy(
                    appKeys = cur.appKeys.filterNot { it == appKey },
                    customItemOrder = cur.customItemOrder.filterNot { it == orderToken }
                )
            )
        )
    }
}

fun LauncherStateHolder.renameFolder(folderId: String, newName: String) {
    val cleaned = newName.trim()
    if (cleaned.isEmpty()) return
    if (folderId !in state.folders) return
    update { current ->
        val cur = current.folders[folderId] ?: return@update current
        current.copy(
            folders = current.folders + (folderId to cur.copy(name = cleaned))
        )
    }
}

fun LauncherStateHolder.updateFolderContents(
    folderId: String,
    appKeys: List<String>,
    shortcutIds: List<String>,
    contactLookupKeys: List<String>,
    childFolderIds: List<String>
) {
    if (SmartFolders.isSmartFolder(folderId)) return
    if (folderId !in state.folders) return
    update { current ->
        val cur = current.folders[folderId] ?: return@update current
        val cleanApps = appKeys.distinct()
        val cleanShortcuts = shortcutIds.distinct().filter { it in current.pinnedShortcuts }
        val cleanContacts = contactLookupKeys.distinct().filter { it in current.cachedContacts }
        val cleanChildren = childFolderIds
            .distinct()
            .filter { cid ->
                cid != folderId &&
                    !SmartFolders.isSmartFolder(cid) &&
                    cid in current.folders &&
                    !current.isDescendantFolder(cid, folderId)
            }
        val validTokens = buildSet {
            cleanApps.forEach { add(FolderItemOrderKeys.forApp(it)) }
            cleanShortcuts.forEach { add(FolderItemOrderKeys.forShortcut(it)) }
            cleanContacts.forEach { add(FolderItemOrderKeys.forContact(it)) }
            cleanChildren.forEach { add(FolderItemOrderKeys.forFolder(it)) }
        }
        val nextCustomOrder = if (cur.customItemOrder.isNotEmpty()) {
            cur.customItemOrder.filter { it in validTokens }
        } else {
            cur.customItemOrder
        }
        val removedShortcutIds = cur.shortcutIds.filterNot { it in cleanShortcuts }
        val updated = current.copy(
            folders = current.folders + (
                folderId to cur.copy(
                    appKeys = cleanApps,
                    shortcutIds = cleanShortcuts,
                    contactLookupKeys = cleanContacts,
                    childFolderIds = cleanChildren,
                    customItemOrder = nextCustomOrder
                )
            )
        )
        pruneOrphanShortcutStats(updated, removedShortcutIds)
    }
}

fun LauncherStateHolder.addItemsToHomePage(
    pageIndex: Int,
    appKeys: List<String>,
    shortcutIds: List<String>,
    contactLookupKeys: List<String>,
    folderIds: List<String>
): Int {
    val distinctFolders = folderIds.distinct()
    val distinctApps = appKeys.distinct()
    val distinctShortcuts = shortcutIds.distinct()
    val distinctContacts = contactLookupKeys.distinct()
    if (distinctFolders.isEmpty() && distinctApps.isEmpty() && distinctShortcuts.isEmpty() && distinctContacts.isEmpty()) {
        return 0
    }
    var addedCount = 0
    update { current ->
        var next = current
        fun placeSingleIcon(buildItem: (FreeformBounds) -> HomeItem) {
            next = placeFreeformItem(next, pageIndex, builder = buildItem)
            addedCount++
        }
        fun isAlreadyOnTargetPage(predicate: (HomeItem) -> Boolean): Boolean =
            next.pages[safePageIndex(next, pageIndex)].items.any(predicate)

        distinctFolders.forEach { fid ->
            if ((fid in next.folders || SmartFolders.isSmartFolder(fid)) && !next.isFolderOnHome(fid)) {
                placeSingleIcon { bounds -> HomeItem.FolderRef(UUID.randomUUID().toString(), fid, freeform = bounds) }
            }
        }
        distinctApps.forEach { key ->
            if (!isAlreadyOnTargetPage { it is HomeItem.AppShortcut && it.appKey == key }) {
                placeSingleIcon { bounds -> HomeItem.AppShortcut(UUID.randomUUID().toString(), key, freeform = bounds) }
            }
        }
        distinctShortcuts.forEach { sid ->
            if (sid in next.pinnedShortcuts && !isAlreadyOnTargetPage { it is HomeItem.PinnedShortcutRef && it.shortcutId == sid }) {
                placeSingleIcon { bounds -> HomeItem.PinnedShortcutRef(UUID.randomUUID().toString(), sid, freeform = bounds) }
            }
        }
        distinctContacts.forEach { lk ->
            val contact = next.cachedContacts[lk] ?: return@forEach
            val canonicalKey = findExistingContactLookupKey(next, contact) ?: lk
            if (!isAlreadyOnTargetPage { it is HomeItem.ContactRef && it.lookupKey == canonicalKey }) {
                placeSingleIcon { bounds -> HomeItem.ContactRef(UUID.randomUUID().toString(), canonicalKey, freeform = bounds) }
            }
        }
        next
    }
    return addedCount
}

fun LauncherStateHolder.addAppToFolder(folderId: String, appKey: String) {
    dropAppIntoFolder(folderId = folderId, appKey = appKey, draggedHomeItemId = null)
}

fun LauncherStateHolder.updateFolderSettings(
    folderId: String,
    gridColumns: Int?,
    gridRows: Int?,
    sortMode: FolderSortMode?,
    showSections: Boolean?
) {
    val safeCols = gridColumns?.let { FolderGridConfig.sanitizeColumns(it) }
    val safeRows = gridRows?.let { FolderGridConfig.sanitizeRows(it) }
    if (folderId == SmartFolders.FREQUENT_ID) {
        val safeSmartSort = sortMode?.takeIf { it == FolderSortMode.NAME || it == FolderSortMode.USAGE }
        update { current ->
            current.copy(
                settings = current.settings.copy(
                    frequentFolderGridColumns = safeCols,
                    frequentFolderGridRows = safeRows,
                    frequentFolderSortMode = safeSmartSort,
                    showFrequentFolderSections = showSections ?: current.settings.showFrequentFolderSections
                )
            )
        }
        return
    }
    if (folderId == SmartFolders.NOTIFICATIONS_ID) {
        val safeSmartSort = sortMode?.takeIf { it == FolderSortMode.NAME || it == FolderSortMode.USAGE }
        update { current ->
            current.copy(
                settings = current.settings.copy(
                    notificationsFolderGridColumns = safeCols,
                    notificationsFolderGridRows = safeRows,
                    notificationsFolderSortMode = safeSmartSort
                )
            )
        }
        return
    }
    if (folderId == SmartFolders.OTHER_APPS_ID) {
        val safeSmartSort = sortMode?.takeIf { it == FolderSortMode.NAME || it == FolderSortMode.USAGE }
        update { current ->
            current.copy(
                settings = current.settings.copy(
                    otherAppsFolderGridColumns = safeCols,
                    otherAppsFolderGridRows = safeRows,
                    otherAppsFolderSortMode = safeSmartSort
                )
            )
        }
        return
    }
    if (folderId !in state.folders) return
    update { current ->
        val cur = current.folders[folderId] ?: return@update current
        current.copy(
            folders = current.folders + (
                folderId to cur.copy(
                    gridColumns = safeCols,
                    gridRows = safeRows,
                    sortMode = sortMode,
                    showSections = showSections
                )
            )
        )
    }
}

fun LauncherStateHolder.updateFolderCustomOrder(
    folderId: String,
    newOrderTokens: List<String>,
    switchToUserDefined: Boolean = true
) {
    if (SmartFolders.isSmartFolder(folderId)) return
    if (folderId !in state.folders) return
    val deduped = newOrderTokens.filter { it.isNotBlank() }.distinct()
    update { current ->
        val cur = current.folders[folderId] ?: return@update current
        current.copy(
            folders = current.folders + (
                folderId to cur.copy(
                    customItemOrder = deduped,
                    sortMode = if (switchToUserDefined) FolderSortMode.USER_DEFINED else cur.sortMode
                )
            )
        )
    }
}

fun LauncherStateHolder.createNestedFolder(
    parentFolderId: String,
    name: String,
    appKeys: List<String>,
    shortcutIds: List<String> = emptyList(),
    contactLookupKeys: List<String> = emptyList(),
    childFolderIds: List<String> = emptyList()
): LauncherFolder? {
    if (SmartFolders.isSmartFolder(parentFolderId)) return null
    if (parentFolderId !in state.folders) return null
    val child = state.buildSanitizedFolder(name, appKeys, shortcutIds, contactLookupKeys, childFolderIds, parentFolderId)
    update { current ->
        val parent = current.folders[parentFolderId] ?: return@update current
        val nextChildren = if (child.id in parent.childFolderIds) parent.childFolderIds else parent.childFolderIds + child.id
        val nextOrder = if (parent.customItemOrder.isNotEmpty()) {
            (parent.customItemOrder + FolderItemOrderKeys.forFolder(child.id)).distinct()
        } else {
            parent.customItemOrder
        }
        current.copy(
            folders = current.folders + (child.id to child) + (
                parentFolderId to parent.copy(
                    childFolderIds = nextChildren,
                    customItemOrder = nextOrder
                )
            )
        )
    }
    return child
}

fun LauncherStateHolder.addExistingFolderToFolder(
    parentFolderId: String,
    childFolderId: String,
    sourceParentFolderId: String? = null,
    removeFromDrawer: Boolean = false,
    draggedHomeItemId: String? = null
): Boolean {
    if (SmartFolders.isSmartFolder(parentFolderId) || SmartFolders.isSmartFolder(childFolderId)) return false
    if (parentFolderId == childFolderId) return false
    if (parentFolderId !in state.folders || childFolderId !in state.folders) return false
    if (state.isDescendantFolder(childFolderId, parentFolderId)) return false

    update(pruneEmptyPages = draggedHomeItemId != null) { current ->
        var nextFolders = current.folders
        if (sourceParentFolderId != null && sourceParentFolderId != parentFolderId) {
            nextFolders[sourceParentFolderId]?.let { srcParent ->
                val childToken = FolderItemOrderKeys.forFolder(childFolderId)
                nextFolders = nextFolders + (
                    sourceParentFolderId to srcParent.copy(
                        childFolderIds = srcParent.childFolderIds.filterNot { it == childFolderId },
                        customItemOrder = srcParent.customItemOrder.filterNot { it == childToken }
                    )
                )
            }
        }
        val dstParent = nextFolders[parentFolderId] ?: return@update current
        val nextChildren = if (childFolderId in dstParent.childFolderIds) {
            dstParent.childFolderIds
        } else {
            dstParent.childFolderIds + childFolderId
        }
        val nextOrder = if (dstParent.customItemOrder.isNotEmpty()) {
            (dstParent.customItemOrder + FolderItemOrderKeys.forFolder(childFolderId)).distinct()
        } else {
            dstParent.customItemOrder
        }
        nextFolders = nextFolders + (
            parentFolderId to dstParent.copy(
                childFolderIds = nextChildren,
                customItemOrder = nextOrder
            )
        )
        val nextDrawer = if (removeFromDrawer) {
            current.drawerFolderIds.filterNot { it == childFolderId }
        } else {
            current.drawerFolderIds
        }
        val nextPages = if (draggedHomeItemId != null) {
            current.pages.map { page ->
                page.copy(items = page.items.filterNot { it.id == draggedHomeItemId })
            }
        } else {
            current.pages
        }
        current.copy(
            folders = nextFolders,
            drawerFolderIds = nextDrawer,
            pages = nextPages
        )
    }
    return true
}

private fun removeDeletedFoldersFromState(
    state: LauncherState,
    toDelete: Set<String>,
    folders: Map<String, LauncherFolder> = state.folders - toDelete,
    pages: List<HomePage> = state.pages,
    drawerFolderIds: List<String> = state.drawerFolderIds,
    sourceFoldersForShortcuts: Map<String, LauncherFolder> = state.folders
): LauncherState {
    val deletedFolderHiddenTokens = toDelete.mapTo(HashSet()) { DrawerHiddenItemKeys.forFolder(it) }
    val deletedFolderUsageKeys = toDelete.mapTo(HashSet()) { UsageKeys.forFolder(it) }
    val removedShortcutIds = toDelete.flatMap { delId -> sourceFoldersForShortcuts[delId]?.shortcutIds.orEmpty() }
    val cleaned = pruneDeletedTokensFromWidgets(
        state.copy(
            folders = folders,
            pages = pages,
            drawerFolderIds = drawerFolderIds,
            hiddenDrawerItemKeys = state.hiddenDrawerItemKeys - deletedFolderHiddenTokens,
            usageStats = state.usageStats - deletedFolderUsageKeys
        ),
        deletedFolderIds = toDelete
    )
    val removedContactKeys = toDelete.flatMap { delId -> sourceFoldersForShortcuts[delId]?.contactLookupKeys.orEmpty() }
    return pruneOrphanContactStats(pruneOrphanShortcutStats(cleaned, removedShortcutIds), removedContactKeys)
}

fun LauncherStateHolder.removeChildFolderFromParent(parentFolderId: String, childFolderId: String) {
    val parent = state.folders[parentFolderId] ?: return
    if (childFolderId !in parent.childFolderIds) return
    val stillInOtherParent = state.folders.values.any { it.id != parentFolderId && childFolderId in it.childFolderIds }
    val stillElsewhere = stillInOtherParent || state.isFolderOnHome(childFolderId) || state.isFolderInDrawer(childFolderId)
    val toDelete = if (!stillElsewhere && childFolderId in state.folders) {
        collectExclusivelyOwnedSubtree(state, childFolderId)
    } else {
        emptySet()
    }
    toDelete.forEach { delId ->
        state.folders[delId]?.widgets?.forEach { safeDeleteWidgetId(it.appWidgetId) }
    }
    update { current ->
        val curParent = current.folders[parentFolderId] ?: return@update current
        var nextFolders = current.folders + (
            parentFolderId to curParent.copy(
                childFolderIds = curParent.childFolderIds.filterNot { it == childFolderId },
                customItemOrder = curParent.customItemOrder.filterNot { it == FolderItemOrderKeys.forFolder(childFolderId) }
            )
        )
        val referencedElsewhere = nextFolders.values.any { childFolderId in it.childFolderIds } ||
            current.isFolderOnHome(childFolderId) ||
            childFolderId in current.drawerFolderIds
        if (!referencedElsewhere && toDelete.isNotEmpty()) {
            removeDeletedFoldersFromState(
                state = current,
                toDelete = toDelete,
                folders = pruneDeletedChildRefs(nextFolders, toDelete)
            )
        } else {
            current.copy(folders = nextFolders)
        }
    }
}

fun LauncherStateHolder.moveChildFolderToHome(
    parentFolderId: String,
    childFolderId: String,
    targetPageIndex: Int,
    preferredBounds: FreeformBounds? = null,
    removeFromParent: Boolean = true
): Boolean {
    if (childFolderId !in state.folders) return false
    val alreadyOnHome = state.isFolderOnHome(childFolderId)
    update { current ->
        var next = current
        if (removeFromParent) {
            val p = next.folders[parentFolderId]
            if (p != null) {
                val childToken = FolderItemOrderKeys.forFolder(childFolderId)
                next = next.copy(
                    folders = next.folders + (
                        parentFolderId to p.copy(
                            childFolderIds = p.childFolderIds.filterNot { it == childFolderId },
                            customItemOrder = p.customItemOrder.filterNot { it == childToken }
                        )
                    )
                )
            }
        }
        if (alreadyOnHome) {
            next
        } else {
            placeFreeformItem(
                current = next,
                targetPageIndex = targetPageIndex,
                preferredBounds = preferredBounds
            ) { bounds ->
                HomeItem.FolderRef(
                    id = UUID.randomUUID().toString(),
                    folderId = childFolderId,
                    freeform = bounds
                )
            }
        }
    }
    return !alreadyOnHome
}

fun LauncherStateHolder.moveChildFolderToDrawer(
    parentFolderId: String,
    childFolderId: String,
    removeFromParent: Boolean = true
): Boolean {
    if (childFolderId !in state.folders) return false
    update { current ->
        var nextFolders = current.folders
        if (removeFromParent) {
            nextFolders[parentFolderId]?.let { p ->
                val childToken = FolderItemOrderKeys.forFolder(childFolderId)
                nextFolders = nextFolders + (
                    parentFolderId to p.copy(
                        childFolderIds = p.childFolderIds.filterNot { it == childFolderId },
                        customItemOrder = p.customItemOrder.filterNot { it == childToken }
                    )
                )
            }
        }
        val nextDrawer = if (childFolderId in current.drawerFolderIds) {
            current.drawerFolderIds
        } else {
            current.drawerFolderIds + childFolderId
        }
        current.copy(
            folders = nextFolders,
            drawerFolderIds = nextDrawer
        )
    }
    return true
}

fun LauncherStateHolder.reconcileInstalledApps(installedApps: List<AppInfo>) {
    if (installedApps.isEmpty()) return
    val next = reconcileInstalledAppsState(state, installedApps) ?: return
    update { next }
}

fun LauncherStateHolder.forgetUninstalledAppInFolder(folderId: String, appKey: String) {
    removeAppFromFolder(folderId, appKey)
}

fun LauncherStateHolder.unlinkFolderFromHome(folderId: String) {
    val stillKeptElsewhere = folderId in state.drawerFolderIds || state.isFolderNestedInAnyParent(folderId)
    val toDelete = if (!stillKeptElsewhere && folderId in state.folders) {
        collectExclusivelyOwnedSubtree(state, folderId)
    } else {
        emptySet()
    }
    toDelete.forEach { delId ->
        state.folders[delId]?.widgets?.forEach { safeDeleteWidgetId(it.appWidgetId) }
    }
    update(pruneEmptyPages = true) { current ->
        val nextPages = current.pages.map { page ->
            page.copy(items = page.items.filterNot { it is HomeItem.FolderRef && (it.folderId == folderId || it.folderId in toDelete) })
        }
        if (toDelete.isEmpty()) {
            current.copy(pages = nextPages)
        } else {
            removeDeletedFoldersFromState(
                state = current,
                toDelete = toDelete,
                pages = nextPages
            )
        }
    }
}

fun LauncherStateHolder.unlinkFolderFromDrawer(folderId: String) {
    if (folderId == SmartFolders.FREQUENT_ID) {
        updateSettings { copy(showFrequentFolderInDrawer = false) }
        return
    }
    if (folderId == SmartFolders.NOTIFICATIONS_ID) {
        updateSettings { copy(showNotificationsFolderInDrawer = false) }
        return
    }
    if (folderId == SmartFolders.OTHER_APPS_ID) {
        updateSettings { copy(showOtherAppsFolderInDrawer = false) }
        return
    }
    val stillKeptElsewhere = state.isFolderOnHome(folderId) || state.isFolderNestedInAnyParent(folderId)
    val toDelete = if (!stillKeptElsewhere && folderId in state.folders) {
        collectExclusivelyOwnedSubtree(state, folderId)
    } else {
        emptySet()
    }
    toDelete.forEach { delId ->
        state.folders[delId]?.widgets?.forEach { safeDeleteWidgetId(it.appWidgetId) }
    }
    update { current ->
        val nextDrawer = current.drawerFolderIds.filterNot { it == folderId || it in toDelete }
        if (toDelete.isEmpty()) {
            current.copy(drawerFolderIds = nextDrawer)
        } else {
            removeDeletedFoldersFromState(
                state = current,
                toDelete = toDelete,
                drawerFolderIds = nextDrawer
            )
        }
    }
}

fun LauncherStateHolder.deleteFolderEverywhere(folderId: String) {
    if (folderId == SmartFolders.FREQUENT_ID) {
        unlinkFolderFromHome(folderId)
        updateSettings { copy(showFrequentFolderInDrawer = false) }
        return
    }
    if (folderId == SmartFolders.NOTIFICATIONS_ID) {
        unlinkFolderFromHome(folderId)
        updateSettings { copy(showNotificationsFolderInDrawer = false) }
        return
    }
    if (folderId == SmartFolders.OTHER_APPS_ID) {
        unlinkFolderFromHome(folderId)
        updateSettings { copy(showOtherAppsFolderInDrawer = false) }
        return
    }
    val toDelete = collectExclusivelyOwnedSubtree(state, folderId)
    toDelete.forEach { delId ->
        state.folders[delId]?.widgets?.forEach { safeDeleteWidgetId(it.appWidgetId) }
    }
    update(pruneEmptyPages = true) { current ->
        val nextPages = current.pages.map { page ->
            page.copy(items = page.items.filterNot { it is HomeItem.FolderRef && it.folderId in toDelete })
        }
        removeDeletedFoldersFromState(
            state = current,
            toDelete = toDelete,
            folders = pruneDeletedChildRefs(current.folders, toDelete),
            pages = nextPages,
            drawerFolderIds = current.drawerFolderIds.filterNot { it in toDelete }
        )
    }
}

private fun pruneDeletedChildRefs(
    folders: Map<String, LauncherFolder>,
    toDelete: Set<String>
): Map<String, LauncherFolder> {
    val deletedOrderTokens = toDelete.mapTo(HashSet()) { FolderItemOrderKeys.forFolder(it) }
    return (folders - toDelete).mapValues { (_, f) ->
        if (f.childFolderIds.any { it in toDelete }) {
            f.copy(
                childFolderIds = f.childFolderIds.filterNot { it in toDelete },
                customItemOrder = f.customItemOrder.filterNot { it in deletedOrderTokens }
            )
        } else {
            f
        }
    }
}

fun LauncherStateHolder.addWidgetToFolder(
    folderId: String,
    appWidgetId: Int,
    heightDp: Int,
    providerComponent: String?
): Boolean {
    if (folderId !in state.folders) return false
    val fw = FolderWidget(
        id = UUID.randomUUID().toString(),
        appWidgetId = appWidgetId,
        heightDp = heightDp.coerceIn(100, 420),
        providerComponent = providerComponent
    )
    var added = false
    update { current ->
        val currentFolder = current.folders[folderId] ?: return@update current
        added = true
        current.copy(
            folders = current.folders + (folderId to currentFolder.copy(widgets = currentFolder.widgets + fw))
        )
    }
    return added
}

fun LauncherStateHolder.updateBoundFolderWidgetId(
    folderId: String,
    folderWidgetId: String,
    newAppWidgetId: Int,
    providerComponent: String?
): Boolean {
    val existing = state.folders[folderId]?.widgets?.firstOrNull { it.id == folderWidgetId }
        ?: return false
    if (existing.appWidgetId != newAppWidgetId) {
        safeDeleteWidgetId(existing.appWidgetId)
    }
    var updated = false
    update { current ->
        val folder = current.folders[folderId] ?: return@update current
        val nextWidgets = folder.widgets.map { fw ->
            if (fw.id == folderWidgetId) {
                updated = true
                fw.copy(
                    appWidgetId = newAppWidgetId,
                    providerComponent = providerComponent ?: fw.providerComponent
                )
            } else {
                fw
            }
        }
        current.copy(folders = current.folders + (folderId to folder.copy(widgets = nextWidgets)))
    }
    return updated
}

fun LauncherStateHolder.resizeFolderWidget(folderId: String, folderWidgetId: String, deltaDp: Int) {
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

fun LauncherStateHolder.removeWidgetFromFolder(folderId: String, folderWidgetId: String) {
    val target = state.folders[folderId]?.widgets?.firstOrNull { it.id == folderWidgetId } ?: return
    safeDeleteWidgetId(target.appWidgetId)
    update { current ->
        val folder = current.folders[folderId] ?: return@update current
        current.copy(
            folders = current.folders + (
                folderId to folder.copy(widgets = folder.widgets.filterNot { it.id == folderWidgetId })
            )
        )
    }
}

fun LauncherStateHolder.moveHomeWidgetToFolder(widgetItemId: String, targetFolderId: String): Boolean {
    if (targetFolderId !in state.folders) return false
    val widget = state.pages.asSequence()
        .flatMap { it.items.asSequence() }
        .filterIsInstance<HomeItem.Widget>()
        .firstOrNull { it.id == widgetItemId } ?: return false

    val folderWidget = FolderWidget(
        id = UUID.randomUUID().toString(),
        appWidgetId = widget.appWidgetId,
        heightDp = widget.freeform.hDp.roundToInt().coerceIn(110, 420),
        providerComponent = widget.providerComponent,
        removePadding = widget.removePadding
    )

    update(pruneEmptyPages = true) { current ->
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

fun LauncherStateHolder.moveFolderWidgetToHome(
    folderId: String,
    folderWidgetId: String,
    targetPageIndex: Int
): Boolean {
    val fw = state.folders[folderId]?.widgets?.firstOrNull { it.id == folderWidgetId } ?: return false

    update { current ->
        val currentFolder = current.folders[folderId] ?: return@update current
        val withoutFolderWidget = current.copy(
            folders = current.folders + (
                folderId to currentFolder.copy(widgets = currentFolder.widgets.filterNot { it.id == folderWidgetId })
            )
        )
        placeFreeformItem(
            current = withoutFolderWidget,
            targetPageIndex = targetPageIndex,
            desiredWFrac = 1f,
            desiredHDp = fw.heightDp.toFloat().coerceIn(FreeformConfig.MIN_WIDGET_H_DP, FreeformConfig.MAX_ITEM_H_DP)
        ) { bounds ->
            HomeItem.Widget(
                id = UUID.randomUUID().toString(),
                appWidgetId = fw.appWidgetId,
                providerComponent = fw.providerComponent,
                removePadding = fw.removePadding,
                freeform = bounds
            )
        }
    }
    return true
}


