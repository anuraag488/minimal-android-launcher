package com.anu.launcher.ui.components





import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.BuiltinWidgetType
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
import com.anu.launcher.ui.screens.DrawerAzPadCell
import com.anu.launcher.ui.screens.buildAzPadGridRowsFromLabels
import com.anu.launcher.model.LauncherBuiltinShortcuts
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
            state.pages.forEach { page ->
                page.items.forEach { item ->
                    val otherCfg = (item as? HomeItem.BuiltinWidget)
                        ?.takeIf { it.type == BuiltinWidgetType.ITEMS }
                        ?.itemsConfig
                    if (otherCfg != null && otherCfg.id in targetIds) {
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
            if (!typeAllowed) return
            if (tile.uniqueKey in excludedKeys) return
            if (localSeen.add(tile.uniqueKey)) {
                list.add(tile)
            }
        }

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
                        is FrequentEntry.App -> appsByKey[entry.appKey]?.let {
                            addCandidate(ItemsWidgetTile.AppTile(it, isPinned = state.isAppPinnedInDrawer(it.key)))
                        }
                        is FrequentEntry.Shortcut -> state.pinnedShortcuts[entry.shortcutId]?.let {
                            addCandidate(ItemsWidgetTile.ShortcutTile(it, isPinned = state.isShortcutPinnedInDrawer(it.id)))
                        }
                        is FrequentEntry.Contact -> addCandidate(
                            ItemsWidgetTile.ContactTile(entry.contact, isPinned = state.isContactPinnedInDrawer(entry.contact.lookupKey))
                        )
                        is FrequentEntry.Folder -> state.resolveFolder(
                            folderId = entry.folderId,
                            availableAppKeys = appsByKey.keys,
                            notifiedAppKeys = notifiedAppKeys
                        )?.let { folder ->
                            addCandidate(ItemsWidgetTile.FolderTile(folder, isLinked = state.isFolderLinked(folder.id)))
                        }
                    }
                }
            }

            ItemsWidgetSource.FOLDERS -> {
                val folderList = buildList {
                    if (container.includeSmartFolders && state.settings.showFrequentFolderInDrawer) {
                        state.resolveFolder(SmartFolders.FREQUENT_ID, appsByKey.keys)?.let { add(it) }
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
                    addCandidate(ItemsWidgetTile.FolderTile(folder, isLinked = state.isFolderLinked(folder.id)))
                }
            }

            ItemsWidgetSource.FOLDER_CONTENTS -> {
                for (folderId in container.sourceFolderIds) {
                    val folder = state.resolveFolder(
                        folderId = folderId,
                        availableAppKeys = appsByKey.keys,
                        nowMillis = nowMillis,
                        notifiedAppKeys = notifiedAppKeys
                    ) ?: continue
                    val folderTiles = mutableListOf<ItemsWidgetTile>()
                    folder.childFolderIds.forEach { childId ->
                        state.resolveFolder(
                            folderId = childId,
                            availableAppKeys = appsByKey.keys,
                            nowMillis = nowMillis,
                            notifiedAppKeys = notifiedAppKeys
                        )?.let { childFolder ->
                            folderTiles.add(
                                ItemsWidgetTile.FolderTile(
                                    folder = childFolder,
                                    isLinked = state.isFolderLinked(childFolder.id)
                                )
                            )
                        }
                    }
                    folder.appKeys.forEach { ak ->
                        appsByKey[ak]?.let { app ->
                            folderTiles.add(
                                ItemsWidgetTile.AppTile(
                                    app = app,
                                    isPinned = state.isAppPinnedInDrawer(app.key)
                                )
                            )
                        }
                    }
                    folder.shortcutIds.forEach { sid ->
                        state.pinnedShortcuts[sid]?.let { sc ->
                            folderTiles.add(
                                ItemsWidgetTile.ShortcutTile(
                                    shortcut = sc,
                                    isPinned = state.isShortcutPinnedInDrawer(sc.id)
                                )
                            )
                        }
                    }
                    folder.contactLookupKeys.forEach { lk ->
                        state.cachedContacts[lk]?.let { c ->
                            folderTiles.add(ItemsWidgetTile.ContactTile(c, isPinned = state.isContactPinnedInDrawer(c.lookupKey)))
                        }
                    }
                    val effectiveFolderSort = folder.sortMode ?: state.settings.folderSortMode
                    val orderedFolderTiles = when (effectiveFolderSort) {
                        FolderSortMode.NAME -> folderTiles
                            .map { it to it.label.lowercase() }
                            .sortedBy { it.second }
                            .map { it.first }
                        FolderSortMode.USAGE -> folderTiles
                            .map { tile -> Triple(tile, itemsWidgetTileUsageScore(tile, state, nowMillis), tile.label.lowercase()) }
                            .sortedWith(
                                compareByDescending<Triple<ItemsWidgetTile, Double, String>> { it.second }
                                    .thenBy { it.third }
                            )
                            .map { it.first }
                        FolderSortMode.USER_DEFINED -> sortTilesByCustomOrder(folderTiles, folder.customItemOrder)
                    }
                    orderedFolderTiles.forEach { addCandidate(it) }
                }
            }

            ItemsWidgetSource.NOTIFICATIONS -> {
                for (appKey in notifiedAppKeys) {
                    val app = appsByKey[appKey] ?: continue
                    addCandidate(ItemsWidgetTile.AppTile(app, isPinned = state.isAppPinnedInDrawer(app.key)))
                }
            }

            ItemsWidgetSource.NEWLY_INSTALLED -> {
                val newlyInstalled = NewlyInstalledConfig.resolveNewlyInstalledApps(
                    allApps = bridge.allApps,
                    state = state,
                    nowMillis = nowMillis,
                    windowDays = container.newlyInstalledDays
                )
                for (app in newlyInstalled) {
                    addCandidate(ItemsWidgetTile.AppTile(app, isPinned = state.isAppPinnedInDrawer(app.key)))
                }
            }

            ItemsWidgetSource.ALL_APPS -> {
                bridge.allApps
                    .asSequence()
                    .filter { !state.isAppHiddenInDrawer(it.key) }
                    .sortedBy { it.label.lowercase() }
                    .forEach { app ->
                        addCandidate(ItemsWidgetTile.AppTile(app, isPinned = state.isAppPinnedInDrawer(app.key)))
                    }
            }

            ItemsWidgetSource.MANUAL -> {
                for (token in container.manualItemTokens) {
                    when {
                        token.startsWith("app:") -> {
                            val appKey = token.removePrefix("app:")
                            appsByKey[appKey]?.let {
                                addCandidate(ItemsWidgetTile.AppTile(it, isPinned = state.isAppPinnedInDrawer(it.key)))
                            }
                        }
                        token.startsWith("shortcut:") -> {
                            val sid = token.removePrefix("shortcut:")
                            state.pinnedShortcuts[sid]?.let {
                                addCandidate(ItemsWidgetTile.ShortcutTile(it, isPinned = state.isShortcutPinnedInDrawer(it.id)))
                            }
                        }
                        token.startsWith("contact:") -> {
                            val lk = token.removePrefix("contact:")
                            state.cachedContacts[lk]?.let {
                                addCandidate(ItemsWidgetTile.ContactTile(it, isPinned = state.isContactPinnedInDrawer(it.lookupKey)))
                            }
                        }
                        token.startsWith("folder:") -> {
                            val fid = token.removePrefix("folder:")
                            state.resolveFolder(
                                folderId = fid,
                                availableAppKeys = appsByKey.keys,
                                notifiedAppKeys = notifiedAppKeys
                            )?.let { folder ->
                                addCandidate(ItemsWidgetTile.FolderTile(folder, isLinked = state.isFolderLinked(folder.id)))
                            }
                        }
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

internal fun buildDockAzPadRows(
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
        if (state.settings.showFrequentFolderInDrawer) {
            add(SmartFolders.FREQUENT_NAME)
        }
        if (state.settings.showNotificationsFolderInDrawer) {
            add(SmartFolders.NOTIFICATIONS_NAME)
        }
        if (state.settings.showOtherAppsFolderInDrawer) {
            add(SmartFolders.OTHER_APPS_NAME)
        }
        state.folders.values.forEach { folder ->
            if (!SmartFolders.isSmartFolder(folder.id) && !state.isFolderHiddenInDrawer(folder.id)) {
                add(folder.name)
            }
        }
    }
    return buildAzPadGridRowsFromLabels(labels)
}

internal fun itemsWidgetChipBadgeInfo(
    tile: ItemsWidgetTile,
    state: LauncherState,
    badgesByPackage: Map<String, NotificationBadgeInfo>
): NotificationBadgeInfo? = when (tile) {
    is ItemsWidgetTile.AppTile -> badgesByPackage[tile.app.notificationBadgeKey]
    is ItemsWidgetTile.ShortcutTile -> if (LauncherBuiltinShortcuts.isAllNotifications(tile.shortcut)) {
        aggregateAllNotificationsBadge(badgesByPackage)
    } else {
        null
    }
    is ItemsWidgetTile.FolderTile -> aggregateFolderNotificationBadge(
        folder = tile.folder,
        allFolders = state.folders,
        badgesByPackage = badgesByPackage
    )
    else -> null
}


