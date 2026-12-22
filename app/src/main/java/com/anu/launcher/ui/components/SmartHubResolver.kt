package com.anu.launcher.ui.components

import com.anu.launcher.model.SmartHubDedupScope

import com.anu.launcher.model.HomePage

import com.anu.launcher.model.SmartHubSectionKeys

import com.anu.launcher.model.HomeItem

import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.DrawerPinnedItemKeys
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.MostUsedEntry
import com.anu.launcher.model.SmartHubContainerConfig
import com.anu.launcher.model.SmartHubContainerSource
import com.anu.launcher.model.MostUsedKeys
import com.anu.launcher.model.NewlyInstalledConfig
import com.anu.launcher.model.SmartHubContainerSortMode
import com.anu.launcher.model.SmartHubItemContainer
import com.anu.launcher.model.RecentlyUsedItem
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.ui.screens.DrawerAzPadCell
import com.anu.launcher.ui.screens.buildAzPadGridRowsFromLabels
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.FolderSortMode

internal fun resolveSmartHubItems(
    container: SmartHubItemContainer,
    bridge: SmartHubBridge,
    applyMaxLimit: Boolean = true,
    externalExcludedKeys: Set<String> = emptySet(),
    nowMillis: Long = System.currentTimeMillis()
): List<SmartHubTileItem> {
    val state = bridge.launcherState
    val appsByKey = bridge.appsByKey
    val excludedKeys = HashSet<String>(externalExcludedKeys)
    if (container.excludedItemTokens.isNotEmpty()) {
        excludedKeys.addAll(container.excludedItemTokens)
    }
    if (container.excludeHomeApps) {
        val homePlaced = if (!bridge.homeScreenPlacedItems.isEmpty) {
            bridge.homeScreenPlacedItems
        } else {
            state.homeScreenPlacedItems()
        }
        excludedKeys.addAll(homePlaced.toSmartHubTokens())
    }
    if (container.excludeFolderItems) {
        val includedFolderSet = if (SmartHubContainerSource.FOLDER_CONTENTS in container.sources) {
            container.sourceFolderIds.toSet()
        } else {
            emptySet()
        }
        state.folders.values.forEach { f ->
            if (f.id in includedFolderSet) return@forEach
            f.appKeys.forEach { ak -> excludedKeys.add("app:$ak") }
            f.shortcutIds.forEach { sid -> excludedKeys.add("shortcut:$sid") }
            f.contactLookupKeys.forEach { lk -> excludedKeys.add("contact:$lk") }
            f.childFolderIds.forEach { cid -> excludedKeys.add("folder:$cid") }
        }
    }
    if (container.excludedSources.isNotEmpty()) {
        val tempEx = SmartHubItemContainer(
            id = "__ex_${container.id}",
            title = "",
            sources = container.excludedSources,
            maxItems = 0,
            sortMode = SmartHubContainerSortMode.SOURCE_ORDER
        )
        resolveSmartHubItems(
            container = tempEx,
            bridge = bridge,
            applyMaxLimit = false,
            externalExcludedKeys = emptySet(),
            nowMillis = nowMillis
        ).forEach { excludedKeys.add(it.uniqueKey) }
    }

    val notifiedAppKeys: List<String> = bridge.notifiedAppKeys

    val useSourceSplit = applyMaxLimit && container.sources.size >= 2 && container.sourceMaxItems.isNotEmpty()

    fun collectSourceCandidates(source: SmartHubContainerSource): List<SmartHubTileItem> {
        val localSeen = HashSet<String>()
        val list = mutableListOf<SmartHubTileItem>()
        fun addCandidate(tile: SmartHubTileItem) {
            val typeAllowed = when (tile) {
                is SmartHubTileItem.AppTile -> container.includeApps
                is SmartHubTileItem.ShortcutTile -> container.includeShortcuts
                is SmartHubTileItem.ContactTile -> container.includeContacts
                is SmartHubTileItem.FolderTile -> container.includeFolders
            }
            if (!typeAllowed) return
            if (tile.uniqueKey in excludedKeys) return
            if (localSeen.add(tile.uniqueKey)) {
                list.add(tile)
            }
        }

        when (source) {
            SmartHubContainerSource.PINNED -> {
                for (token in state.orderedPinnedDrawerItemTokens()) {
                    val ak = DrawerPinnedItemKeys.appKeyFrom(token)
                    val sid = DrawerPinnedItemKeys.shortcutIdFrom(token)
                    val lk = DrawerPinnedItemKeys.contactLookupKeyFrom(token)
                    when {
                        ak != null -> appsByKey[ak]?.let { addCandidate(SmartHubTileItem.AppTile(it, isPinned = true)) }
                        sid != null -> state.pinnedShortcuts[sid]?.let { addCandidate(SmartHubTileItem.ShortcutTile(it, isPinned = true)) }
                        lk != null -> state.cachedContacts[lk]?.let { addCandidate(SmartHubTileItem.ContactTile(it, isPinned = true)) }
                    }
                }
            }

            SmartHubContainerSource.MOST_USED -> {
                val excludedAppKeys = if (excludedKeys.isEmpty()) {
                    emptySet()
                } else {
                    excludedKeys.mapNotNullTo(HashSet()) { tok ->
                        tok.takeIf { it.startsWith("app:") }?.removePrefix("app:")
                    }
                }
                val eligibleAppKeys = if (excludedAppKeys.isEmpty()) {
                    appsByKey.keys
                } else {
                    appsByKey.keys - excludedAppKeys
                }
                val nonAppExclusions = (excludedKeys.size - excludedAppKeys.size).coerceAtLeast(0)
                val baseLimit = when {
                    useSourceSplit -> maxOf(container.maxItems, 24) + 12
                    container.sources.size == 1 && container.maxItems > 0 -> container.maxItems
                    container.maxItems > 0 -> container.maxItems + 12
                    else -> 24
                }
                val limit = (baseLimit + nonAppExclusions).coerceAtMost(80)
                val entries = state.topMostUsedEntries(
                    limit = limit,
                    availableAppKeys = eligibleAppKeys,
                    nowMillis = nowMillis,
                    includeApps = container.includeApps,
                    includeShortcuts = container.includeShortcuts,
                    includeContacts = container.includeContacts
                )
                for (entry in entries) {
                    when (entry) {
                        is MostUsedEntry.App -> appsByKey[entry.appKey]?.let {
                            addCandidate(SmartHubTileItem.AppTile(it, isPinned = state.isAppPinnedInDrawer(it.key)))
                        }
                        is MostUsedEntry.Shortcut -> state.pinnedShortcuts[entry.shortcutId]?.let {
                            addCandidate(SmartHubTileItem.ShortcutTile(it, isPinned = state.isShortcutPinnedInDrawer(it.id)))
                        }
                        is MostUsedEntry.Contact -> addCandidate(SmartHubTileItem.ContactTile(entry.contact, isPinned = state.isContactPinnedInDrawer(entry.contact.lookupKey)))
                    }
                }
            }

            SmartHubContainerSource.RECENTLY_USED -> {
                for (recent in state.recentlyUsedItems) {
                    when (recent) {
                        is RecentlyUsedItem.App -> appsByKey[recent.appKey]?.let {
                            addCandidate(SmartHubTileItem.AppTile(it, isPinned = state.isAppPinnedInDrawer(it.key)))
                        }
                        is RecentlyUsedItem.Shortcut -> state.pinnedShortcuts[recent.shortcutId]?.let {
                            addCandidate(SmartHubTileItem.ShortcutTile(it, isPinned = state.isShortcutPinnedInDrawer(it.id)))
                        }
                        is RecentlyUsedItem.Contact -> state.cachedContacts[recent.lookupKey]?.let {
                            addCandidate(SmartHubTileItem.ContactTile(it, isPinned = state.isContactPinnedInDrawer(it.lookupKey)))
                        }
                        is RecentlyUsedItem.Folder -> state.resolveFolder(
                            folderId = recent.folderId,
                            availableAppKeys = appsByKey.keys,
                            notifiedAppKeys = notifiedAppKeys
                        )?.let { folder ->
                            addCandidate(SmartHubTileItem.FolderTile(folder, isLinked = state.isFolderLinked(folder.id)))
                        }
                    }
                }
            }

            SmartHubContainerSource.FOLDERS -> {
                val folderList = buildList {
                    if (container.includeSmartFolders && state.settings.showMostUsedFolderInDrawer) {
                        state.resolveFolder(SmartFolders.MOST_USED_ID, appsByKey.keys)?.let { add(it) }
                    }
                    if (container.includeSmartFolders && state.settings.showNotificationsFolderInDrawer && notifiedAppKeys.isNotEmpty()) {
                        state.resolveFolder(SmartFolders.NOTIFICATIONS_ID, appsByKey.keys, notifiedAppKeys = notifiedAppKeys)?.let { add(it) }
                    }
                    state.drawerFolderIds
                        .asSequence()
                        .filterNot { state.isFolderHiddenInDrawer(it) }
                        .mapNotNull { state.folders[it] }
                        .sortedBy { it.name.lowercase() }
                        .forEach { add(it) }
                    if (container.includeSmartFolders && state.settings.showOtherAppsFolderInDrawer) {
                        state.resolveFolder(
                            SmartFolders.OTHER_APPS_ID,
                            SmartFolders.personalAndCloneAppKeys(appsByKey),
                            nowMillis
                        )?.let { add(it) }
                    }
                }
                for (folder in folderList) {
                    addCandidate(SmartHubTileItem.FolderTile(folder, isLinked = state.isFolderLinked(folder.id)))
                }
            }

            SmartHubContainerSource.FOLDER_CONTENTS -> {
                for (folderId in container.sourceFolderIds) {
                    val folder = state.resolveFolder(
                        folderId = folderId,
                        availableAppKeys = appsByKey.keys,
                        nowMillis = nowMillis,
                        notifiedAppKeys = notifiedAppKeys
                    ) ?: continue
                    val folderTiles = mutableListOf<SmartHubTileItem>()
                    folder.childFolderIds.forEach { childId ->
                        state.resolveFolder(
                            folderId = childId,
                            availableAppKeys = appsByKey.keys,
                            nowMillis = nowMillis,
                            notifiedAppKeys = notifiedAppKeys
                        )?.let { childFolder ->
                            folderTiles.add(
                                SmartHubTileItem.FolderTile(
                                    folder = childFolder,
                                    isLinked = state.isFolderLinked(childFolder.id)
                                )
                            )
                        }
                    }
                    folder.appKeys.forEach { ak ->
                        appsByKey[ak]?.let { app ->
                            folderTiles.add(
                                SmartHubTileItem.AppTile(
                                    app = app,
                                    isPinned = state.isAppPinnedInDrawer(app.key)
                                )
                            )
                        }
                    }
                    folder.shortcutIds.forEach { sid ->
                        state.pinnedShortcuts[sid]?.let { sc ->
                            folderTiles.add(
                                SmartHubTileItem.ShortcutTile(
                                    shortcut = sc,
                                    isPinned = state.isShortcutPinnedInDrawer(sc.id)
                                )
                            )
                        }
                    }
                    folder.contactLookupKeys.forEach { lk ->
                        state.cachedContacts[lk]?.let { c ->
                            folderTiles.add(SmartHubTileItem.ContactTile(c, isPinned = state.isContactPinnedInDrawer(c.lookupKey)))
                        }
                    }
                    val effectiveFolderSort = folder.sortMode ?: state.settings.folderSortMode
                    val orderedFolderTiles = when (effectiveFolderSort) {
                        FolderSortMode.NAME -> folderTiles.sortedBy { it.label.lowercase() }
                        FolderSortMode.USAGE -> folderTiles.sortedWith(
                            compareByDescending<SmartHubTileItem> { tile ->
                                smartHubTileUsageScore(tile, state, nowMillis)
                            }.thenBy { it.label.lowercase() }
                        )
                        FolderSortMode.USER_DEFINED -> {
                            if (folder.customItemOrder.isEmpty()) {
                                folderTiles
                            } else {
                                val orderIdx = HashMap<String, Int>(folder.customItemOrder.size)
                                folder.customItemOrder.forEachIndexed { idx, tok ->
                                    orderIdx.putIfAbsent(tok, idx)
                                }
                                folderTiles.withIndex()
                                    .sortedWith(
                                        compareBy<IndexedValue<SmartHubTileItem>> {
                                            orderIdx[it.value.uniqueKey] ?: Int.MAX_VALUE
                                        }.thenBy { it.index }
                                    )
                                    .map { it.value }
                            }
                        }
                    }
                    orderedFolderTiles.forEach { addCandidate(it) }
                }
            }

            SmartHubContainerSource.NOTIFICATIONS -> {
                for (appKey in notifiedAppKeys) {
                    val app = appsByKey[appKey] ?: continue
                    addCandidate(SmartHubTileItem.AppTile(app, isPinned = state.isAppPinnedInDrawer(app.key)))
                }
            }

            SmartHubContainerSource.NEWLY_INSTALLED -> {
                val newlyInstalled = NewlyInstalledConfig.resolveNewlyInstalledApps(
                    allApps = bridge.allApps,
                    state = state,
                    nowMillis = nowMillis,
                    windowDays = container.newlyInstalledDays
                )
                for (app in newlyInstalled) {
                    addCandidate(SmartHubTileItem.AppTile(app, isPinned = state.isAppPinnedInDrawer(app.key)))
                }
            }

            SmartHubContainerSource.MANUAL -> {
                for (token in container.manualItemTokens) {
                    when {
                        token.startsWith("app:") -> {
                            val appKey = token.removePrefix("app:")
                            appsByKey[appKey]?.let {
                                addCandidate(SmartHubTileItem.AppTile(it, isPinned = state.isAppPinnedInDrawer(it.key)))
                            }
                        }
                        token.startsWith("shortcut:") -> {
                            val sid = token.removePrefix("shortcut:")
                            state.pinnedShortcuts[sid]?.let {
                                addCandidate(SmartHubTileItem.ShortcutTile(it, isPinned = state.isShortcutPinnedInDrawer(it.id)))
                            }
                        }
                        token.startsWith("contact:") -> {
                            val lk = token.removePrefix("contact:")
                            state.cachedContacts[lk]?.let {
                                addCandidate(SmartHubTileItem.ContactTile(it, isPinned = state.isContactPinnedInDrawer(it.lookupKey)))
                            }
                        }
                        token.startsWith("folder:") -> {
                            val fid = token.removePrefix("folder:")
                            state.resolveFolder(
                                folderId = fid,
                                availableAppKeys = appsByKey.keys,
                                notifiedAppKeys = notifiedAppKeys
                            )?.let { folder ->
                                addCandidate(SmartHubTileItem.FolderTile(folder, isLinked = state.isFolderLinked(folder.id)))
                            }
                        }
                    }
                }
            }
        }
        return list
    }

    val seen = HashSet<String>()
    val result = mutableListOf<SmartHubTileItem>()

    if (useSourceSplit) {
        val customOrderIndex = if (
            container.sortMode == SmartHubContainerSortMode.CUSTOM &&
            container.customItemOrder.isNotEmpty()
        ) {
            HashMap<String, Int>(container.customItemOrder.size).apply {
                container.customItemOrder.forEachIndexed { idx, key -> putIfAbsent(key, idx) }
            }
        } else {
            null
        }
        val effectiveQuotas = if (container.maxItems > 0) {
            val currentSum = container.sources.sumOf { (container.sourceMaxItems[it] ?: 0).coerceAtLeast(0) }
            if (currentSum == container.maxItems) {
                container.sourceMaxItems
            } else {
                SmartHubContainerConfig.rescaleSourceSplitToTotal(
                    sources = container.sources,
                    current = container.sourceMaxItems,
                    newTotal = container.maxItems
                )
            }
        } else {
            container.sourceMaxItems
        }

        val selectedBySource = LinkedHashMap<SmartHubContainerSource, MutableList<SmartHubTileItem>>(container.sources.size)
        val overflowBySource = LinkedHashMap<SmartHubContainerSource, MutableList<SmartHubTileItem>>(container.sources.size)
        var totalSelected = 0

        // Pass 1: allocate each source up to its configured quota (deduplicated across earlier sources)
        for (source in container.sources) {
            val rawCandidates = collectSourceCandidates(source)
            val candidates = if (customOrderIndex != null) {
                rawCandidates.withIndex()
                    .sortedWith(
                        compareBy<IndexedValue<SmartHubTileItem>> {
                            customOrderIndex[it.value.uniqueKey] ?: Int.MAX_VALUE
                        }.thenBy { it.index }
                    )
                    .map { it.value }
            } else {
                rawCandidates
            }
            val quota = (effectiveQuotas[source] ?: 0).coerceAtLeast(0)
            val selected = mutableListOf<SmartHubTileItem>()
            val overflow = mutableListOf<SmartHubTileItem>()
            for (tile in candidates) {
                if (tile.uniqueKey in seen) continue
                val withinQuota = if (container.maxItems > 0) {
                    selected.size < quota && totalSelected < container.maxItems
                } else {
                    quota == 0 || selected.size < quota
                }
                if (withinQuota) {
                    seen.add(tile.uniqueKey)
                    selected.add(tile)
                    totalSelected++
                } else {
                    overflow.add(tile)
                }
            }
            selectedBySource[source] = selected
            overflowBySource[source] = overflow
        }

        // Pass 2: if any source had fewer unique items than its quota, backfill remaining slots up to maxItems
        if (container.maxItems > 0 && totalSelected < container.maxItems) {
            for (source in container.sources) {
                if (totalSelected >= container.maxItems) break
                val selected = selectedBySource[source] ?: continue
                val overflow = overflowBySource[source] ?: continue
                for (tile in overflow) {
                    if (totalSelected >= container.maxItems) break
                    if (seen.add(tile.uniqueKey)) {
                        selected.add(tile)
                        totalSelected++
                    }
                }
            }
        }

        for (source in container.sources) {
            selectedBySource[source]?.let { result.addAll(it) }
        }
    } else {
        val needsFullCollectBeforeLimit = container.sortMode != SmartHubContainerSortMode.SOURCE_ORDER || !applyMaxLimit
        for (source in container.sources) {
            if (!needsFullCollectBeforeLimit && container.maxItems > 0 && result.size >= container.maxItems) break
            val candidates = collectSourceCandidates(source)
            for (tile in candidates) {
                if (seen.add(tile.uniqueKey)) {
                    result.add(tile)
                    if (!needsFullCollectBeforeLimit && container.maxItems > 0 && result.size >= container.maxItems) break
                }
            }
        }
    }

    val sorted: List<SmartHubTileItem> = when (container.sortMode) {
        SmartHubContainerSortMode.SOURCE_ORDER -> result
        SmartHubContainerSortMode.NAME_ASC -> result.sortedBy { it.label.lowercase() }
        SmartHubContainerSortMode.NAME_DESC -> result.sortedByDescending { it.label.lowercase() }
        SmartHubContainerSortMode.MOST_USED -> {
            result.sortedWith(
                compareByDescending<SmartHubTileItem> { tile ->
                    smartHubTileUsageScore(tile, state, nowMillis)
                }.thenBy { it.label.lowercase() }
            )
        }
        SmartHubContainerSortMode.CUSTOM -> {
            if (container.customItemOrder.isEmpty()) {
                result
            } else {
                val orderIndex = HashMap<String, Int>(container.customItemOrder.size)
                container.customItemOrder.forEachIndexed { idx, key ->
                    orderIndex.putIfAbsent(key, idx)
                }
                result.withIndex()
                    .sortedWith(
                        compareBy<IndexedValue<SmartHubTileItem>> {
                            orderIndex[it.value.uniqueKey] ?: Int.MAX_VALUE
                        }.thenBy { it.index }
                    )
                    .map { it.value }
            }
        }
    }

    return if (applyMaxLimit && container.maxItems > 0 && sorted.size > container.maxItems) {
        sorted.take(container.maxItems)
    } else {
        sorted
    }
}

private fun smartHubTileUsageScore(
    tile: SmartHubTileItem,
    state: LauncherState,
    nowMs: Long
): Double = when (tile) {
    is SmartHubTileItem.AppTile -> state.usageStats[tile.app.key]?.effectiveScore(nowMs) ?: 0.0
    is SmartHubTileItem.ShortcutTile -> state.usageStats[MostUsedKeys.forShortcut(tile.shortcut.id)]?.effectiveScore(nowMs) ?: 0.0
    is SmartHubTileItem.ContactTile -> state.usageStats[MostUsedKeys.forContact(tile.contact.lookupKey)]?.effectiveScore(nowMs) ?: 0.0
    is SmartHubTileItem.FolderTile -> state.folderUsageScoreRecursive(tile.folder.id, nowMs)
}

internal fun resolveAllSmartHubContainers(
    activeContainers: List<SmartHubItemContainer>,
    bridge: SmartHubBridge,
    nowMillis: Long = System.currentTimeMillis(),
    baseExcludedKeys: Set<String> = emptySet(),
    alwaysExcludeHomeItems: Boolean = false
): Map<String, List<SmartHubTileItem>> {
    if (activeContainers.isEmpty()) return emptyMap()
    val allById = bridge.containers.associateBy { it.id }
    val resolvedCache = LinkedHashMap<String, List<SmartHubTileItem>>()
    val shownAboveKeys = LinkedHashSet<String>()
    val hubLevelExcluded = if (alwaysExcludeHomeItems) {
        val homePlaced = if (!bridge.homeScreenPlacedItems.isEmpty) {
            bridge.homeScreenPlacedItems
        } else {
            bridge.launcherState.homeScreenPlacedItems()
        }
        HashSet<String>(baseExcludedKeys).apply {
            addAll(homePlaced.toSmartHubTokens())
        }
    } else {
        baseExcludedKeys
    }

    fun resolveForReference(containerId: String, visiting: MutableSet<String>): List<SmartHubTileItem> {
        resolvedCache[containerId]?.let { return it }
        if (!visiting.add(containerId)) return emptyList()
        val target = allById[containerId] ?: return emptyList()
        val extExcluded = HashSet<String>(hubLevelExcluded)
        target.excludedContainerIds.forEach { refId ->
            if (refId != containerId) {
                resolveForReference(refId, visiting).forEach { extExcluded.add(it.uniqueKey) }
            }
        }
        val items = resolveSmartHubItems(
            container = target,
            bridge = bridge,
            applyMaxLimit = true,
            externalExcludedKeys = extExcluded,
            nowMillis = nowMillis
        )
        visiting.remove(containerId)
        return items
    }

    activeContainers.forEach { container ->
        val extExcluded = HashSet<String>(hubLevelExcluded)
        if (container.excludeShownAbove) {
            extExcluded.addAll(shownAboveKeys)
        }
        if (container.excludedContainerIds.isNotEmpty()) {
            val visiting = hashSetOf(container.id)
            container.excludedContainerIds.forEach { refId ->
                if (refId != container.id) {
                    val refItems = resolvedCache[refId] ?: resolveForReference(refId, visiting)
                    refItems.forEach { extExcluded.add(it.uniqueKey) }
                }
            }
        }
        val items = resolveSmartHubItems(
            container = container,
            bridge = bridge,
            applyMaxLimit = true,
            externalExcludedKeys = extExcluded,
            nowMillis = nowMillis
        )
        resolvedCache[container.id] = items
        items.forEach { shownAboveKeys.add(it.uniqueKey) }
    }
    return resolvedCache
}

/**
 * Resolves the set of item tokens (`app:...`, `shortcut:...`, `contact:...`, `folder:...`)
 * already shown in Smart Hubs positioned earlier in reading order (row, then col) on the same page.
 */
internal fun resolveEarlierHubExcludedTokens(
    targetHub: HomeItem.SmartHub,
    pageSmartHubs: List<HomeItem.SmartHub>,
    bridge: SmartHubBridge,
    nowMillis: Long = System.currentTimeMillis(),
    allPages: List<HomePage> = emptyList(),
    targetPageIndex: Int = 0
): Set<String> {
    val scope = targetHub.effectiveDedupScope
    if (scope == SmartHubDedupScope.OFF) return emptySet()
    val candidateEntries: List<Pair<Int, HomeItem.SmartHub>> = when (scope) {
        SmartHubDedupScope.OFF -> emptyList()
        SmartHubDedupScope.SAME_PAGE -> pageSmartHubs.map { targetPageIndex to it }
        SmartHubDedupScope.ALL_PAGES -> {
            if (allPages.isNotEmpty()) {
                buildList {
                    allPages.forEachIndexed { pIdx, p ->
                        p.items.filterIsInstance<HomeItem.SmartHub>().forEach { add(pIdx to it) }
                    }
                }
            } else {
                pageSmartHubs.map { targetPageIndex to it }
            }
        }
    }
    if (candidateEntries.size < 2) return emptySet()
    val orderedHubs = candidateEntries.sortedWith(
        compareBy<Pair<Int, HomeItem.SmartHub>> { it.second.dedupPriority.rank }
            .thenBy { it.first }
            .thenBy { it.second.row }
            .thenBy { it.second.col }
            .thenBy { it.second.id }
    )
    val accumulated = LinkedHashSet<String>()
    val globalOrder = bridge.launcherState.settings.smartHubSectionOrder
    for ((_, hub) in orderedHubs) {
        if (hub.id == targetHub.id) break
        val disabled = hub.disabledSectionTokens
        val rawContainers = (hub.enabledContainerIdsOverride?.let { ids ->
            val idSet = ids.toSet()
            bridge.containers.filter { it.id in idSet }
        } ?: bridge.containers.filter { it.enabled })
            .filterNot { SmartHubSectionKeys.forContainer(it.id) in disabled }
        val rawWidgets = (hub.enabledHubWidgetIdsOverride?.let { ids ->
            val idSet = ids.toSet()
            bridge.smartHubWidgets.filter { it.id in idSet }
        } ?: bridge.smartHubWidgets.filter { it.enabled })
            .filterNot { SmartHubSectionKeys.forWidget(it.id) in disabled }
        val rawBuiltins = (hub.enabledBuiltinIdsOverride?.let { ids ->
            val idSet = ids.toSet()
            bridge.smartHubBuiltins.filter { it.id in idSet }
        } ?: bridge.smartHubBuiltins.filter { it.enabled })
            .filterNot { SmartHubSectionKeys.forBuiltin(it.id) in disabled }
        val sectionTokens = SmartHubSectionKeys.sanitizeOrder(
            rawOrder = hub.sectionOrderOverride ?: globalOrder,
            containerIds = rawContainers.map { it.id },
            widgetIds = rawWidgets.map { it.id },
            builtinIds = rawBuiltins.map { it.id }
        )
        val containersById = rawContainers.associateBy { it.id }
        val activeContainers = sectionTokens.mapNotNull { tok ->
            SmartHubSectionKeys.containerIdFrom(tok)?.let { containersById[it] }
        }
        val hubBaseExcluded = if (hub.effectiveDedupScope != SmartHubDedupScope.OFF) accumulated.toSet() else emptySet()
        val resolved = resolveAllSmartHubContainers(
            activeContainers = activeContainers,
            bridge = bridge,
            nowMillis = nowMillis,
            baseExcludedKeys = hubBaseExcluded,
            alwaysExcludeHomeItems = hub.hideHomeItems
        )
        resolved.values.forEach { tiles ->
            tiles.forEach { tile -> accumulated.add(tile.uniqueKey) }
        }
        rawWidgets.forEach { hw ->
            hw.canvasIcons.forEach { icon -> accumulated.add(icon.token) }
        }
    }
    return accumulated
}

internal fun buildSmartHubAzPadRows(
    state: LauncherState,
    allApps: List<AppInfo>
): List<List<DrawerAzPadCell>> {
    val shortcutIds = LinkedHashSet<String>().apply {
        addAll(state.drawerShortcutIds)
        addAll(state.pinnedDrawerShortcutIds)
        state.folders.values.forEach { addAll(it.shortcutIds) }
    }
    val contactKeys = LinkedHashSet<String>().apply {
        addAll(state.drawerContactLookupKeys)
        addAll(state.pinnedDrawerContactLookupKeys)
        state.folders.values.forEach { addAll(it.contactLookupKeys) }
    }
    val labels = buildList {
        allApps.forEach { if (!state.isAppHiddenInDrawer(it.key)) add(it.label) }
        shortcutIds.forEach { sid ->
            if (!state.isShortcutHiddenInDrawer(sid)) {
                state.pinnedShortcuts[sid]?.label?.let { add(it) }
            }
        }
        contactKeys.forEach { lk ->
            if (!state.isContactHiddenInDrawer(lk)) {
                state.cachedContacts[lk]?.displayName?.let { add(it) }
            }
        }
    }
    return buildAzPadGridRowsFromLabels(labels)
}

internal fun resolveSmartHubTileForToken(
    token: String,
    bridge: SmartHubBridge
): SmartHubTileItem? {
    val state = bridge.launcherState
    return when {
        token.startsWith("app:") -> {
            val appKey = token.removePrefix("app:")
            bridge.appsByKey[appKey]?.let {
                SmartHubTileItem.AppTile(it, isPinned = state.isAppPinnedInDrawer(it.key))
            }
        }
        token.startsWith("shortcut:") -> {
            val sid = token.removePrefix("shortcut:")
            state.pinnedShortcuts[sid]?.let {
                SmartHubTileItem.ShortcutTile(it, isPinned = state.isShortcutPinnedInDrawer(it.id))
            }
        }
        token.startsWith("contact:") -> {
            val lk = token.removePrefix("contact:")
            state.cachedContacts[lk]?.let {
                SmartHubTileItem.ContactTile(it, isPinned = state.isContactPinnedInDrawer(it.lookupKey))
            }
        }
        token.startsWith("folder:") -> {
            val fid = token.removePrefix("folder:")
            state.resolveFolder(
                folderId = fid,
                availableAppKeys = bridge.appsByKey.keys,
                notifiedAppKeys = bridge.notifiedAppKeys
            )?.let { folder ->
                SmartHubTileItem.FolderTile(folder, isLinked = state.isFolderLinked(folder.id))
            }
        }
        else -> null
    }
}

internal fun smartHubChipBadgeInfo(
    tile: SmartHubTileItem,
    state: LauncherState,
    badgesByPackage: Map<String, NotificationBadgeInfo>
): NotificationBadgeInfo? = when (tile) {
    is SmartHubTileItem.AppTile -> badgesByPackage[tile.app.notificationBadgeKey]
    is SmartHubTileItem.ShortcutTile -> if (LauncherBuiltinShortcuts.isAllNotifications(tile.shortcut)) {
        aggregateAllNotificationsBadge(badgesByPackage)
    } else {
        null
    }
    is SmartHubTileItem.FolderTile -> aggregateFolderNotificationBadge(
        folder = tile.folder,
        allFolders = state.folders,
        badgesByPackage = badgesByPackage
    )
    else -> null
}
