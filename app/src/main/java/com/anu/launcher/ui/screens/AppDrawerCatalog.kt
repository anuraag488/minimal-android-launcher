package com.anu.launcher.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.ui.components.computeNotifiedAppKeys
import com.anu.launcher.ui.components.LocalNotifiedAppKeys
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AppSearchMatcher
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.ContactInfo
import com.anu.launcher.model.DrawerHiddenItemKeys
import com.anu.launcher.model.DrawerPinnedItemKeys
import com.anu.launcher.model.DrawerAzRailPosition
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.DrawerSectionOption
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.MostUsedConfig
import com.anu.launcher.model.RecentSearchConfig
import com.anu.launcher.model.RecentSearchStyleOption
import com.anu.launcher.model.MostUsedEntry
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.RecentSearchItem
import com.anu.launcher.model.SmartFolders

internal sealed interface DrawerUnifiedTile {
    val stableKey: String
    val sortLabel: String

    data class AppTile(val app: AppInfo) : DrawerUnifiedTile {
        override val stableKey: String get() = "app_${app.key}"
        override val sortLabel: String get() = app.label
    }

    data class ShortcutTile(val shortcut: PinnedShortcut) : DrawerUnifiedTile {
        override val stableKey: String get() = "shortcut_${shortcut.id}"
        override val sortLabel: String get() = shortcut.label
    }

    data class ContactTile(val contact: CachedContact) : DrawerUnifiedTile {
        override val stableKey: String get() = "contact_${contact.lookupKey}"
        override val sortLabel: String get() = contact.displayName
    }
}

internal sealed interface ResolvedPinnedDrawerTile {
    val stableKey: String

    data class AppTile(val app: AppInfo) : ResolvedPinnedDrawerTile {
        override val stableKey: String get() = "pinned_app_${app.key}"
    }

    data class ShortcutTile(val shortcut: PinnedShortcut) : ResolvedPinnedDrawerTile {
        override val stableKey: String get() = "pinned_sc_${shortcut.id}"
    }
}

internal sealed interface ResolvedMostUsedTile {
    val stableKey: String

    data class AppTile(val app: AppInfo) : ResolvedMostUsedTile {
        override val stableKey: String get() = "most_used_app_${app.key}"
    }

    data class ShortcutTile(val shortcut: PinnedShortcut) : ResolvedMostUsedTile {
        override val stableKey: String get() = "most_used_sc_${shortcut.id}"
    }

    data class ContactTile(val contact: CachedContact) : ResolvedMostUsedTile {
        override val stableKey: String get() = "most_used_contact_${contact.lookupKey}"
    }
}

internal sealed interface ResolvedRecentSearch {
    val rawItem: RecentSearchItem
    val itemId: String
    val label: String

    data class AppItem(
        override val rawItem: RecentSearchItem.App,
        val app: AppInfo
    ) : ResolvedRecentSearch {
        override val itemId: String get() = rawItem.id
        override val label: String get() = app.label
    }

    data class ShortcutItem(
        override val rawItem: RecentSearchItem.Shortcut,
        val shortcut: PinnedShortcut
    ) : ResolvedRecentSearch {
        override val itemId: String get() = rawItem.id
        override val label: String get() = shortcut.label
    }

    data class FolderItem(
        override val rawItem: RecentSearchItem.Folder,
        val folder: LauncherFolder
    ) : ResolvedRecentSearch {
        override val itemId: String get() = rawItem.id
        override val label: String get() = folder.name
    }

    data class ContactItem(
        override val rawItem: RecentSearchItem.Contact,
        val contact: CachedContact
    ) : ResolvedRecentSearch {
        override val itemId: String get() = rawItem.id
        override val label: String get() = contact.displayName
    }
}

internal data class AzLetterFilterResult(
    val letter: String,
    val startsWith: List<DrawerUnifiedTile>,
    val contains: List<DrawerUnifiedTile>
)

internal fun drawerUnifiedContentType(tile: DrawerUnifiedTile): String = when (tile) {
    is DrawerUnifiedTile.AppTile -> "app"
    is DrawerUnifiedTile.ShortcutTile -> "shortcut"
    is DrawerUnifiedTile.ContactTile -> "contact"
}

internal class AppDrawerCatalogData(
    val manuallyHiddenAppKeys: Set<String>,
    val manuallyHiddenShortcutIds: Set<String>,
    val manuallyHiddenContactKeys: Set<String>,
    val totalCreatedFoldersCount: Int,
    val totalAddedItemsCount: Int,
    val totalHiddenItemsCount: Int,
    val filteredAllFolders: List<LauncherFolder>,
    val filteredAddedTiles: List<DrawerUnifiedTile>,
    val filteredHiddenFolders: List<LauncherFolder>,
    val filteredHiddenTiles: List<DrawerUnifiedTile>,
    val sortedFlatTiles: List<DrawerUnifiedTile>,
    val hasReorderablePinnedItems: Boolean,
    val showOtherAppsSection: Boolean,
    val pinnedDrawerTiles: List<ResolvedPinnedDrawerTile>,
    val notifiedDrawerApps: List<AppInfo>,
    val mostUsedTiles: List<ResolvedMostUsedTile>,
    val drawerFolders: List<LauncherFolder>,
    val unifiedTiles: List<DrawerUnifiedTile>,
    val isSearching: Boolean,
    val resolvedRecentSearches: List<ResolvedRecentSearch>,
    val restUnifiedTiles: List<DrawerUnifiedTile>,
    val visibleAppShortcuts: List<AvailableAppShortcutItem>,
    val visibleContacts: List<ContactInfo>
)

internal class AppDrawerAzData(
    val activeOrderedSections: List<DrawerSectionOption>,
    val restStartIndex: Int,
    val azRailEntries: List<DrawerAzEntry>,
    val azFilterResult: AzLetterFilterResult?,
    val showAzRail: Boolean,
    val azPadGridRows: List<List<DrawerAzPadCell>>
)

@Composable
internal fun rememberAppDrawerCatalogData(
    state: LauncherState,
    allApps: List<AppInfo>,
    appsByKey: Map<String, AppInfo>,
    appShortcutSearchResults: List<AvailableAppShortcutItem>,
    contactSearchResults: List<ContactInfo>,
    hasContactsPermission: Boolean,
    notifications: List<ActiveNotificationItem>,
    searchQuery: String,
    selectedAzLetter: String?,
    filterMode: DrawerFilterMode,
    sortMode: DrawerSortMode,
    refreshKey: Int,
    drawerCols: Int
): AppDrawerCatalogData {
    val manuallyHiddenAppKeys = remember(state.hiddenDrawerItemKeys) {
        state.hiddenDrawerItemKeys.mapNotNullTo(HashSet()) { DrawerHiddenItemKeys.appKeyFrom(it) }
    }
    val manuallyHiddenFolderIds = remember(state.hiddenDrawerItemKeys) {
        state.hiddenDrawerItemKeys.mapNotNullTo(HashSet()) { DrawerHiddenItemKeys.folderIdFrom(it) }
    }
    val manuallyHiddenShortcutIds = remember(state.hiddenDrawerItemKeys) {
        state.hiddenDrawerItemKeys.mapNotNullTo(HashSet()) { DrawerHiddenItemKeys.shortcutIdFrom(it) }
    }
    val manuallyHiddenContactKeys = remember(state.hiddenDrawerItemKeys) {
        state.hiddenDrawerItemKeys.mapNotNullTo(HashSet()) { DrawerHiddenItemKeys.contactLookupKeyFrom(it) }
    }

    val allHiddenDrawerFolders = remember(state.drawerFolderIds, state.folders, manuallyHiddenFolderIds) {
        if (manuallyHiddenFolderIds.isEmpty()) emptyList()
        else state.drawerFolderIds
            .filter { it in manuallyHiddenFolderIds }
            .mapNotNull { state.folders[it] }
            .sortedBy { it.name.lowercase() }
    }
    val allHiddenDrawerTiles = remember(
        allApps,
        state.drawerShortcutIds,
        state.pinnedShortcuts,
        state.drawerContactLookupKeys,
        state.cachedContacts,
        manuallyHiddenAppKeys,
        manuallyHiddenShortcutIds,
        manuallyHiddenContactKeys
    ) {
        if (manuallyHiddenAppKeys.isEmpty() && manuallyHiddenShortcutIds.isEmpty() && manuallyHiddenContactKeys.isEmpty()) {
            emptyList()
        } else {
            val hApps = allApps
                .filter { it.key in manuallyHiddenAppKeys }
                .map { DrawerUnifiedTile.AppTile(it) }
            val hShortcuts = state.drawerShortcutIds
                .filter { it in manuallyHiddenShortcutIds }
                .mapNotNull { state.pinnedShortcuts[it] }
                .map { DrawerUnifiedTile.ShortcutTile(it) }
            val hContacts = state.drawerContactLookupKeys
                .filter { it in manuallyHiddenContactKeys }
                .mapNotNull { state.cachedContacts[it] }
                .map { DrawerUnifiedTile.ContactTile(it) }
            (hShortcuts + hContacts + hApps).sortedBy { it.sortLabel.lowercase() }
        }
    }
    val totalHiddenItemsCount = allHiddenDrawerFolders.size + allHiddenDrawerTiles.size

    val allCreatedFolders = remember(state.folders) {
        state.folders.values
            .filterNot { SmartFolders.isSmartFolder(it.id) }
            .sortedBy { it.name.lowercase() }
    }
    val totalCreatedFoldersCount = allCreatedFolders.size

    val allAddedTiles = remember(
        state.pinnedShortcuts,
        state.cachedContacts,
        state.drawerShortcutIds,
        state.pinnedDrawerShortcutIds,
        state.drawerContactLookupKeys,
        state.folders,
        state.pages
    ) {
        val explicitShortcutIds = LinkedHashSet<String>().apply {
            addAll(state.drawerShortcutIds)
            addAll(state.pinnedDrawerShortcutIds)
            state.folders.values.forEach { addAll(it.shortcutIds) }
            state.pages.forEach { page ->
                page.items.filterIsInstance<HomeItem.PinnedShortcutRef>().forEach { add(it.shortcutId) }
            }
        }
        val explicitContactKeys = LinkedHashSet<String>().apply {
            addAll(state.drawerContactLookupKeys)
            state.folders.values.forEach { addAll(it.contactLookupKeys) }
            state.pages.forEach { page ->
                page.items.filterIsInstance<HomeItem.ContactRef>().forEach { add(it.lookupKey) }
            }
        }
        val addedShortcuts = explicitShortcutIds
            .mapNotNull { state.pinnedShortcuts[it] }
            .distinctBy { sc ->
                if (!sc.shortcutId.isNullOrBlank()) "${sc.packageName}/${sc.shortcutId}" else sc.id
            }
            .map { DrawerUnifiedTile.ShortcutTile(it) }
        val addedContacts = explicitContactKeys
            .mapNotNull { state.cachedContacts[it] }
            .map { DrawerUnifiedTile.ContactTile(it) }
        (addedShortcuts + addedContacts).sortedBy { it.sortLabel.lowercase() }
    }
    val totalAddedItemsCount = allAddedTiles.size

    fun matchAzRank(label: String, letter: String): Int {
        val trimmed = label.trimStart()
        if (letter == "#") {
            val first = trimmed.firstOrNull()?.uppercaseChar()
            return when {
                first != null && first !in 'A'..'Z' -> 0
                trimmed.any { it.isDigit() } -> 1
                else -> -1
            }
        }
        val targetChar = letter.firstOrNull()?.uppercaseChar() ?: return 0
        return when {
            trimmed.firstOrNull()?.uppercaseChar() == targetChar -> 0
            AppSearchMatcher.hasWordStartingWithChar(trimmed, targetChar) -> 1
            trimmed.contains(targetChar, ignoreCase = true) -> 2
            else -> -1
        }
    }

    fun filterAndRankFolders(source: List<LauncherFolder>, query: String, azLetter: String?): List<LauncherFolder> {
        val q = query.trim()
        if (q.isNotEmpty()) {
            return source
                .mapNotNull { f ->
                    val rank = AppSearchMatcher.labelOrPackageMatchRank(f.name, "", q)
                    if (rank >= 0) f to rank else null
                }
                .sortedWith(compareBy<Pair<LauncherFolder, Int>> { it.second }.thenBy { it.first.name.lowercase() })
                .map { it.first }
        }
        val letter = azLetter?.takeIf { it != "★" } ?: return source
        return source
            .mapNotNull { f ->
                val rank = matchAzRank(f.name, letter)
                if (rank >= 0) f to rank else null
            }
            .sortedWith(compareBy<Pair<LauncherFolder, Int>> { it.second }.thenBy { it.first.name.lowercase() })
            .map { it.first }
    }

    fun filterAndRankTiles(source: List<DrawerUnifiedTile>, query: String, azLetter: String?): List<DrawerUnifiedTile> {
        val q = query.trim()
        if (q.isNotEmpty()) {
            return source
                .mapNotNull { tile ->
                    val rank = when (tile) {
                        is DrawerUnifiedTile.AppTile ->
                            AppSearchMatcher.labelOrPackageMatchRank(tile.app.label, tile.app.packageName, q)
                        is DrawerUnifiedTile.ShortcutTile ->
                            AppSearchMatcher.labelOrPackageMatchRank(tile.shortcut.label, tile.shortcut.packageName, q)
                        is DrawerUnifiedTile.ContactTile -> {
                            val nameRank = AppSearchMatcher.labelOrPackageMatchRank(tile.contact.displayName, "", q)
                            if (nameRank >= 0) nameRank
                            else if (tile.contact.primaryPhone?.contains(q, ignoreCase = true) == true) 3
                            else -1
                        }
                    }
                    if (rank >= 0) tile to rank else null
                }
                .sortedWith(compareBy<Pair<DrawerUnifiedTile, Int>> { it.second }.thenBy { it.first.sortLabel.lowercase() })
                .map { it.first }
        }
        val letter = azLetter?.takeIf { it != "★" } ?: return source
        return source
            .mapNotNull { tile ->
                val rank = matchAzRank(tile.sortLabel, letter)
                if (rank >= 0) tile to rank else null
            }
            .sortedWith(compareBy<Pair<DrawerUnifiedTile, Int>> { it.second }.thenBy { it.first.sortLabel.lowercase() })
            .map { it.first }
    }

    val filteredAllFolders = remember(allCreatedFolders, searchQuery, selectedAzLetter, filterMode) {
        if (filterMode != DrawerFilterMode.FOLDERS) emptyList()
        else filterAndRankFolders(allCreatedFolders, searchQuery, selectedAzLetter)
    }
    val filteredAddedTiles = remember(allAddedTiles, searchQuery, selectedAzLetter, filterMode) {
        if (filterMode != DrawerFilterMode.ADDED) emptyList()
        else filterAndRankTiles(allAddedTiles, searchQuery, selectedAzLetter)
    }

    val filteredHiddenFolders = remember(allHiddenDrawerFolders, searchQuery, selectedAzLetter, filterMode) {
        if (filterMode != DrawerFilterMode.HIDDEN) emptyList()
        else filterAndRankFolders(allHiddenDrawerFolders, searchQuery, selectedAzLetter)
    }
    val filteredHiddenTiles = remember(allHiddenDrawerTiles, searchQuery, selectedAzLetter, filterMode) {
        if (filterMode != DrawerFilterMode.HIDDEN) emptyList()
        else filterAndRankTiles(allHiddenDrawerTiles, searchQuery, selectedAzLetter)
    }

    val orderedPinnedTokens = remember(
        state.pinnedDrawerAppKeys,
        state.pinnedDrawerShortcutIds,
        state.pinnedDrawerItemOrder
    ) {
        state.orderedPinnedDrawerItemTokens()
    }
    val hasReorderablePinnedItems = orderedPinnedTokens.size >= 2

    val showPinnedSection = state.settings.isDrawerSectionVisible(DrawerSectionOption.PINNED)
    val showFoldersSection = state.settings.isDrawerSectionVisible(DrawerSectionOption.FOLDERS)
    val showNotificationsSection = state.settings.isDrawerSectionVisible(DrawerSectionOption.NOTIFICATIONS)
    val showMostUsedSection = state.settings.isDrawerSectionVisible(DrawerSectionOption.MOST_USED)
    val showRecentSearchesSection = state.settings.isDrawerSectionVisible(DrawerSectionOption.RECENT_SEARCHES)
    val showOtherAppsSection = state.settings.isDrawerSectionVisible(DrawerSectionOption.OTHER_APPS)

    val pinnedDrawerTiles = remember(
        orderedPinnedTokens,
        showPinnedSection,
        appsByKey,
        state.pinnedShortcuts,
        manuallyHiddenAppKeys,
        manuallyHiddenShortcutIds,
        searchQuery
    ) {
        if (!showPinnedSection || searchQuery.isNotBlank() || orderedPinnedTokens.isEmpty()) {
            emptyList()
        } else {
            buildList<ResolvedPinnedDrawerTile> {
                orderedPinnedTokens.forEach { token ->
                    val appKey = DrawerPinnedItemKeys.appKeyFrom(token)
                    val scId = DrawerPinnedItemKeys.shortcutIdFrom(token)
                    when {
                        appKey != null && appKey !in manuallyHiddenAppKeys ->
                            appsByKey[appKey]?.let { add(ResolvedPinnedDrawerTile.AppTile(it)) }
                        scId != null && scId !in manuallyHiddenShortcutIds ->
                            state.pinnedShortcuts[scId]?.let { add(ResolvedPinnedDrawerTile.ShortcutTile(it)) }
                    }
                }
            }
        }
    }
    val pinnedDrawerAppKeySet = remember(pinnedDrawerTiles) {
        pinnedDrawerTiles
            .filterIsInstance<ResolvedPinnedDrawerTile.AppTile>()
            .mapTo(HashSet()) { it.app.key }
    }
    val pinnedDrawerShortcutIdSet = remember(pinnedDrawerTiles) {
        pinnedDrawerTiles
            .filterIsInstance<ResolvedPinnedDrawerTile.ShortcutTile>()
            .mapTo(HashSet()) { it.shortcut.id }
    }

    val hiddenHomeAppsInDrawer = remember(
        state.pages,
        state.folders,
        state.settings.hideHomeAppsInDrawer
    ) {
        if (state.settings.hideHomeAppsInDrawer) state.homeScreenAppKeys() else emptySet()
    }
    val hiddenFolderItemsInDrawer = remember(
        state.drawerFolderIds,
        state.folders,
        state.settings.hideFolderAppsMode
    ) {
        state.folderItemsHiddenInDrawer()
    }
    val hiddenAppsInDrawer = remember(hiddenHomeAppsInDrawer, hiddenFolderItemsInDrawer, manuallyHiddenAppKeys) {
        buildSet {
            addAll(hiddenHomeAppsInDrawer)
            addAll(hiddenFolderItemsInDrawer.appKeys)
            addAll(manuallyHiddenAppKeys)
        }
    }
    val hiddenShortcutsInDrawer = remember(hiddenFolderItemsInDrawer, manuallyHiddenShortcutIds) {
        buildSet {
            addAll(hiddenFolderItemsInDrawer.shortcutIds)
            addAll(manuallyHiddenShortcutIds)
        }
    }
    val hiddenContactsInDrawer = remember(hiddenFolderItemsInDrawer, manuallyHiddenContactKeys) {
        buildSet {
            addAll(hiddenFolderItemsInDrawer.contactLookupKeys)
            addAll(manuallyHiddenContactKeys)
        }
    }
    val hiddenFoldersInDrawer = remember(hiddenFolderItemsInDrawer, manuallyHiddenFolderIds) {
        buildSet {
            addAll(hiddenFolderItemsInDrawer.nestedFolderIds)
            addAll(manuallyHiddenFolderIds)
        }
    }
    val hiddenAppsInHighlights = remember(
        hiddenHomeAppsInDrawer,
        hiddenFolderItemsInDrawer,
        manuallyHiddenAppKeys,
        state.settings.hideFolderAppsInDrawerHighlights
    ) {
        buildSet {
            addAll(manuallyHiddenAppKeys)
            addAll(hiddenHomeAppsInDrawer)
            if (state.settings.hideFolderAppsInDrawerHighlights) {
                addAll(hiddenFolderItemsInDrawer.appKeys)
            }
        }
    }
    val hiddenShortcutsInHighlights = remember(
        hiddenFolderItemsInDrawer,
        manuallyHiddenShortcutIds,
        state.settings.hideFolderAppsInDrawerHighlights
    ) {
        buildSet {
            addAll(manuallyHiddenShortcutIds)
            if (state.settings.hideFolderAppsInDrawerHighlights) {
                addAll(hiddenFolderItemsInDrawer.shortcutIds)
            }
        }
    }
    val hiddenContactsInHighlights = remember(
        hiddenFolderItemsInDrawer,
        manuallyHiddenContactKeys,
        state.settings.hideFolderAppsInDrawerHighlights
    ) {
        buildSet {
            addAll(manuallyHiddenContactKeys)
            if (state.settings.hideFolderAppsInDrawerHighlights) {
                addAll(hiddenFolderItemsInDrawer.contactLookupKeys)
            }
        }
    }
    val hiddenFoldersInHighlights = remember(
        hiddenFolderItemsInDrawer,
        manuallyHiddenFolderIds,
        state.settings.hideFolderAppsInDrawerHighlights
    ) {
        buildSet {
            addAll(manuallyHiddenFolderIds)
            if (state.settings.hideFolderAppsInDrawerHighlights) {
                addAll(hiddenFolderItemsInDrawer.nestedFolderIds)
            }
        }
    }

    val nowMillis = remember(state.appUsageStats, refreshKey, searchQuery) {
        System.currentTimeMillis()
    }

    val providedNotifiedAppKeys = LocalNotifiedAppKeys.current
    val allNotifiedAppKeys = remember(providedNotifiedAppKeys, notifications, allApps) {
        if (providedNotifiedAppKeys.isNotEmpty() || notifications.isEmpty()) {
            providedNotifiedAppKeys
        } else {
            computeNotifiedAppKeys(notifications, allApps)
        }
    }

    // Apps with active notifications (shown right after Folders and before Most Used when badges are enabled).
    // Includes apps placed inside folders or on Home so active notifications are always immediately reachable.
    val notifiedDrawerApps = remember(
        state.settings.showNotificationBadges,
        showNotificationsSection,
        allNotifiedAppKeys,
        appsByKey,
        manuallyHiddenAppKeys,
        pinnedDrawerAppKeySet,
        searchQuery
    ) {
        if (!showNotificationsSection || !state.settings.showNotificationBadges || searchQuery.isNotBlank() || allNotifiedAppKeys.isEmpty()) {
            emptyList()
        } else {
            allNotifiedAppKeys
                .filter { it !in manuallyHiddenAppKeys && it !in pinnedDrawerAppKeySet }
                .mapNotNull { appsByKey[it] }
        }
    }
    val notifiedDrawerAppKeys = remember(notifiedDrawerApps) {
        notifiedDrawerApps.mapTo(HashSet()) { it.key }
    }

    // Most Used section: up to 2 rows, caching Apps, Shortcuts, and Contacts together
    val mostUsedTiles = remember(
        state.appUsageStats,
        state.pinnedShortcuts,
        state.cachedContacts,
        showMostUsedSection,
        state.settings.mostUsedIncludeApps,
        state.settings.mostUsedIncludeShortcuts,
        state.settings.mostUsedIncludeContacts,
        state.settings.mostUsedDrawerLimit,
        hiddenAppsInHighlights,
        hiddenShortcutsInHighlights,
        hiddenContactsInHighlights,
        pinnedDrawerAppKeySet,
        pinnedDrawerShortcutIdSet,
        notifiedDrawerAppKeys,
        appsByKey,
        drawerCols,
        searchQuery,
        nowMillis
    ) {
        if (!showMostUsedSection || searchQuery.isNotBlank()) {
            emptyList()
        } else {
            val maxItems = MostUsedConfig.resolveDrawerLimit(state.settings.mostUsedDrawerLimit, drawerCols)
            val eligibleAppKeys = appsByKey.keys - hiddenAppsInHighlights - pinnedDrawerAppKeySet - notifiedDrawerAppKeys
            state.topMostUsedEntries(
                limit = maxItems + hiddenShortcutsInHighlights.size + pinnedDrawerShortcutIdSet.size + hiddenContactsInHighlights.size,
                availableAppKeys = eligibleAppKeys,
                nowMillis = nowMillis
            ).mapNotNull { entry ->
                when (entry) {
                    is MostUsedEntry.App -> appsByKey[entry.appKey]?.let { ResolvedMostUsedTile.AppTile(it) }
                    is MostUsedEntry.Shortcut -> {
                        if (entry.shortcutId in hiddenShortcutsInHighlights || entry.shortcutId in pinnedDrawerShortcutIdSet) null
                        else state.pinnedShortcuts[entry.shortcutId]?.let { ResolvedMostUsedTile.ShortcutTile(it) }
                    }
                    is MostUsedEntry.Contact -> {
                        if (entry.contact.lookupKey in hiddenContactsInHighlights) null
                        else ResolvedMostUsedTile.ContactTile(entry.contact)
                    }
                }
            }.take(maxItems)
        }
    }

    // Folders always come first in the drawer grid (Smart folders first, then user folders sorted A–Z)
    val drawerFolders = remember(
        state.drawerFolderIds,
        state.folders,
        showFoldersSection,
        state.settings.showMostUsedFolderInDrawer,
        state.settings.showNotificationsFolderInDrawer,
        state.settings.mostUsedIncludeApps,
        state.settings.mostUsedIncludeShortcuts,
        state.settings.mostUsedIncludeContacts,
        state.settings.mostUsedFolderLimit,
        state.appUsageStats,
        state.pinnedShortcuts,
        state.cachedContacts,
        allNotifiedAppKeys,
        manuallyHiddenFolderIds,
        hiddenFoldersInDrawer,
        appsByKey,
        searchQuery,
        nowMillis
    ) {
        val q = searchQuery.trim()
        if (q.isEmpty() && !showFoldersSection) return@remember emptyList()
        buildList {
            if (state.settings.showMostUsedFolderInDrawer) {
                state.resolveFolder(SmartFolders.MOST_USED_ID, appsByKey.keys, nowMillis)?.let { smart ->
                    if (q.isEmpty() || AppSearchMatcher.labelOrPackageMatchRank(smart.name, "", q) >= 0) {
                        add(smart)
                    }
                }
            }
            if (state.settings.showNotificationsFolderInDrawer) {
                state.resolveFolder(
                    folderId = SmartFolders.NOTIFICATIONS_ID,
                    availableAppKeys = appsByKey.keys,
                    nowMillis = nowMillis,
                    notifiedAppKeys = allNotifiedAppKeys
                )?.let { notifSmart ->
                    if (q.isEmpty() || AppSearchMatcher.labelOrPackageMatchRank(notifSmart.name, "", q) >= 0) {
                        add(notifSmart)
                    }
                }
            }
            if (q.isEmpty()) {
                state.drawerFolderIds
                    .filterNot { it in hiddenFoldersInDrawer }
                    .mapNotNull { state.folders[it] }
                    .sortedBy { it.name.lowercase() }
                    .forEach { add(it) }
            } else {
                // Keep all non-manually-hidden folders (including nested subfolders) searchable with T9/acronym/fuzzy
                state.folders.values
                    .filterNot { it.id in manuallyHiddenFolderIds }
                    .mapNotNull { folder ->
                        val rank = AppSearchMatcher.labelOrPackageMatchRank(folder.name, "", q)
                        if (rank >= 0) folder to rank else null
                    }
                    .sortedWith(compareBy<Pair<LauncherFolder, Int>> { it.second }.thenBy { it.first.name.lowercase() })
                    .forEach { add(it.first) }
            }
        }
    }

    // Unified Shortcuts + Pinned Contacts + Apps flowing right after Folders (no section headers)
    val unifiedTiles = remember(
        allApps,
        appsByKey,
        hiddenAppsInDrawer,
        hiddenShortcutsInDrawer,
        hiddenContactsInDrawer,
        manuallyHiddenAppKeys,
        manuallyHiddenShortcutIds,
        manuallyHiddenContactKeys,
        state.folders,
        state.drawerShortcutIds,
        state.pinnedShortcuts,
        state.drawerContactLookupKeys,
        state.cachedContacts,
        searchQuery
    ) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            val shortcuts = state.drawerShortcutIds
                .filterNot { it in hiddenShortcutsInDrawer }
                .mapNotNull { state.pinnedShortcuts[it] }
                .map { DrawerUnifiedTile.ShortcutTile(it) }
            val contacts = state.drawerContactLookupKeys
                .filterNot { it in hiddenContactsInDrawer }
                .mapNotNull { state.cachedContacts[it] }
                .map { DrawerUnifiedTile.ContactTile(it) }
            val apps = allApps
                .filterNot { it.key in hiddenAppsInDrawer }
                .map { DrawerUnifiedTile.AppTile(it) }
            (shortcuts + contacts + apps).sortedBy { it.sortLabel.lowercase() }
        } else {
            val appNameByPkg = allApps.associate { it.packageName to it.label }
            val ranked = mutableListOf<Pair<Int, DrawerUnifiedTile>>()

            state.pinnedShortcuts.values
                .filterNot { it.id in manuallyHiddenShortcutIds }
                .distinctBy { sc ->
                    if (!sc.shortcutId.isNullOrBlank()) "${sc.packageName}/${sc.shortcutId}" else sc.id
                }
                .forEach { sc ->
                    val directRank = AppSearchMatcher.labelOrPackageMatchRank(sc.label, sc.packageName, q)
                    val parentLabel = appNameByPkg[sc.packageName]
                    val parentRank = if (!parentLabel.isNullOrBlank()) {
                        val pRank = AppSearchMatcher.labelOrPackageMatchRank(parentLabel, "", q)
                        if (pRank >= 0) (pRank + 4).coerceAtMost(8) else -1
                    } else {
                        -1
                    }
                    val bestRank = listOf(directRank, parentRank).filter { it >= 0 }.minOrNull()
                    if (bestRank != null) {
                        ranked.add(bestRank to DrawerUnifiedTile.ShortcutTile(sc))
                    }
                }

            val searchableContactKeys = LinkedHashSet<String>().apply {
                addAll(state.drawerContactLookupKeys)
                state.folders.values.forEach { addAll(it.contactLookupKeys) }
            }
            searchableContactKeys
                .filterNot { it in manuallyHiddenContactKeys }
                .mapNotNull { state.cachedContacts[it] }
                .forEach { c ->
                    val nameRank = AppSearchMatcher.labelOrPackageMatchRank(c.displayName, "", q)
                    val digitsQ = q.filter { it.isDigit() }
                    val phoneDigits = c.primaryPhone?.filter { it.isDigit() }.orEmpty()
                    val phoneRank = when {
                        digitsQ.length >= 2 && phoneDigits.startsWith(digitsQ) -> 1
                        c.primaryPhone?.contains(q, ignoreCase = true) == true -> 2
                        digitsQ.length >= 2 && phoneDigits.contains(digitsQ) -> 2
                        else -> -1
                    }
                    val bestRank = listOf(nameRank, phoneRank).filter { it >= 0 }.minOrNull()
                    if (bestRank != null) {
                        ranked.add(bestRank to DrawerUnifiedTile.ContactTile(c))
                    }
                }

            allApps
                .filterNot { it.key in manuallyHiddenAppKeys }
                .forEach { app ->
                val rank = AppSearchMatcher.labelOrPackageMatchRank(app.label, app.packageName, q)
                if (rank >= 0) {
                    ranked.add(rank to DrawerUnifiedTile.AppTile(app))
                }
            }

            ranked
                .sortedWith(
                    compareBy<Pair<Int, DrawerUnifiedTile>> { it.first }
                        .thenBy { it.second.sortLabel.lowercase() }
                )
                .map { it.second }
        }
    }

    val isSearching = searchQuery.isNotBlank()

    // Recently Searched merged right after Folders & Most Used (excluding duplicates already shown above)
    val resolvedRecentSearches = remember(
        state.recentSearchItems,
        showRecentSearchesSection,
        state.settings.recentSearchIncludeApps,
        state.settings.recentSearchIncludeShortcuts,
        state.settings.recentSearchIncludeContacts,
        state.settings.recentSearchIncludeFolders,
        state.settings.recentSearchLimit,
        state.folders,
        state.pinnedShortcuts,
        state.cachedContacts,
        drawerFolders,
        pinnedDrawerAppKeySet,
        pinnedDrawerShortcutIdSet,
        mostUsedTiles,
        notifiedDrawerAppKeys,
        hiddenAppsInHighlights,
        hiddenShortcutsInHighlights,
        hiddenContactsInHighlights,
        hiddenFoldersInHighlights,
        appsByKey,
        isSearching,
        nowMillis
    ) {
        if (!showRecentSearchesSection || isSearching) {
            emptyList()
        } else {
            val shownFolderIds = drawerFolders.mapTo(HashSet()) { it.id }
            val muApps = mostUsedTiles.filterIsInstance<ResolvedMostUsedTile.AppTile>().mapTo(HashSet()) { it.app.key }
            val muShortcuts = mostUsedTiles.filterIsInstance<ResolvedMostUsedTile.ShortcutTile>().mapTo(HashSet()) { it.shortcut.id }
            val muContacts = mostUsedTiles.filterIsInstance<ResolvedMostUsedTile.ContactTile>().mapTo(HashSet()) { it.contact.lookupKey }
            val limit = state.settings.recentSearchLimit.coerceIn(
                RecentSearchConfig.MIN_LIMIT,
                RecentSearchConfig.MAX_LIMIT
            )
            state.recentSearchItems.mapNotNull { item ->
                when (item) {
                    is RecentSearchItem.App -> {
                        if (!state.settings.recentSearchIncludeApps || item.appKey in pinnedDrawerAppKeySet || item.appKey in muApps || item.appKey in notifiedDrawerAppKeys || item.appKey in hiddenAppsInHighlights) null
                        else appsByKey[item.appKey]?.let { ResolvedRecentSearch.AppItem(item, it) }
                    }
                    is RecentSearchItem.Shortcut -> {
                        if (!state.settings.recentSearchIncludeShortcuts || item.shortcutId in pinnedDrawerShortcutIdSet || item.shortcutId in muShortcuts || item.shortcutId in hiddenShortcutsInHighlights) null
                        else state.pinnedShortcuts[item.shortcutId]?.let { ResolvedRecentSearch.ShortcutItem(item, it) }
                    }
                    is RecentSearchItem.Folder -> {
                        if (!state.settings.recentSearchIncludeFolders || item.folderId in shownFolderIds || item.folderId in hiddenFoldersInHighlights) null
                        else state.resolveFolder(
                            folderId = item.folderId,
                            availableAppKeys = appsByKey.keys,
                            nowMillis = nowMillis,
                            notifiedAppKeys = allNotifiedAppKeys
                        )?.let {
                            ResolvedRecentSearch.FolderItem(item, it)
                        }
                    }
                    is RecentSearchItem.Contact -> {
                        if (!state.settings.recentSearchIncludeContacts || item.lookupKey in muContacts || item.lookupKey in hiddenContactsInHighlights) null
                        else state.cachedContacts[item.lookupKey]?.let { ResolvedRecentSearch.ContactItem(item, it) }
                    }
                }
            }.take(limit)
        }
    }

    // Exclude items already shown in Most Used or Recently Searched so
    // Folders -> Most Used -> Recently Searched -> Rest of Apps has zero duplicates
    val restUnifiedTiles = remember(unifiedTiles, pinnedDrawerAppKeySet, pinnedDrawerShortcutIdSet, notifiedDrawerAppKeys, mostUsedTiles, resolvedRecentSearches, isSearching) {
        if (isSearching || (pinnedDrawerAppKeySet.isEmpty() && pinnedDrawerShortcutIdSet.isEmpty() && notifiedDrawerAppKeys.isEmpty() && mostUsedTiles.isEmpty() && resolvedRecentSearches.isEmpty())) {
            unifiedTiles
        } else {
            val shownApps = HashSet<String>().apply {
                addAll(pinnedDrawerAppKeySet)
                addAll(notifiedDrawerAppKeys)
                mostUsedTiles.filterIsInstance<ResolvedMostUsedTile.AppTile>().forEach { add(it.app.key) }
                resolvedRecentSearches.filterIsInstance<ResolvedRecentSearch.AppItem>().forEach { add(it.app.key) }
            }
            val shownShortcuts = HashSet<String>().apply {
                addAll(pinnedDrawerShortcutIdSet)
                mostUsedTiles.filterIsInstance<ResolvedMostUsedTile.ShortcutTile>().forEach { add(it.shortcut.id) }
                resolvedRecentSearches.filterIsInstance<ResolvedRecentSearch.ShortcutItem>().forEach { add(it.shortcut.id) }
            }
            val shownContacts = HashSet<String>().apply {
                mostUsedTiles.filterIsInstance<ResolvedMostUsedTile.ContactTile>().forEach { add(it.contact.lookupKey) }
                resolvedRecentSearches.filterIsInstance<ResolvedRecentSearch.ContactItem>().forEach { add(it.contact.lookupKey) }
            }
            unifiedTiles.filterNot { tile ->
                when (tile) {
                    is DrawerUnifiedTile.AppTile -> tile.app.key in shownApps
                    is DrawerUnifiedTile.ShortcutTile -> tile.shortcut.id in shownShortcuts
                    is DrawerUnifiedTile.ContactTile -> tile.contact.lookupKey in shownContacts
                }
            }
        }
    }
    val visibleAppShortcuts = remember(isSearching, appShortcutSearchResults, unifiedTiles) {
        if (!isSearching || appShortcutSearchResults.isEmpty()) {
            emptyList()
        } else {
            val shownLauncherKeys = unifiedTiles
                .filterIsInstance<DrawerUnifiedTile.ShortcutTile>()
                .mapNotNull { tile ->
                    val sid = tile.shortcut.shortcutId
                    if (!sid.isNullOrBlank()) "${tile.shortcut.packageName}/$sid" else null
                }
                .toSet()
            appShortcutSearchResults.filterNot { item ->
                "${item.packageName}/${item.shortcutInfo.id}" in shownLauncherKeys
            }
        }
    }
    val visibleContacts = if (isSearching && hasContactsPermission) contactSearchResults else emptyList()

    val sortedFlatTiles = remember(unifiedTiles, sortMode, isSearching) {
        if (isSearching || sortMode == DrawerSortMode.SMART) {
            emptyList()
        } else {
            when (sortMode) {
                DrawerSortMode.SMART -> emptyList()
                DrawerSortMode.NAME -> unifiedTiles.sortedBy { it.sortLabel.lowercase() }
                DrawerSortMode.RECENTLY_INSTALLED -> unifiedTiles.sortedWith(
                    compareByDescending<DrawerUnifiedTile> { tile ->
                        if (tile is DrawerUnifiedTile.AppTile) tile.app.firstInstallTime else -1L
                    }.thenBy { it.sortLabel.lowercase() }
                )
                DrawerSortMode.RECENTLY_UPDATED -> unifiedTiles.sortedWith(
                    compareByDescending<DrawerUnifiedTile> { tile ->
                        if (tile is DrawerUnifiedTile.AppTile) tile.app.lastUpdateTime else -1L
                    }.thenBy { it.sortLabel.lowercase() }
                )
            }
        }
    }

    return AppDrawerCatalogData(
        manuallyHiddenAppKeys = manuallyHiddenAppKeys,
        manuallyHiddenShortcutIds = manuallyHiddenShortcutIds,
        manuallyHiddenContactKeys = manuallyHiddenContactKeys,
        totalCreatedFoldersCount = totalCreatedFoldersCount,
        totalAddedItemsCount = totalAddedItemsCount,
        totalHiddenItemsCount = totalHiddenItemsCount,
        filteredAllFolders = filteredAllFolders,
        filteredAddedTiles = filteredAddedTiles,
        filteredHiddenFolders = filteredHiddenFolders,
        filteredHiddenTiles = filteredHiddenTiles,
        sortedFlatTiles = sortedFlatTiles,
        hasReorderablePinnedItems = hasReorderablePinnedItems,
        showOtherAppsSection = showOtherAppsSection,
        pinnedDrawerTiles = pinnedDrawerTiles,
        notifiedDrawerApps = notifiedDrawerApps,
        mostUsedTiles = mostUsedTiles,
        drawerFolders = drawerFolders,
        unifiedTiles = unifiedTiles,
        isSearching = isSearching,
        resolvedRecentSearches = resolvedRecentSearches,
        restUnifiedTiles = restUnifiedTiles,
        visibleAppShortcuts = visibleAppShortcuts,
        visibleContacts = visibleContacts
    )
}

@Composable
internal fun rememberAppDrawerAzData(
    state: LauncherState,
    allApps: List<AppInfo>,
    catalog: AppDrawerCatalogData,
    selectedAzLetter: String?,
    filterMode: DrawerFilterMode,
    isAnyDragActive: Boolean,
    azRailPosition: DrawerAzRailPosition,
    isBottomAzPadMode: Boolean,
    showSections: Boolean
): AppDrawerAzData {
    val isSearching = catalog.isSearching
    val showOtherAppsSection = catalog.showOtherAppsSection
    val pinnedDrawerTiles = catalog.pinnedDrawerTiles
    val drawerFolders = catalog.drawerFolders
    val notifiedDrawerApps = catalog.notifiedDrawerApps
    val mostUsedTiles = catalog.mostUsedTiles
    val resolvedRecentSearches = catalog.resolvedRecentSearches
    val restUnifiedTiles = catalog.restUnifiedTiles
    val manuallyHiddenAppKeys = catalog.manuallyHiddenAppKeys
    val manuallyHiddenFolderIds = remember(state.hiddenDrawerItemKeys) {
        state.hiddenDrawerItemKeys.mapNotNullTo(HashSet()) { DrawerHiddenItemKeys.folderIdFrom(it) }
    }
    val manuallyHiddenShortcutIds = catalog.manuallyHiddenShortcutIds
    val manuallyHiddenContactKeys = catalog.manuallyHiddenContactKeys

    val effectiveSectionOrder = remember(state.settings.drawerSectionOrder, isSearching) {
        if (isSearching) DrawerSectionOption.DEFAULT_ORDER
        else DrawerSectionOption.sanitizeOrder(state.settings.drawerSectionOrder)
    }
    val activeOrderedSections = remember(
        effectiveSectionOrder,
        isSearching,
        showOtherAppsSection,
        pinnedDrawerTiles.size,
        drawerFolders.size,
        notifiedDrawerApps.size,
        mostUsedTiles.size,
        resolvedRecentSearches.size,
        restUnifiedTiles.size
    ) {
        effectiveSectionOrder.filter { sec ->
            when (sec) {
                DrawerSectionOption.PINNED -> pinnedDrawerTiles.isNotEmpty()
                DrawerSectionOption.FOLDERS -> drawerFolders.isNotEmpty()
                DrawerSectionOption.NOTIFICATIONS -> notifiedDrawerApps.isNotEmpty()
                DrawerSectionOption.MOST_USED -> mostUsedTiles.isNotEmpty()
                DrawerSectionOption.RECENT_SEARCHES -> resolvedRecentSearches.isNotEmpty()
                DrawerSectionOption.OTHER_APPS -> (isSearching || showOtherAppsSection) && restUnifiedTiles.isNotEmpty()
            }
        }
    }

    // Compute exact flat LazyVerticalGrid index where restUnifiedTiles starts
    val restStartIndex = remember(
        activeOrderedSections,
        pinnedDrawerTiles.size,
        resolvedRecentSearches.size,
        state.settings.recentSearchStyle,
        drawerFolders.size,
        notifiedDrawerApps.size,
        mostUsedTiles.size,
        restUnifiedTiles.size,
        showSections
    ) {
        var idx = 0
        for ((sectionPos, section) in activeOrderedSections.withIndex()) {
            if (section == DrawerSectionOption.OTHER_APPS) {
                if (showSections) idx += 1 // header_all_apps
                break
            }
            if (showSections) idx += 1
            idx += when (section) {
                DrawerSectionOption.PINNED -> pinnedDrawerTiles.size
                DrawerSectionOption.FOLDERS -> drawerFolders.size
                DrawerSectionOption.NOTIFICATIONS -> notifiedDrawerApps.size
                DrawerSectionOption.MOST_USED -> mostUsedTiles.size
                DrawerSectionOption.RECENT_SEARCHES -> if (state.settings.recentSearchStyle == RecentSearchStyleOption.ICON_GRID) {
                    resolvedRecentSearches.size
                } else {
                    1
                }
                DrawerSectionOption.OTHER_APPS -> 0
            }
            if (showSections && sectionPos < activeOrderedSections.lastIndex) {
                idx += 1 // divider
            }
        }
        idx
    }

    // Complete A–Z catalog: includes ALL installed apps (even those inside folders/Home) plus
    // shortcuts & contacts from the Drawer and from inside folders (including nested folders).
    val azCatalogTiles = remember(
        allApps,
        state.folders,
        state.drawerShortcutIds,
        state.pinnedShortcuts,
        state.drawerContactLookupKeys,
        state.cachedContacts,
        manuallyHiddenAppKeys,
        manuallyHiddenShortcutIds,
        manuallyHiddenContactKeys,
        isSearching,
        filterMode,
        azRailPosition
    ) {
        if (azRailPosition == DrawerAzRailPosition.OFF || isSearching || filterMode != DrawerFilterMode.ALL) {
            emptyList()
        } else {
            val shortcutIds = LinkedHashSet<String>().apply {
                addAll(state.drawerShortcutIds)
                state.folders.values.forEach { addAll(it.shortcutIds) }
            }
            val contactKeys = LinkedHashSet<String>().apply {
                addAll(state.drawerContactLookupKeys)
                state.folders.values.forEach { addAll(it.contactLookupKeys) }
            }
            val shortcuts = shortcutIds
                .filterNot { it in manuallyHiddenShortcutIds }
                .mapNotNull { state.pinnedShortcuts[it] }
                .map { DrawerUnifiedTile.ShortcutTile(it) }
            val contacts = contactKeys
                .filterNot { it in manuallyHiddenContactKeys }
                .mapNotNull { state.cachedContacts[it] }
                .map { DrawerUnifiedTile.ContactTile(it) }
            val apps = allApps
                .filterNot { it.key in manuallyHiddenAppKeys }
                .map { DrawerUnifiedTile.AppTile(it) }
            (shortcuts + contacts + apps)
                .distinctBy { it.stableKey }
                .sortedBy { it.sortLabel.lowercase() }
        }
    }

    // Build A–Z rail entries for every letter present anywhere in app/folder-item names (starts with OR contains)
    val azRailEntries = remember(azCatalogTiles, isSearching, azRailPosition) {
        if (azRailPosition == DrawerAzRailPosition.OFF || isSearching || azCatalogTiles.isEmpty()) {
            emptyList()
        } else {
            var hasHash = false
            val presentLetters = BooleanArray(26)
            azCatalogTiles.forEach { tile ->
                val trimmed = tile.sortLabel.trimStart()
                val firstCh = trimmed.firstOrNull()?.uppercaseChar()
                if (firstCh != null && firstCh !in 'A'..'Z') {
                    hasHash = true
                }
                for (ch in trimmed) {
                    val up = ch.uppercaseChar()
                    if (up in 'A'..'Z') {
                        presentLetters[up - 'A'] = true
                    } else if (ch.isDigit()) {
                        hasHash = true
                    }
                }
            }
            buildList {
                add(DrawerAzEntry("★"))
                if (hasHash) add(DrawerAzEntry("#"))
                for (i in 0 until 26) {
                    if (presentLetters[i]) {
                        add(DrawerAzEntry(('A' + i).toString()))
                    }
                }
            }
        }
    }

    // Active A–Z letter view: first all items starting with the letter, then all items containing it
    // (including items inside folders & nested folders, prioritizing word-initial matches).
    val azFilterResult = remember(selectedAzLetter, azCatalogTiles, isSearching) {
        val letter = selectedAzLetter?.takeIf { !isSearching && it != "★" }
            ?: return@remember null
        if (letter == "#") {
            val starts = azCatalogTiles
                .filter { tile ->
                    val ch = tile.sortLabel.trimStart().firstOrNull()?.uppercaseChar()
                    ch != null && ch !in 'A'..'Z'
                }
                .sortedBy { it.sortLabel.lowercase() }
            val startsKeys = starts.mapTo(HashSet()) { it.stableKey }
            val contains = azCatalogTiles
                .filter { tile ->
                    tile.stableKey !in startsKeys && tile.sortLabel.any { it.isDigit() }
                }
                .sortedBy { it.sortLabel.lowercase() }
            AzLetterFilterResult(letter = letter, startsWith = starts, contains = contains)
        } else {
            val targetChar = letter.firstOrNull()?.uppercaseChar() ?: return@remember null
            val starts = azCatalogTiles
                .filter { tile ->
                    tile.sortLabel.trimStart().firstOrNull()?.uppercaseChar() == targetChar
                }
                .sortedBy { it.sortLabel.lowercase() }
            val startsKeys = starts.mapTo(HashSet()) { it.stableKey }
            val contains = azCatalogTiles
                .filter { tile ->
                    tile.stableKey !in startsKeys &&
                        tile.sortLabel.contains(targetChar, ignoreCase = true)
                }
                .sortedWith(
                    compareByDescending<DrawerUnifiedTile> { tile ->
                        AppSearchMatcher.hasWordStartingWithChar(tile.sortLabel, targetChar)
                    }.thenBy { it.sortLabel.lowercase() }
                )
            AzLetterFilterResult(letter = letter, startsWith = starts, contains = contains)
        }
    }

    val showAzRail = (azRailPosition == DrawerAzRailPosition.LEFT || azRailPosition == DrawerAzRailPosition.RIGHT) &&
        !isSearching &&
        filterMode == DrawerFilterMode.ALL &&
        !isAnyDragActive &&
        azRailEntries.size >= 2

    val azPadLabels = remember(
        azCatalogTiles,
        filterMode,
        state.folders,
        state.drawerShortcutIds,
        state.pinnedDrawerShortcutIds,
        state.drawerContactLookupKeys,
        state.pinnedShortcuts,
        state.cachedContacts,
        state.pages,
        allApps,
        manuallyHiddenAppKeys,
        manuallyHiddenFolderIds,
        manuallyHiddenShortcutIds,
        manuallyHiddenContactKeys,
        isBottomAzPadMode,
        isSearching
    ) {
        if (!isBottomAzPadMode || isSearching) {
            emptyList()
        } else {
            when (filterMode) {
                DrawerFilterMode.ALL -> azCatalogTiles.map { it.sortLabel }
                DrawerFilterMode.FOLDERS -> state.folders.values
                    .filterNot { SmartFolders.isSmartFolder(it.id) }
                    .map { it.name }
                DrawerFilterMode.ADDED -> {
                    val scIds = LinkedHashSet<String>().apply {
                        addAll(state.drawerShortcutIds)
                        addAll(state.pinnedDrawerShortcutIds)
                        state.folders.values.forEach { addAll(it.shortcutIds) }
                        state.pages.forEach { p -> p.items.filterIsInstance<HomeItem.PinnedShortcutRef>().forEach { add(it.shortcutId) } }
                    }
                    val cKeys = LinkedHashSet<String>().apply {
                        addAll(state.drawerContactLookupKeys)
                        state.folders.values.forEach { addAll(it.contactLookupKeys) }
                        state.pages.forEach { p -> p.items.filterIsInstance<HomeItem.ContactRef>().forEach { add(it.lookupKey) } }
                    }
                    scIds.mapNotNull { state.pinnedShortcuts[it]?.label } +
                        cKeys.mapNotNull { state.cachedContacts[it]?.displayName }
                }
                DrawerFilterMode.HIDDEN -> {
                    val fLabels = state.drawerFolderIds
                        .filter { it in manuallyHiddenFolderIds }
                        .mapNotNull { state.folders[it]?.name }
                    val aLabels = allApps.filter { it.key in manuallyHiddenAppKeys }.map { it.label }
                    val sLabels = state.drawerShortcutIds
                        .filter { it in manuallyHiddenShortcutIds }
                        .mapNotNull { state.pinnedShortcuts[it]?.label }
                    val cLabels = state.drawerContactLookupKeys
                        .filter { it in manuallyHiddenContactKeys }
                        .mapNotNull { state.cachedContacts[it]?.displayName }
                    fLabels + aLabels + sLabels + cLabels
                }
            }
        }
    }

    val azPadGridRows = remember(azPadLabels, isBottomAzPadMode, isSearching) {
        if (!isBottomAzPadMode || isSearching || azPadLabels.isEmpty()) {
            emptyList()
        } else {
            val presentLetters = BooleanArray(26)
            val leadingDigits = BooleanArray(10)
            var hasLeadingSymbol = false
            azPadLabels.forEach { rawLabel ->
                val trimmed = rawLabel.trimStart()
                val first = trimmed.firstOrNull()
                if (first != null) {
                    when {
                        first in '0'..'9' -> leadingDigits[first - '0'] = true
                        !first.isLetter() -> hasLeadingSymbol = true
                    }
                }
                for (ch in trimmed) {
                    val up = ch.uppercaseChar()
                    if (up in 'A'..'Z') {
                        presentLetters[up - 'A'] = true
                    }
                }
            }
            fun letterRow(chars: CharRange): List<DrawerAzPadCell> = chars.map { c ->
                DrawerAzPadCell(
                    label = c.toString(),
                    hasMatches = presentLetters[c - 'A']
                )
            }
            buildList {
                val activeLeadingDigits = ('0'..'9').filter { d -> leadingDigits[d - '0'] }
                if (activeLeadingDigits.isNotEmpty()) {
                    add(
                        activeLeadingDigits.map { d ->
                            DrawerAzPadCell(
                                label = d.toString(),
                                hasMatches = true
                            )
                        }
                    )
                }
                add(letterRow('A'..'G'))
                add(letterRow('H'..'N'))
                add(letterRow('O'..'U'))
                val row4 = buildList {
                    for (c in 'V'..'Z') {
                        add(DrawerAzPadCell(label = c.toString(), hasMatches = presentLetters[c - 'A']))
                    }
                    if (hasLeadingSymbol) {
                        add(DrawerAzPadCell(label = "#", hasMatches = true))
                    }
                }
                add(row4)
            }
        }
    }

    return AppDrawerAzData(
        activeOrderedSections = activeOrderedSections,
        restStartIndex = restStartIndex,
        azRailEntries = azRailEntries,
        azFilterResult = azFilterResult,
        showAzRail = showAzRail,
        azPadGridRows = azPadGridRows
    )
}
