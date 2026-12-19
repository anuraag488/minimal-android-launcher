package com.anu.launcher.ui.components

import androidx.compose.foundation.layout.size
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.DrawerPinnedItemKeys
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.MostUsedEntry
import com.anu.launcher.model.NotificationCardContainerConfig
import com.anu.launcher.model.NotificationCardContainerSource
import com.anu.launcher.model.MostUsedKeys
import com.anu.launcher.model.NewlyInstalledConfig
import com.anu.launcher.model.NotificationCardContainerSortMode
import com.anu.launcher.model.NotificationCardItemContainer
import com.anu.launcher.model.RecentSearchItem
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.ui.screens.DrawerAzPadCell
import com.anu.launcher.ui.screens.buildAzPadGridRowsFromLabels
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.FolderSortMode

internal fun resolveQuickHubItems(
    container: NotificationCardItemContainer,
    bridge: NotificationCardQuickHubBridge,
    applyMaxLimit: Boolean = true,
    externalExcludedKeys: Set<String> = emptySet(),
    nowMillis: Long = System.currentTimeMillis()
): List<QuickHubTileItem> {
    val state = bridge.launcherState
    val appsByKey = bridge.appsByKey
    val excludedKeys = HashSet<String>(externalExcludedKeys)
    if (container.excludedItemTokens.isNotEmpty()) {
        excludedKeys.addAll(container.excludedItemTokens)
    }
    if (container.excludeHomeApps) {
        state.homeScreenAppKeys().forEach { ak -> excludedKeys.add("app:$ak") }
    }
    if (container.excludeFolderItems) {
        val includedFolderSet = if (NotificationCardContainerSource.FOLDER_CONTENTS in container.sources) {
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
        val tempEx = NotificationCardItemContainer(
            id = "__ex_${container.id}",
            title = "",
            sources = container.excludedSources,
            maxItems = 0,
            sortMode = NotificationCardContainerSortMode.SOURCE_ORDER
        )
        resolveQuickHubItems(
            container = tempEx,
            bridge = bridge,
            applyMaxLimit = false,
            externalExcludedKeys = emptySet(),
            nowMillis = nowMillis
        ).forEach { excludedKeys.add(it.uniqueKey) }
    }

    val notifiedAppKeys: List<String> = bridge.notifiedAppKeys

    val useSourceSplit = applyMaxLimit && container.sources.size >= 2 && container.sourceMaxItems.isNotEmpty()

    fun collectSourceCandidates(source: NotificationCardContainerSource): List<QuickHubTileItem> {
        val localSeen = HashSet<String>()
        val list = mutableListOf<QuickHubTileItem>()
        fun addCandidate(tile: QuickHubTileItem) {
            val typeAllowed = when (tile) {
                is QuickHubTileItem.AppTile -> container.includeApps
                is QuickHubTileItem.ShortcutTile -> container.includeShortcuts
                is QuickHubTileItem.ContactTile -> container.includeContacts
                is QuickHubTileItem.FolderTile -> container.includeFolders
            }
            if (!typeAllowed) return
            if (tile.uniqueKey in excludedKeys) return
            if (localSeen.add(tile.uniqueKey)) {
                list.add(tile)
            }
        }

        when (source) {
            NotificationCardContainerSource.PINNED -> {
                for (token in state.orderedPinnedDrawerItemTokens()) {
                    val ak = DrawerPinnedItemKeys.appKeyFrom(token)
                    val sid = DrawerPinnedItemKeys.shortcutIdFrom(token)
                    when {
                        ak != null -> appsByKey[ak]?.let { addCandidate(QuickHubTileItem.AppTile(it, isPinned = true)) }
                        sid != null -> state.pinnedShortcuts[sid]?.let { addCandidate(QuickHubTileItem.ShortcutTile(it, isPinned = true)) }
                    }
                }
            }

            NotificationCardContainerSource.MOST_USED -> {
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
                            addCandidate(QuickHubTileItem.AppTile(it, isPinned = state.isAppPinnedInDrawer(it.key)))
                        }
                        is MostUsedEntry.Shortcut -> state.pinnedShortcuts[entry.shortcutId]?.let {
                            addCandidate(QuickHubTileItem.ShortcutTile(it, isPinned = state.isShortcutPinnedInDrawer(it.id)))
                        }
                        is MostUsedEntry.Contact -> addCandidate(QuickHubTileItem.ContactTile(entry.contact))
                    }
                }
            }

            NotificationCardContainerSource.RECENT_SEARCHES -> {
                for (recent in state.recentSearchItems) {
                    when (recent) {
                        is RecentSearchItem.App -> appsByKey[recent.appKey]?.let {
                            addCandidate(QuickHubTileItem.AppTile(it, isPinned = state.isAppPinnedInDrawer(it.key)))
                        }
                        is RecentSearchItem.Shortcut -> state.pinnedShortcuts[recent.shortcutId]?.let {
                            addCandidate(QuickHubTileItem.ShortcutTile(it, isPinned = state.isShortcutPinnedInDrawer(it.id)))
                        }
                        is RecentSearchItem.Contact -> state.cachedContacts[recent.lookupKey]?.let {
                            addCandidate(QuickHubTileItem.ContactTile(it))
                        }
                        is RecentSearchItem.Folder -> state.resolveFolder(
                            folderId = recent.folderId,
                            availableAppKeys = appsByKey.keys,
                            notifiedAppKeys = notifiedAppKeys
                        )?.let { folder ->
                            addCandidate(QuickHubTileItem.FolderTile(folder, isLinked = state.isFolderLinked(folder.id)))
                        }
                    }
                }
            }

            NotificationCardContainerSource.FOLDERS -> {
                val folderList = buildList {
                    if (state.settings.showMostUsedFolderInDrawer) {
                        state.resolveFolder(SmartFolders.MOST_USED_ID, appsByKey.keys)?.let { add(it) }
                    }
                    if (state.settings.showNotificationsFolderInDrawer && notifiedAppKeys.isNotEmpty()) {
                        state.resolveFolder(SmartFolders.NOTIFICATIONS_ID, appsByKey.keys, notifiedAppKeys = notifiedAppKeys)?.let { add(it) }
                    }
                    state.drawerFolderIds
                        .asSequence()
                        .filterNot { state.isFolderHiddenInDrawer(it) }
                        .mapNotNull { state.folders[it] }
                        .sortedBy { it.name.lowercase() }
                        .forEach { add(it) }
                }
                for (folder in folderList) {
                    addCandidate(QuickHubTileItem.FolderTile(folder, isLinked = state.isFolderLinked(folder.id)))
                }
            }

            NotificationCardContainerSource.FOLDER_CONTENTS -> {
                for (folderId in container.sourceFolderIds) {
                    val folder = state.resolveFolder(
                        folderId = folderId,
                        availableAppKeys = appsByKey.keys,
                        nowMillis = nowMillis,
                        notifiedAppKeys = notifiedAppKeys
                    ) ?: continue
                    val folderTiles = mutableListOf<QuickHubTileItem>()
                    folder.childFolderIds.forEach { childId ->
                        state.resolveFolder(
                            folderId = childId,
                            availableAppKeys = appsByKey.keys,
                            nowMillis = nowMillis,
                            notifiedAppKeys = notifiedAppKeys
                        )?.let { childFolder ->
                            folderTiles.add(
                                QuickHubTileItem.FolderTile(
                                    folder = childFolder,
                                    isLinked = state.isFolderLinked(childFolder.id)
                                )
                            )
                        }
                    }
                    folder.appKeys.forEach { ak ->
                        appsByKey[ak]?.let { app ->
                            folderTiles.add(
                                QuickHubTileItem.AppTile(
                                    app = app,
                                    isPinned = state.isAppPinnedInDrawer(app.key)
                                )
                            )
                        }
                    }
                    folder.shortcutIds.forEach { sid ->
                        state.pinnedShortcuts[sid]?.let { sc ->
                            folderTiles.add(
                                QuickHubTileItem.ShortcutTile(
                                    shortcut = sc,
                                    isPinned = state.isShortcutPinnedInDrawer(sc.id)
                                )
                            )
                        }
                    }
                    folder.contactLookupKeys.forEach { lk ->
                        state.cachedContacts[lk]?.let { c ->
                            folderTiles.add(QuickHubTileItem.ContactTile(c))
                        }
                    }
                    val effectiveFolderSort = folder.sortMode ?: state.settings.folderSortMode
                    val orderedFolderTiles = when (effectiveFolderSort) {
                        FolderSortMode.NAME -> folderTiles.sortedBy { it.label.lowercase() }
                        FolderSortMode.USAGE -> folderTiles.sortedWith(
                            compareByDescending<QuickHubTileItem> { tile ->
                                quickHubTileUsageScore(tile, state, nowMillis)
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
                                        compareBy<IndexedValue<QuickHubTileItem>> {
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

            NotificationCardContainerSource.NOTIFICATIONS -> {
                for (appKey in notifiedAppKeys) {
                    val app = appsByKey[appKey] ?: continue
                    addCandidate(QuickHubTileItem.AppTile(app, isPinned = state.isAppPinnedInDrawer(app.key)))
                }
            }

            NotificationCardContainerSource.NEWLY_INSTALLED -> {
                val newlyInstalled = NewlyInstalledConfig.resolveNewlyInstalledApps(
                    allApps = bridge.allApps,
                    state = state,
                    nowMillis = nowMillis
                )
                for (app in newlyInstalled) {
                    addCandidate(QuickHubTileItem.AppTile(app, isPinned = state.isAppPinnedInDrawer(app.key)))
                }
            }

            NotificationCardContainerSource.MANUAL -> {
                for (token in container.manualItemTokens) {
                    when {
                        token.startsWith("app:") -> {
                            val appKey = token.removePrefix("app:")
                            appsByKey[appKey]?.let {
                                addCandidate(QuickHubTileItem.AppTile(it, isPinned = state.isAppPinnedInDrawer(it.key)))
                            }
                        }
                        token.startsWith("shortcut:") -> {
                            val sid = token.removePrefix("shortcut:")
                            state.pinnedShortcuts[sid]?.let {
                                addCandidate(QuickHubTileItem.ShortcutTile(it, isPinned = state.isShortcutPinnedInDrawer(it.id)))
                            }
                        }
                        token.startsWith("contact:") -> {
                            val lk = token.removePrefix("contact:")
                            state.cachedContacts[lk]?.let { addCandidate(QuickHubTileItem.ContactTile(it)) }
                        }
                        token.startsWith("folder:") -> {
                            val fid = token.removePrefix("folder:")
                            state.resolveFolder(
                                folderId = fid,
                                availableAppKeys = appsByKey.keys,
                                notifiedAppKeys = notifiedAppKeys
                            )?.let { folder ->
                                addCandidate(QuickHubTileItem.FolderTile(folder, isLinked = state.isFolderLinked(folder.id)))
                            }
                        }
                    }
                }
            }
        }
        return list
    }

    val seen = HashSet<String>()
    val result = mutableListOf<QuickHubTileItem>()

    if (useSourceSplit) {
        val customOrderIndex = if (
            container.sortMode == NotificationCardContainerSortMode.CUSTOM &&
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
                NotificationCardContainerConfig.rescaleSourceSplitToTotal(
                    sources = container.sources,
                    current = container.sourceMaxItems,
                    newTotal = container.maxItems
                )
            }
        } else {
            container.sourceMaxItems
        }

        val selectedBySource = LinkedHashMap<NotificationCardContainerSource, MutableList<QuickHubTileItem>>(container.sources.size)
        val overflowBySource = LinkedHashMap<NotificationCardContainerSource, MutableList<QuickHubTileItem>>(container.sources.size)
        var totalSelected = 0

        // Pass 1: allocate each source up to its configured quota (deduplicated across earlier sources)
        for (source in container.sources) {
            val rawCandidates = collectSourceCandidates(source)
            val candidates = if (customOrderIndex != null) {
                rawCandidates.withIndex()
                    .sortedWith(
                        compareBy<IndexedValue<QuickHubTileItem>> {
                            customOrderIndex[it.value.uniqueKey] ?: Int.MAX_VALUE
                        }.thenBy { it.index }
                    )
                    .map { it.value }
            } else {
                rawCandidates
            }
            val quota = (effectiveQuotas[source] ?: 0).coerceAtLeast(0)
            val selected = mutableListOf<QuickHubTileItem>()
            val overflow = mutableListOf<QuickHubTileItem>()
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
        val needsFullCollectBeforeLimit = container.sortMode != NotificationCardContainerSortMode.SOURCE_ORDER || !applyMaxLimit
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

    val sorted: List<QuickHubTileItem> = when (container.sortMode) {
        NotificationCardContainerSortMode.SOURCE_ORDER -> result
        NotificationCardContainerSortMode.NAME_ASC -> result.sortedBy { it.label.lowercase() }
        NotificationCardContainerSortMode.NAME_DESC -> result.sortedByDescending { it.label.lowercase() }
        NotificationCardContainerSortMode.MOST_USED -> {
            result.sortedWith(
                compareByDescending<QuickHubTileItem> { tile ->
                    quickHubTileUsageScore(tile, state, nowMillis)
                }.thenBy { it.label.lowercase() }
            )
        }
        NotificationCardContainerSortMode.CUSTOM -> {
            if (container.customItemOrder.isEmpty()) {
                result
            } else {
                val orderIndex = HashMap<String, Int>(container.customItemOrder.size)
                container.customItemOrder.forEachIndexed { idx, key ->
                    orderIndex.putIfAbsent(key, idx)
                }
                result.withIndex()
                    .sortedWith(
                        compareBy<IndexedValue<QuickHubTileItem>> {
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

private fun quickHubTileUsageScore(
    tile: QuickHubTileItem,
    state: LauncherState,
    nowMs: Long
): Double = when (tile) {
    is QuickHubTileItem.AppTile -> state.appUsageStats[tile.app.key]?.effectiveScore(nowMs) ?: 0.0
    is QuickHubTileItem.ShortcutTile -> state.appUsageStats[MostUsedKeys.forShortcut(tile.shortcut.id)]?.effectiveScore(nowMs) ?: 0.0
    is QuickHubTileItem.ContactTile -> state.appUsageStats[MostUsedKeys.forContact(tile.contact.lookupKey)]?.effectiveScore(nowMs) ?: 0.0
    is QuickHubTileItem.FolderTile -> state.folderUsageScoreRecursive(tile.folder.id, nowMs)
}

internal fun resolveAllQuickHubContainers(
    activeContainers: List<NotificationCardItemContainer>,
    bridge: NotificationCardQuickHubBridge,
    nowMillis: Long = System.currentTimeMillis()
): Map<String, List<QuickHubTileItem>> {
    if (activeContainers.isEmpty()) return emptyMap()
    val allById = bridge.containers.associateBy { it.id }
    val resolvedCache = LinkedHashMap<String, List<QuickHubTileItem>>()
    val shownAboveKeys = LinkedHashSet<String>()

    fun resolveForReference(containerId: String, visiting: MutableSet<String>): List<QuickHubTileItem> {
        resolvedCache[containerId]?.let { return it }
        if (!visiting.add(containerId)) return emptyList()
        val target = allById[containerId] ?: return emptyList()
        val extExcluded = HashSet<String>()
        target.excludedContainerIds.forEach { refId ->
            if (refId != containerId) {
                resolveForReference(refId, visiting).forEach { extExcluded.add(it.uniqueKey) }
            }
        }
        val items = resolveQuickHubItems(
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
        val extExcluded = HashSet<String>()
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
        val items = resolveQuickHubItems(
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

internal fun buildNotificationCardAzPadRows(
    state: LauncherState,
    allApps: List<AppInfo>
): List<List<DrawerAzPadCell>> {
    val shortcutIds = LinkedHashSet<String>().apply {
        addAll(state.drawerShortcutIds)
        state.folders.values.forEach { addAll(it.shortcutIds) }
    }
    val contactKeys = LinkedHashSet<String>().apply {
        addAll(state.drawerContactLookupKeys)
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

internal fun resolveQuickHubTileForToken(
    token: String,
    bridge: NotificationCardQuickHubBridge
): QuickHubTileItem? {
    val state = bridge.launcherState
    return when {
        token.startsWith("app:") -> {
            val appKey = token.removePrefix("app:")
            bridge.appsByKey[appKey]?.let {
                QuickHubTileItem.AppTile(it, isPinned = state.isAppPinnedInDrawer(it.key))
            }
        }
        token.startsWith("shortcut:") -> {
            val sid = token.removePrefix("shortcut:")
            state.pinnedShortcuts[sid]?.let {
                QuickHubTileItem.ShortcutTile(it, isPinned = state.isShortcutPinnedInDrawer(it.id))
            }
        }
        token.startsWith("contact:") -> {
            val lk = token.removePrefix("contact:")
            state.cachedContacts[lk]?.let { QuickHubTileItem.ContactTile(it) }
        }
        token.startsWith("folder:") -> {
            val fid = token.removePrefix("folder:")
            state.resolveFolder(
                folderId = fid,
                availableAppKeys = bridge.appsByKey.keys,
                notifiedAppKeys = bridge.notifiedAppKeys
            )?.let { folder ->
                QuickHubTileItem.FolderTile(folder, isLinked = state.isFolderLinked(folder.id))
            }
        }
        else -> null
    }
}

internal fun quickHubChipBadgeInfo(
    tile: QuickHubTileItem,
    state: LauncherState,
    badgesByPackage: Map<String, NotificationBadgeInfo>
): NotificationBadgeInfo? = when (tile) {
    is QuickHubTileItem.AppTile -> badgesByPackage[tile.app.notificationBadgeKey]
    is QuickHubTileItem.ShortcutTile -> if (LauncherBuiltinShortcuts.isAllNotifications(tile.shortcut)) {
        aggregateAllNotificationsBadge(badgesByPackage)
    } else {
        null
    }
    is QuickHubTileItem.FolderTile -> aggregateFolderNotificationBadge(
        folder = tile.folder,
        allFolders = state.folders,
        badgesByPackage = badgesByPackage
    )
    else -> null
}
