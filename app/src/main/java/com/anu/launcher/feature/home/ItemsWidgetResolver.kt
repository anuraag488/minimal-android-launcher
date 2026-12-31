package com.anu.launcher.feature.home





import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.anu.launcher.core.ui.LocalIsLauncherStarted
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.BuiltinWidgetType
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.DrawerPinnedItemKeys
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.FrequentEntry
import com.anu.launcher.model.ItemsWidgetDefaults
import com.anu.launcher.model.ItemsWidgetSource
import com.anu.launcher.model.UsageKeys
import com.anu.launcher.model.NewlyInstalledConfig
import com.anu.launcher.model.ItemsWidgetSortMode
import com.anu.launcher.model.ItemsWidgetConfig
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.FolderSortMode
import kotlin.math.ln
import kotlin.math.pow

internal fun resolveItemsWidgetTiles(
    container: ItemsWidgetConfig,
    bridge: BuiltinWidgetBridge,
    applyMaxLimit: Boolean = true,
    externalExcludedKeys: Set<String> = emptySet(),
    nowMillis: Long = System.currentTimeMillis(),
    visitedWidgetIds: Set<String> = emptySet(),
    resolvedMemo: MutableMap<String, List<ItemsWidgetTile>> = HashMap()
): List<ItemsWidgetTile> {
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
        excludedKeys.addAll(homePlaced.toItemsWidgetTokens())
    }
    if (container.excludeFolderItems) {
        val includedFolderSet = if (ItemsWidgetSource.FOLDER_CONTENTS in container.sources) {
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
    val nextVisited = visitedWidgetIds + container.id
    if (container.excludedContainerIds.isNotEmpty()) {
        val targetIds = container.excludedContainerIds.filterTo(HashSet()) { it !in nextVisited }
        if (targetIds.isNotEmpty()) {
            val candidateConfigs = buildList {
                state.pages.forEach { page ->
                    page.items.forEach { item ->
                        val widgetCfg = (item as? HomeItem.BuiltinWidget)
                            ?.takeIf { it.type == BuiltinWidgetType.ITEMS }
                            ?.itemsConfig
                        if (widgetCfg != null) add(widgetCfg)
                    }
                }
                state.folders.values.forEach { f ->
                    f.dynamicConfig?.let { add(it) }
                }
            }.distinctBy { it.id }
            candidateConfigs.forEach { otherCfg ->
                if (otherCfg.id in targetIds) {
                        val otherTiles = resolvedMemo.getOrPut(otherCfg.id) {
                            resolveItemsWidgetTiles(
                                container = otherCfg,
                                bridge = bridge,
                                applyMaxLimit = true,
                                externalExcludedKeys = emptySet(),
                                nowMillis = nowMillis,
                                visitedWidgetIds = nextVisited,
                                resolvedMemo = resolvedMemo
                            )
                        }
                    otherTiles.forEach { excludedKeys.add(it.uniqueKey) }
                }
            }
        }
    }
    if (container.excludedSources.isNotEmpty()) {
        val tempEx = ItemsWidgetConfig(
            id = "__ex_${container.id}",
            title = "",
            sources = container.excludedSources,
            maxItems = 0,
            sortMode = ItemsWidgetSortMode.SOURCE_ORDER
        )
        resolveItemsWidgetTiles(
            container = tempEx,
            bridge = bridge,
            applyMaxLimit = false,
            externalExcludedKeys = emptySet(),
            nowMillis = nowMillis,
            visitedWidgetIds = nextVisited,
            resolvedMemo = resolvedMemo
        ).forEach { excludedKeys.add(it.uniqueKey) }
    }

    val notifiedAppKeys: List<String> = bridge.notifiedAppKeys

    val useSourceSplit = applyMaxLimit && container.sources.size >= 2 && container.sourceMaxItems.isNotEmpty()
    val usePerSourceSort = container.sortMode == ItemsWidgetSortMode.SOURCE_ORDER &&
        container.sources.size >= 2 &&
        container.sourceSortModes.isNotEmpty()

    fun effectiveSortForSource(source: ItemsWidgetSource): ItemsWidgetSortMode =
        if (usePerSourceSort) {
            container.sourceSortModes[source]
                ?.takeIf { it != ItemsWidgetSortMode.CUSTOM }
                ?: ItemsWidgetSortMode.SOURCE_ORDER
        } else {
            ItemsWidgetSortMode.SOURCE_ORDER
        }

    fun collectSourceCandidates(source: ItemsWidgetSource): List<ItemsWidgetTile> {
        val localSeen = HashSet<String>()
        val list = mutableListOf<ItemsWidgetTile>()
        fun addCandidate(tile: ItemsWidgetTile) {
            val typeAllowed = when (tile) {
                is ItemsWidgetTile.AppTile -> container.includeApps
                is ItemsWidgetTile.ShortcutTile -> container.includeShortcuts
                is ItemsWidgetTile.ContactTile -> container.includeContacts
                is ItemsWidgetTile.FolderTile -> container.includeFolders
            }
            if (!typeAllowed || tile.uniqueKey in excludedKeys) return
            if (localSeen.add(tile.uniqueKey)) list.add(tile)
        }
        fun appTileOf(app: AppInfo) = ItemsWidgetTile.AppTile(app, isPinned = state.isAppPinnedInDrawer(app.key))
        fun shortcutTileOf(sc: PinnedShortcut) = ItemsWidgetTile.ShortcutTile(sc, isPinned = state.isShortcutPinnedInDrawer(sc.id))
        fun contactTileOf(c: CachedContact) = ItemsWidgetTile.ContactTile(c, isPinned = state.isContactPinnedInDrawer(c.lookupKey))
        fun folderTileOf(f: LauncherFolder) = ItemsWidgetTile.FolderTile(f, isLinked = state.isFolderLinked(f.id))
        fun resolveCandidateFolder(fid: String) = state.resolveFolder(fid, appsByKey.keys, nowMillis, notifiedAppKeys)

        when (source) {
            ItemsWidgetSource.PINNED -> {
                for (token in state.orderedPinnedDrawerItemTokens()) {
                    val ak = DrawerPinnedItemKeys.appKeyFrom(token)
                    val sid = DrawerPinnedItemKeys.shortcutIdFrom(token)
                    val lk = DrawerPinnedItemKeys.contactLookupKeyFrom(token)
                    when {
                        ak != null -> appsByKey[ak]?.let { addCandidate(ItemsWidgetTile.AppTile(it, isPinned = true)) }
                        sid != null -> state.pinnedShortcuts[sid]?.let { addCandidate(ItemsWidgetTile.ShortcutTile(it, isPinned = true)) }
                        lk != null -> state.cachedContacts[lk]?.let { addCandidate(ItemsWidgetTile.ContactTile(it, isPinned = true)) }
                    }
                }
            }

            ItemsWidgetSource.FREQUENT -> {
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
                val frequentEffectiveSort = if (container.sortMode == ItemsWidgetSortMode.SOURCE_ORDER) {
                    effectiveSortForSource(ItemsWidgetSource.FREQUENT)
                } else {
                    container.sortMode
                }
                val baseLimit = when {
                    frequentEffectiveSort == ItemsWidgetSortMode.FRECENCY ||
                        frequentEffectiveSort == ItemsWidgetSortMode.MOST_RECENT ||
                        frequentEffectiveSort == ItemsWidgetSortMode.MOST_USED -> maxOf(container.maxItems * 2, 48)
                    useSourceSplit -> maxOf(container.maxItems, 24) + 12
                    container.sources.size == 1 && container.maxItems > 0 -> container.maxItems
                    container.maxItems > 0 -> container.maxItems + 12
                    else -> 24
                }
                val limit = (baseLimit + nonAppExclusions).coerceAtMost(80)
                val entries = state.topFrequentEntries(
                    limit = limit,
                    availableAppKeys = eligibleAppKeys,
                    nowMillis = nowMillis,
                    includeApps = container.includeApps,
                    includeShortcuts = container.includeShortcuts,
                    includeContacts = container.includeContacts,
                    includeFolders = container.includeFolders
                )
                for (entry in entries) {
                    when (entry) {
                        is FrequentEntry.App -> appsByKey[entry.appKey]?.let { addCandidate(appTileOf(it)) }
                        is FrequentEntry.Shortcut -> state.pinnedShortcuts[entry.shortcutId]?.let { addCandidate(shortcutTileOf(it)) }
                        is FrequentEntry.Contact -> addCandidate(contactTileOf(entry.contact))
                        is FrequentEntry.Folder -> resolveCandidateFolder(entry.folderId)?.let { addCandidate(folderTileOf(it)) }
                    }
                }
            }

            ItemsWidgetSource.FOLDERS -> {
                val folderList = buildList {
                    if (container.includeSmartFolders && state.settings.showFrequentFolderInDrawer) {
                        resolveCandidateFolder(SmartFolders.FREQUENT_ID)?.let { add(it) }
                    }
                    if (container.includeSmartFolders && state.settings.showNotificationsFolderInDrawer && notifiedAppKeys.isNotEmpty()) {
                        resolveCandidateFolder(SmartFolders.NOTIFICATIONS_ID)?.let { add(it) }
                    }
                    state.drawerFolderIds
                        .asSequence()
                        .filterNot { state.isFolderHiddenInDrawer(it) }
                        .mapNotNull { state.folders[it] }
                        .sortedBy { it.name.lowercase() }
                        .forEach { add(it) }
                    if (container.includeSmartFolders && state.settings.showOtherAppsFolderInDrawer) {
                        state.resolveFolder(SmartFolders.OTHER_APPS_ID, SmartFolders.personalAndCloneAppKeys(appsByKey), nowMillis)?.let { add(it) }
                    }
                }
                folderList.forEach { addCandidate(folderTileOf(it)) }
            }

            ItemsWidgetSource.FOLDER_CONTENTS -> {
                for (folderId in container.sourceFolderIds) {
                    val folder = resolveCandidateFolder(folderId) ?: continue
                    val folderTiles = buildList {
                        folder.childFolderIds.forEach { cid -> resolveCandidateFolder(cid)?.let { add(folderTileOf(it)) } }
                        folder.appKeys.forEach { ak -> appsByKey[ak]?.let { add(appTileOf(it)) } }
                        folder.shortcutIds.forEach { sid -> state.pinnedShortcuts[sid]?.let { add(shortcutTileOf(it)) } }
                        folder.contactLookupKeys.forEach { lk -> state.cachedContacts[lk]?.let { add(contactTileOf(it)) } }
                    }
                    val orderedFolderTiles = when (folder.sortMode ?: state.settings.folderSortMode) {
                        FolderSortMode.NAME -> folderTiles.sortedBy { it.label.lowercase() }
                        FolderSortMode.USAGE -> folderTiles
                            .map { tile -> Triple(tile, itemsWidgetTileUsageScore(tile, state, nowMillis), tile.label.lowercase()) }
                            .sortedWith(compareByDescending<Triple<ItemsWidgetTile, Double, String>> { it.second }.thenBy { it.third })
                            .map { it.first }
                        FolderSortMode.USER_DEFINED -> sortTilesByCustomOrder(folderTiles, folder.customItemOrder)
                    }
                    orderedFolderTiles.forEach(::addCandidate)
                }
            }

            ItemsWidgetSource.NOTIFICATIONS -> {
                notifiedAppKeys.forEach { appKey -> appsByKey[appKey]?.let { addCandidate(appTileOf(it)) } }
            }

            ItemsWidgetSource.NEWLY_INSTALLED -> {
                NewlyInstalledConfig.resolveNewlyInstalledApps(bridge.allApps, state, nowMillis, container.newlyInstalledDays)
                    .forEach { addCandidate(appTileOf(it)) }
            }

            ItemsWidgetSource.ALL_APPS -> {
                bridge.allApps
                    .asSequence()
                    .filter { !state.isAppHiddenInDrawer(it.key) }
                    .sortedBy { it.label.lowercase() }
                    .forEach { addCandidate(appTileOf(it)) }
            }

            ItemsWidgetSource.MANUAL -> {
                for (token in container.manualItemTokens) {
                    when {
                        token.startsWith("app:") -> appsByKey[token.removePrefix("app:")]?.let { addCandidate(appTileOf(it)) }
                        token.startsWith("shortcut:") -> state.pinnedShortcuts[token.removePrefix("shortcut:")]?.let { addCandidate(shortcutTileOf(it)) }
                        token.startsWith("contact:") -> state.cachedContacts[token.removePrefix("contact:")]?.let { addCandidate(contactTileOf(it)) }
                        token.startsWith("folder:") -> resolveCandidateFolder(token.removePrefix("folder:"))?.let { addCandidate(folderTileOf(it)) }
                    }
                }
            }
        }
        return list
    }

    val seen = HashSet<String>()
    val result = mutableListOf<ItemsWidgetTile>()
    val needsFrecency = container.sortMode == ItemsWidgetSortMode.FRECENCY ||
        (usePerSourceSort && container.sourceSortModes.values.any { it == ItemsWidgetSortMode.FRECENCY })
    val frecencyCtx = if (needsFrecency) {
        buildFrecencyContext(
            state = state,
            container = container,
            notifiedAppKeys = notifiedAppKeys,
            nowMs = nowMillis
        )
    } else {
        null
    }

    fun sortTilesByMode(
        tiles: List<ItemsWidgetTile>,
        mode: ItemsWidgetSortMode
    ): List<ItemsWidgetTile> = when (mode) {
        ItemsWidgetSortMode.SOURCE_ORDER -> tiles
        ItemsWidgetSortMode.FRECENCY -> sortTilesByFrecency(tiles, frecencyCtx!!)
        ItemsWidgetSortMode.MOST_RECENT -> tiles
            .map { tile ->
                ItemsWidgetSortEntry(
                    tile = tile,
                    lastLaunchMs = itemsWidgetTileLastLaunchMillis(tile, state),
                    usageScore = itemsWidgetTileUsageScore(tile, state, nowMillis),
                    lowerLabel = tile.label.lowercase()
                )
            }
            .sortedWith(
                compareByDescending<ItemsWidgetSortEntry> { it.lastLaunchMs }
                    .thenByDescending { it.usageScore }
                    .thenBy { it.lowerLabel }
            )
            .map { it.tile }
        ItemsWidgetSortMode.MOST_USED -> tiles
            .map { tile ->
                Triple(tile, itemsWidgetTileUsageScore(tile, state, nowMillis), tile.label.lowercase())
            }
            .sortedWith(
                compareByDescending<Triple<ItemsWidgetTile, Double, String>> { it.second }
                    .thenBy { it.third }
            )
            .map { it.first }
        ItemsWidgetSortMode.NAME_ASC -> tiles
            .map { it to it.label.lowercase() }
            .sortedBy { it.second }
            .map { it.first }
        ItemsWidgetSortMode.NAME_DESC -> tiles
            .map { it to it.label.lowercase() }
            .sortedByDescending { it.second }
            .map { it.first }
        ItemsWidgetSortMode.CUSTOM -> sortTilesByCustomOrder(tiles, container.customItemOrder)
    }

    // For Frequent + A-Z/Z-A, pick top frequent items first and alphabetize the selected slice
    // so the user's most-used apps stay visible rather than being crowded out by old 'A*' entries.
    fun shouldSortSelectedSliceAlphabetically(source: ItemsWidgetSource, mode: ItemsWidgetSortMode): Boolean =
        source == ItemsWidgetSource.FREQUENT &&
            (mode == ItemsWidgetSortMode.NAME_ASC || mode == ItemsWidgetSortMode.NAME_DESC)

    if (useSourceSplit) {
        val customOrderIndex = if (
            container.sortMode == ItemsWidgetSortMode.CUSTOM &&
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
                ItemsWidgetDefaults.rescaleSourceSplitToTotal(
                    sources = container.sources,
                    current = container.sourceMaxItems,
                    newTotal = container.maxItems
                )
            }
        } else {
            container.sourceMaxItems
        }

        val selectedBySource = LinkedHashMap<ItemsWidgetSource, MutableList<ItemsWidgetTile>>(container.sources.size)
        val overflowBySource = LinkedHashMap<ItemsWidgetSource, MutableList<ItemsWidgetTile>>(container.sources.size)
        var totalSelected = 0

        // Pass 1: allocate each source up to its configured quota (deduplicated across earlier sources)
        for (source in container.sources) {
            val srcSort = effectiveSortForSource(source)
            val sortAfterTake = shouldSortSelectedSliceAlphabetically(source, srcSort)
            val rawCandidates = collectSourceCandidates(source)
            val candidates = when {
                customOrderIndex != null -> {
                    rawCandidates.withIndex()
                        .sortedWith(
                            compareBy<IndexedValue<ItemsWidgetTile>> {
                                customOrderIndex[it.value.uniqueKey] ?: Int.MAX_VALUE
                            }.thenBy { it.index }
                        )
                        .map { it.value }
                }
                container.sortMode == ItemsWidgetSortMode.FRECENCY -> sortTilesByFrecency(rawCandidates, frecencyCtx!!)
                usePerSourceSort && !sortAfterTake && srcSort != ItemsWidgetSortMode.SOURCE_ORDER ->
                    sortTilesByMode(rawCandidates, srcSort)
                else -> rawCandidates
            }
            val quota = (effectiveQuotas[source] ?: 0).coerceAtLeast(0)
            val selected = mutableListOf<ItemsWidgetTile>()
            val overflow = mutableListOf<ItemsWidgetTile>()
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
            selectedBySource[source]?.let { selected ->
                val srcSort = effectiveSortForSource(source)
                if (shouldSortSelectedSliceAlphabetically(source, srcSort)) {
                    result.addAll(sortTilesByMode(selected, srcSort))
                } else {
                    result.addAll(selected)
                }
            }
        }
    } else {
        val needsFullCollectBeforeLimit = container.sortMode != ItemsWidgetSortMode.SOURCE_ORDER || !applyMaxLimit
        for (source in container.sources) {
            if (!needsFullCollectBeforeLimit && container.maxItems > 0 && result.size >= container.maxItems) break
            val srcSort = effectiveSortForSource(source)
            val sortAfterTake = shouldSortSelectedSliceAlphabetically(source, srcSort)
            val rawCandidates = collectSourceCandidates(source)
            val candidates = if (usePerSourceSort && !sortAfterTake && srcSort != ItemsWidgetSortMode.SOURCE_ORDER) {
                sortTilesByMode(rawCandidates, srcSort)
            } else {
                rawCandidates
            }
            if (sortAfterTake) {
                val srcSelected = mutableListOf<ItemsWidgetTile>()
                for (tile in candidates) {
                    if (seen.add(tile.uniqueKey)) {
                        srcSelected.add(tile)
                        if (!needsFullCollectBeforeLimit && container.maxItems > 0 && (result.size + srcSelected.size) >= container.maxItems) break
                    }
                }
                result.addAll(sortTilesByMode(srcSelected, srcSort))
            } else {
                for (tile in candidates) {
                    if (seen.add(tile.uniqueKey)) {
                        result.add(tile)
                        if (!needsFullCollectBeforeLimit && container.maxItems > 0 && result.size >= container.maxItems) break
                    }
                }
            }
        }
    }

    val sorted: List<ItemsWidgetTile> = sortTilesByMode(result, container.sortMode)

    return if (applyMaxLimit && container.maxItems > 0 && sorted.size > container.maxItems) {
        sorted.take(container.maxItems)
    } else {
        sorted
    }
}

private class ItemsWidgetFrecencyContext(
    val state: LauncherState,
    val nowMs: Long,
    val recentRankByToken: Map<String, Int>,
    val notifiedAppKeysSet: Set<String>,
    val boostNewlyInstalled: Boolean,
    val newlyInstalledDays: Int
)

private fun buildFrecencyContext(
    state: LauncherState,
    container: ItemsWidgetConfig,
    notifiedAppKeys: List<String>,
    nowMs: Long
): ItemsWidgetFrecencyContext {
    val recentMap = HashMap<String, Int>(12)
    state.usageStats.entries
        .asSequence()
        .filter { it.value.isActiveUsage && it.value.lastLaunchMillis > 0L }
        .sortedByDescending { it.value.lastLaunchMillis }
        .take(8)
        .forEachIndexed { idx, (key, _) ->
            val token = when {
                UsageKeys.isShortcutKey(key) || UsageKeys.isContactKey(key) || UsageKeys.isFolderKey(key) -> key
                else -> "app:$key"
            }
            recentMap.putIfAbsent(token, idx)
        }
    val notifiedSet = if (ItemsWidgetSource.NOTIFICATIONS in container.sources && notifiedAppKeys.isNotEmpty()) {
        notifiedAppKeys.toHashSet()
    } else {
        emptySet()
    }
    return ItemsWidgetFrecencyContext(
        state = state,
        nowMs = nowMs,
        recentRankByToken = recentMap,
        notifiedAppKeysSet = notifiedSet,
        boostNewlyInstalled = ItemsWidgetSource.NEWLY_INSTALLED in container.sources,
        newlyInstalledDays = container.newlyInstalledDays
    )
}

private data class ItemsWidgetSortEntry(
    val tile: ItemsWidgetTile,
    val lastLaunchMs: Long,
    val usageScore: Double,
    val lowerLabel: String
)

private fun sortTilesByCustomOrder(
    tiles: List<ItemsWidgetTile>,
    customItemOrder: List<String>
): List<ItemsWidgetTile> {
    if (customItemOrder.isEmpty() || tiles.size <= 1) return tiles
    val orderIndex = HashMap<String, Int>(customItemOrder.size)
    customItemOrder.forEachIndexed { idx, key ->
        orderIndex.putIfAbsent(key, idx)
    }
    return tiles.withIndex()
        .sortedWith(
            compareBy<IndexedValue<ItemsWidgetTile>> {
                orderIndex[it.value.uniqueKey] ?: Int.MAX_VALUE
            }.thenBy { it.index }
        )
        .map { it.value }
}

private fun folderLastLaunchMillisRecursive(
    folderId: String,
    state: LauncherState,
    visited: MutableSet<String> = HashSet()
): Long {
    if (!visited.add(folderId)) return 0L
    var latest = state.usageStats[UsageKeys.forFolder(folderId)]?.lastLaunchMillis ?: 0L
    val folder = state.folders[folderId] ?: return latest
    folder.appKeys.forEach { ak ->
        val t = state.usageStats[ak]?.lastLaunchMillis ?: 0L
        if (t > latest) latest = t
    }
    folder.shortcutIds.forEach { sid ->
        val t = state.usageStats[UsageKeys.forShortcut(sid)]?.lastLaunchMillis ?: 0L
        if (t > latest) latest = t
    }
    folder.contactLookupKeys.forEach { lk ->
        val t = state.usageStats[UsageKeys.forContact(lk)]?.lastLaunchMillis ?: 0L
        if (t > latest) latest = t
    }
    folder.childFolderIds.forEach { childId ->
        val t = folderLastLaunchMillisRecursive(childId, state, visited)
        if (t > latest) latest = t
    }
    return latest
}

private fun itemsWidgetTileLastLaunchMillis(
    tile: ItemsWidgetTile,
    state: LauncherState
): Long = when (tile) {
    is ItemsWidgetTile.AppTile -> state.usageStats[tile.app.key]?.lastLaunchMillis ?: 0L
    is ItemsWidgetTile.ShortcutTile -> state.usageStats[UsageKeys.forShortcut(tile.shortcut.id)]?.lastLaunchMillis ?: 0L
    is ItemsWidgetTile.ContactTile -> state.usageStats[UsageKeys.forContact(tile.contact.lookupKey)]?.lastLaunchMillis ?: 0L
    is ItemsWidgetTile.FolderTile -> folderLastLaunchMillisRecursive(tile.folder.id, state)
}

private fun itemsWidgetTileFrecencyScore(
    tile: ItemsWidgetTile,
    ctx: ItemsWidgetFrecencyContext,
    lastLaunchMs: Long
): Double {
    val effUsage = itemsWidgetTileUsageScore(tile, ctx.state, ctx.nowMs)
    val freqScore = ln(1.0 + effUsage.coerceAtLeast(0.0)) * 1.35

    val recencyScore = if (lastLaunchMs > 0L) {
        val ageHours = (ctx.nowMs - lastLaunchMs).coerceAtLeast(0L).toDouble() / 3_600_000.0
        4.2 * 2.0.pow(-ageHours / 1.5) + 1.8 * 2.0.pow(-ageHours / 12.0)
    } else {
        0.0
    }

    val recentIdx = ctx.recentRankByToken[tile.uniqueKey]
    val recentRankBoost = if (recentIdx != null && recentIdx in 0 until 8) {
        1.2 * (1.0 - recentIdx / 8.0)
    } else {
        0.0
    }

    val isPinned = when (tile) {
        is ItemsWidgetTile.AppTile -> tile.isPinned
        is ItemsWidgetTile.ShortcutTile -> tile.isPinned
        is ItemsWidgetTile.ContactTile -> tile.isPinned
        is ItemsWidgetTile.FolderTile -> false
    }
    val pinBoost = if (isPinned) 2.2 else 0.0

    val newInstallBoost = if (
        ctx.boostNewlyInstalled &&
        tile is ItemsWidgetTile.AppTile &&
        NewlyInstalledConfig.isNewlyInstalled(tile.app, ctx.state, ctx.nowMs, ctx.newlyInstalledDays)
    ) {
        val installAgeHours = (ctx.nowMs - tile.app.firstInstallTime).coerceAtLeast(0L).toDouble() / 3_600_000.0
        7.5 * 2.0.pow(-installAgeHours / 24.0)
    } else {
        0.0
    }

    val notificationBoost = if (
        ctx.notifiedAppKeysSet.isNotEmpty() &&
        tile is ItemsWidgetTile.AppTile &&
        tile.app.key in ctx.notifiedAppKeysSet
    ) {
        2.5
    } else {
        0.0
    }

    return freqScore + recencyScore + recentRankBoost + pinBoost + newInstallBoost + notificationBoost
}

private fun sortTilesByFrecency(
    tiles: List<ItemsWidgetTile>,
    ctx: ItemsWidgetFrecencyContext
): List<ItemsWidgetTile> {
    if (tiles.size <= 1) return tiles
    return tiles
        .map { tile ->
            val lastMs = itemsWidgetTileLastLaunchMillis(tile, ctx.state)
            ItemsWidgetSortEntry(
                tile = tile,
                lastLaunchMs = lastMs,
                usageScore = itemsWidgetTileFrecencyScore(tile, ctx, lastMs),
                lowerLabel = tile.label.lowercase()
            )
        }
        .sortedWith(
            compareByDescending<ItemsWidgetSortEntry> { it.usageScore }
                .thenByDescending { it.lastLaunchMs }
                .thenBy { it.lowerLabel }
        )
        .map { it.tile }
}

private fun itemsWidgetTileUsageScore(
    tile: ItemsWidgetTile,
    state: LauncherState,
    nowMs: Long
): Double = when (tile) {
    is ItemsWidgetTile.AppTile -> state.usageStats[tile.app.key]?.effectiveScore(nowMs) ?: 0.0
    is ItemsWidgetTile.ShortcutTile -> state.usageStats[UsageKeys.forShortcut(tile.shortcut.id)]?.effectiveScore(nowMs) ?: 0.0
    is ItemsWidgetTile.ContactTile -> state.usageStats[UsageKeys.forContact(tile.contact.lookupKey)]?.effectiveScore(nowMs) ?: 0.0
    is ItemsWidgetTile.FolderTile -> maxOf(
        state.usageStats[UsageKeys.forFolder(tile.folder.id)]?.effectiveScore(nowMs) ?: 0.0,
        state.folderUsageScoreRecursive(tile.folder.id, nowMs)
    )
}

/**
 * Resolves a Dynamic Folder's live [ItemsWidgetConfig] into a populated [LauncherFolder] snapshot
 * preserving exact dynamic sort order via [FolderSortMode.USER_DEFINED] + [LauncherFolder.customItemOrder].
 */
internal fun resolveDynamicFolderSnapshot(
    folder: LauncherFolder,
    bridge: BuiltinWidgetBridge
): LauncherFolder {
    val cfg = folder.dynamicConfig ?: return folder
    val tiles = resolveItemsWidgetTiles(container = cfg, bridge = bridge)
    val appKeys = ArrayList<String>()
    val shortcutIds = ArrayList<String>()
    val contactKeys = ArrayList<String>()
    val childFolderIds = ArrayList<String>()
    val orderTokens = ArrayList<String>(tiles.size)
    tiles.forEach { tile ->
        when (tile) {
            is ItemsWidgetTile.AppTile -> {
                appKeys.add(tile.app.key)
                orderTokens.add("app:${tile.app.key}")
            }
            is ItemsWidgetTile.ShortcutTile -> {
                shortcutIds.add(tile.shortcut.id)
                orderTokens.add("shortcut:${tile.shortcut.id}")
            }
            is ItemsWidgetTile.ContactTile -> {
                contactKeys.add(tile.contact.lookupKey)
                orderTokens.add("contact:${tile.contact.lookupKey}")
            }
            is ItemsWidgetTile.FolderTile -> {
                if (tile.folder.id != folder.id) {
                    childFolderIds.add(tile.folder.id)
                    orderTokens.add("folder:${tile.folder.id}")
                }
            }
        }
    }
    return folder.copy(
        appKeys = appKeys,
        shortcutIds = shortcutIds,
        contactLookupKeys = contactKeys,
        childFolderIds = childFolderIds,
        sortMode = FolderSortMode.USER_DEFINED,
        customItemOrder = orderTokens
    )
}

/**
 * Reactive, memoized live resolver for Dynamic Folders.
 * Returns [folder] directly with zero overhead when `!folder.isDynamic`.
 */
@Composable
internal fun rememberResolvedDynamicFolder(folder: LauncherFolder): LauncherFolder {
    val container = folder.dynamicConfig ?: return folder
    val bridge = LocalBuiltinWidgetBridge.current
    val baseState = bridge.launcherState
    val isLauncherStarted = LocalIsLauncherStarted.current
    val usesFrecency = container.sortMode == ItemsWidgetSortMode.FRECENCY ||
        (container.sortMode == ItemsWidgetSortMode.SOURCE_ORDER &&
            container.sourceSortModes.values.any { it == ItemsWidgetSortMode.FRECENCY })
    val hasManualUsageSmartFolder = ItemsWidgetSource.MANUAL in container.sources &&
        container.manualItemTokens.any { token ->
            val fid = token.removePrefix("folder:")
            token.startsWith("folder:") && (fid == SmartFolders.FREQUENT_ID || fid == SmartFolders.OTHER_APPS_ID)
        }
    val hasManualNotifSmartFolder = ItemsWidgetSource.MANUAL in container.sources &&
        container.manualItemTokens.any { token -> token == "folder:${SmartFolders.NOTIFICATIONS_ID}" }
    val usesUsageStats = usesFrecency ||
        ItemsWidgetSource.FREQUENT in container.sources ||
        ItemsWidgetSource.FREQUENT in container.excludedSources ||
        ItemsWidgetSource.NEWLY_INSTALLED in container.sources ||
        (ItemsWidgetSource.FOLDERS in container.sources && container.includeSmartFolders &&
            (baseState.settings.showFrequentFolderInDrawer || baseState.settings.showOtherAppsFolderInDrawer)) ||
        (ItemsWidgetSource.FOLDERS in container.excludedSources &&
            (baseState.settings.showFrequentFolderInDrawer || baseState.settings.showOtherAppsFolderInDrawer)) ||
        ItemsWidgetSource.FOLDER_CONTENTS in container.sources ||
        hasManualUsageSmartFolder ||
        container.excludedContainerIds.isNotEmpty() ||
        container.sortMode == ItemsWidgetSortMode.MOST_RECENT ||
        container.sortMode == ItemsWidgetSortMode.MOST_USED ||
        container.sourceSortModes.values.any {
            it == ItemsWidgetSortMode.MOST_RECENT || it == ItemsWidgetSortMode.MOST_USED
        }
    val state = if (usesUsageStats) bridge.liveStateProvider() else baseState
    val resolveBridge = remember(bridge, state) {
        if (state === bridge.launcherState) bridge else bridge.withLauncherState(state)
    }
    val usesNotifications = usesFrecency ||
        ItemsWidgetSource.NOTIFICATIONS in container.sources ||
        ItemsWidgetSource.NOTIFICATIONS in container.excludedSources ||
        (ItemsWidgetSource.FOLDERS in container.sources && container.includeSmartFolders &&
            baseState.settings.showNotificationsFolderInDrawer) ||
        ItemsWidgetSource.FOLDERS in container.excludedSources ||
        (ItemsWidgetSource.FOLDER_CONTENTS in container.sources &&
            SmartFolders.NOTIFICATIONS_ID in container.sourceFolderIds) ||
        hasManualNotifSmartFolder ||
        container.excludedContainerIds.isNotEmpty()
    val frecencyRefreshKey = if (usesFrecency) isLauncherStarted else false
    val usageKey = if (usesUsageStats) state.usageStats else null
    val notifiedKey = if (usesNotifications) resolveBridge.notifiedAppKeys else null
    val pagesKey = if (container.excludedContainerIds.isNotEmpty()) state.pages else null
    val homePlacedKey = if (container.excludeHomeApps || container.excludedContainerIds.isNotEmpty()) {
        resolveBridge.homeScreenPlacedItems
    } else {
        null
    }
    return remember(
        folder,
        container,
        state.folders,
        pagesKey,
        state.pinnedShortcuts,
        state.cachedContacts,
        usageKey,
        state.pinnedDrawerItemOrder,
        state.drawerFolderIds,
        state.drawerShortcutIds,
        state.drawerContactLookupKeys,
        state.hiddenDrawerItemKeys,
        state.settings.folderSortMode,
        state.settings.frequentFolderSortMode,
        state.settings.notificationsFolderSortMode,
        state.settings.otherAppsFolderSortMode,
        state.settings.showFrequentFolderInDrawer,
        state.settings.showNotificationsFolderInDrawer,
        state.settings.showOtherAppsFolderInDrawer,
        resolveBridge.allApps,
        resolveBridge.appsByKey,
        notifiedKey,
        homePlacedKey,
        frecencyRefreshKey
    ) {
        resolveDynamicFolderSnapshot(folder, resolveBridge)
    }
}



