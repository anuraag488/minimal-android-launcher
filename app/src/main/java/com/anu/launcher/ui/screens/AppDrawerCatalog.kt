package com.anu.launcher.ui.screens

import com.anu.launcher.model.HomeScreenPlacedItems

import androidx.compose.runtime.Immutable

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.anu.launcher.data.ContactsRepository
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
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.MostUsedConfig
import com.anu.launcher.model.RecentlyUsedConfig
import com.anu.launcher.model.MostUsedEntry
import com.anu.launcher.model.NewlyInstalledConfig
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.RecentlyUsedItem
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

    data class ContactTile(val contact: CachedContact) : ResolvedPinnedDrawerTile {
        override val stableKey: String get() = "pinned_contact_${contact.lookupKey}"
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

internal sealed interface ResolvedRecentlyUsedItem {
    val rawItem: RecentlyUsedItem
    val itemId: String
    val label: String

    data class AppItem(
        override val rawItem: RecentlyUsedItem.App,
        val app: AppInfo
    ) : ResolvedRecentlyUsedItem {
        override val itemId: String get() = rawItem.id
        override val label: String get() = app.label
    }

    data class ShortcutItem(
        override val rawItem: RecentlyUsedItem.Shortcut,
        val shortcut: PinnedShortcut
    ) : ResolvedRecentlyUsedItem {
        override val itemId: String get() = rawItem.id
        override val label: String get() = shortcut.label
    }

    data class FolderItem(
        override val rawItem: RecentlyUsedItem.Folder,
        val folder: LauncherFolder
    ) : ResolvedRecentlyUsedItem {
        override val itemId: String get() = rawItem.id
        override val label: String get() = folder.name
    }

    data class ContactItem(
        override val rawItem: RecentlyUsedItem.Contact,
        val contact: CachedContact
    ) : ResolvedRecentlyUsedItem {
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
    val newlyInstalledDrawerApps: List<AppInfo>,
    val notifiedDrawerApps: List<AppInfo>,
    val mostUsedTiles: List<ResolvedMostUsedTile>,
    val drawerFolders: List<LauncherFolder>,
    val unifiedTiles: List<DrawerUnifiedTile>,
    val isSearching: Boolean,
    val resolvedRecentlyUsed: List<ResolvedRecentlyUsedItem>,
    val restUnifiedTiles: List<DrawerUnifiedTile>,
    val visibleAppShortcuts: List<AvailableAppShortcutItem>,
    val visibleContacts: List<ContactInfo>
)

internal class AppDrawerAzData(
    val activeOrderedSections: List<DrawerSectionOption>,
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
        state.pinnedDrawerItemOrder,
        state.drawerContactLookupKeys,
        state.folders,
        state.pages
    ) {
        val addedShortcuts = state.collectAddedShortcuts().map { DrawerUnifiedTile.ShortcutTile(it) }
        val addedContacts = state.collectAddedContacts().map { DrawerUnifiedTile.ContactTile(it) }
        (addedShortcuts + addedContacts).sortedBy { it.sortLabel.lowercase() }
    }
    val totalAddedItemsCount = allAddedTiles.size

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
        state.pinnedDrawerItemOrder,
        state.pinnedShortcuts,
        state.cachedContacts
    ) {
        state.orderedPinnedDrawerItemTokens()
    }
    val hasReorderablePinnedItems = orderedPinnedTokens.size >= 2

    val showPinnedSection = state.settings.isDrawerSectionVisible(DrawerSectionOption.PINNED)
    val showNewlyInstalledSection = state.settings.isDrawerSectionVisible(DrawerSectionOption.NEWLY_INSTALLED)
    val showFoldersSection = state.settings.isDrawerSectionVisible(DrawerSectionOption.FOLDERS)
    val showNotificationsSection = state.settings.isDrawerSectionVisible(DrawerSectionOption.NOTIFICATIONS)
    val showMostUsedSection = state.settings.isDrawerSectionVisible(DrawerSectionOption.MOST_USED)
    val showRecentlyUsedSection = state.settings.isDrawerSectionVisible(DrawerSectionOption.RECENTLY_USED)
    val showOtherAppsSection = state.settings.isDrawerSectionVisible(DrawerSectionOption.OTHER_APPS)

    val pinnedDrawerTiles = remember(
        orderedPinnedTokens,
        showPinnedSection,
        appsByKey,
        state.pinnedShortcuts,
        state.cachedContacts,
        manuallyHiddenAppKeys,
        manuallyHiddenShortcutIds,
        manuallyHiddenContactKeys,
        searchQuery
    ) {
        if (!showPinnedSection || searchQuery.isNotBlank() || orderedPinnedTokens.isEmpty()) {
            emptyList()
        } else {
            buildList<ResolvedPinnedDrawerTile> {
                orderedPinnedTokens.forEach { token ->
                    val appKey = DrawerPinnedItemKeys.appKeyFrom(token)
                    val scId = DrawerPinnedItemKeys.shortcutIdFrom(token)
                    val contactKey = DrawerPinnedItemKeys.contactLookupKeyFrom(token)
                    when {
                        appKey != null && appKey !in manuallyHiddenAppKeys ->
                            appsByKey[appKey]?.let { add(ResolvedPinnedDrawerTile.AppTile(it)) }
                        scId != null && scId !in manuallyHiddenShortcutIds ->
                            state.pinnedShortcuts[scId]?.let { add(ResolvedPinnedDrawerTile.ShortcutTile(it)) }
                        contactKey != null && contactKey !in manuallyHiddenContactKeys ->
                            state.cachedContacts[contactKey]?.let { add(ResolvedPinnedDrawerTile.ContactTile(it)) }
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
    val pinnedDrawerContactKeySet = remember(pinnedDrawerTiles) {
        pinnedDrawerTiles
            .filterIsInstance<ResolvedPinnedDrawerTile.ContactTile>()
            .mapTo(HashSet()) { it.contact.lookupKey }
    }

    val hiddenHomeItemsInDrawer = remember(
        state.pages,
        state.folders,
        state.settings.hideHomeAppsInDrawer
    ) {
        if (state.settings.hideHomeAppsInDrawer) state.homeScreenPlacedItems() else HomeScreenPlacedItems()
    }
    val hiddenFolderItemsInDrawer = remember(
        state.drawerFolderIds,
        state.folders,
        state.settings.hideFolderAppsMode
    ) {
        state.folderItemsHiddenInDrawer()
    }
    val hiddenAppsInDrawer = remember(hiddenHomeItemsInDrawer, hiddenFolderItemsInDrawer, manuallyHiddenAppKeys) {
        buildSet {
            addAll(hiddenHomeItemsInDrawer.appKeys)
            addAll(hiddenFolderItemsInDrawer.appKeys)
            addAll(manuallyHiddenAppKeys)
        }
    }
    val hiddenShortcutsInDrawer = remember(hiddenHomeItemsInDrawer, hiddenFolderItemsInDrawer, manuallyHiddenShortcutIds) {
        buildSet {
            addAll(hiddenHomeItemsInDrawer.shortcutIds)
            addAll(hiddenFolderItemsInDrawer.shortcutIds)
            addAll(manuallyHiddenShortcutIds)
        }
    }
    val hiddenContactsInDrawer = remember(hiddenHomeItemsInDrawer, hiddenFolderItemsInDrawer, manuallyHiddenContactKeys) {
        buildSet {
            addAll(hiddenHomeItemsInDrawer.contactLookupKeys)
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
        hiddenHomeItemsInDrawer,
        hiddenFolderItemsInDrawer,
        manuallyHiddenAppKeys,
        state.settings.hideFolderAppsInDrawerHighlights
    ) {
        buildSet {
            addAll(manuallyHiddenAppKeys)
            addAll(hiddenHomeItemsInDrawer.appKeys)
            if (state.settings.hideFolderAppsInDrawerHighlights) {
                addAll(hiddenFolderItemsInDrawer.appKeys)
            }
        }
    }
    val hiddenShortcutsInHighlights = remember(
        hiddenHomeItemsInDrawer,
        hiddenFolderItemsInDrawer,
        manuallyHiddenShortcutIds,
        state.settings.hideFolderAppsInDrawerHighlights
    ) {
        buildSet {
            addAll(manuallyHiddenShortcutIds)
            addAll(hiddenHomeItemsInDrawer.shortcutIds)
            if (state.settings.hideFolderAppsInDrawerHighlights) {
                addAll(hiddenFolderItemsInDrawer.shortcutIds)
            }
        }
    }
    val hiddenContactsInHighlights = remember(
        hiddenHomeItemsInDrawer,
        hiddenFolderItemsInDrawer,
        manuallyHiddenContactKeys,
        state.settings.hideFolderAppsInDrawerHighlights
    ) {
        buildSet {
            addAll(manuallyHiddenContactKeys)
            addAll(hiddenHomeItemsInDrawer.contactLookupKeys)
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

    val nowMillis = remember(state.usageStats, refreshKey) {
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

    // Newly installed apps (shown until either 3 days elapse or the user opens the app).
    val newlyInstalledDrawerApps = remember(
        allApps,
        state.usageStats,
        showNewlyInstalledSection,
        manuallyHiddenAppKeys,
        pinnedDrawerAppKeySet,
        searchQuery,
        nowMillis
    ) {
        if (!showNewlyInstalledSection || searchQuery.isNotBlank()) {
            emptyList()
        } else {
            NewlyInstalledConfig.resolveNewlyInstalledApps(allApps, state, nowMillis)
                .filter { it.key !in manuallyHiddenAppKeys && it.key !in pinnedDrawerAppKeySet }
        }
    }
    val newlyInstalledDrawerAppKeys = remember(newlyInstalledDrawerApps) {
        newlyInstalledDrawerApps.mapTo(HashSet()) { it.key }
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
        newlyInstalledDrawerAppKeys,
        searchQuery
    ) {
        if (!showNotificationsSection || !state.settings.showNotificationBadges || searchQuery.isNotBlank() || allNotifiedAppKeys.isEmpty()) {
            emptyList()
        } else {
            allNotifiedAppKeys
                .filter { it !in manuallyHiddenAppKeys && it !in pinnedDrawerAppKeySet && it !in newlyInstalledDrawerAppKeys }
                .mapNotNull { appsByKey[it] }
        }
    }
    val notifiedDrawerAppKeys = remember(notifiedDrawerApps) {
        notifiedDrawerApps.mapTo(HashSet()) { it.key }
    }

    // Most Used section: up to 2 rows, caching Apps, Shortcuts, and Contacts together
    val mostUsedTiles = remember(
        state.usageStats,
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
        pinnedDrawerContactKeySet,
        newlyInstalledDrawerAppKeys,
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
            val eligibleAppKeys = appsByKey.keys - hiddenAppsInHighlights - pinnedDrawerAppKeySet - newlyInstalledDrawerAppKeys - notifiedDrawerAppKeys
            state.topMostUsedEntries(
                limit = maxItems + hiddenShortcutsInHighlights.size + pinnedDrawerShortcutIdSet.size + hiddenContactsInHighlights.size + pinnedDrawerContactKeySet.size,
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
                        if (entry.contact.lookupKey in hiddenContactsInHighlights || entry.contact.lookupKey in pinnedDrawerContactKeySet) null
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
        state.settings.showOtherAppsFolderInDrawer,
        state.settings.mostUsedIncludeApps,
        state.settings.mostUsedIncludeShortcuts,
        state.settings.mostUsedIncludeContacts,
        state.settings.mostUsedFolderLimit,
        state.usageStats,
        state.pinnedShortcuts,
        state.cachedContacts,
        allNotifiedAppKeys,
        manuallyHiddenFolderIds,
        hiddenFoldersInDrawer,
        allApps,
        appsByKey,
        searchQuery,
        nowMillis
    ) {
        resolveDrawerFolders(
            state = state,
            allApps = allApps,
            appsByKey = appsByKey,
            allNotifiedAppKeys = allNotifiedAppKeys,
            showFoldersSection = showFoldersSection,
            manuallyHiddenFolderIds = manuallyHiddenFolderIds,
            hiddenFoldersInDrawer = hiddenFoldersInDrawer,
            searchQuery = searchQuery,
            nowMillis = nowMillis
        )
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
        buildDrawerUnifiedTiles(
            state = state,
            allApps = allApps,
            hiddenAppsInDrawer = hiddenAppsInDrawer,
            hiddenShortcutsInDrawer = hiddenShortcutsInDrawer,
            hiddenContactsInDrawer = hiddenContactsInDrawer,
            manuallyHiddenAppKeys = manuallyHiddenAppKeys,
            manuallyHiddenShortcutIds = manuallyHiddenShortcutIds,
            manuallyHiddenContactKeys = manuallyHiddenContactKeys,
            searchQuery = searchQuery
        )
    }

    val isSearching = searchQuery.isNotBlank()

    // Recently Searched merged right after Folders & Most Used (excluding duplicates already shown above)
    val resolvedRecentlyUsed = remember(
        state.recentlyUsedItems,
        showRecentlyUsedSection,
        state.settings.recentlyUsedIncludeApps,
        state.settings.recentlyUsedIncludeShortcuts,
        state.settings.recentlyUsedIncludeContacts,
        state.settings.recentlyUsedIncludeFolders,
        state.settings.recentlyUsedLimit,
        state.folders,
        state.pinnedShortcuts,
        state.cachedContacts,
        drawerFolders,
        pinnedDrawerAppKeySet,
        pinnedDrawerShortcutIdSet,
        pinnedDrawerContactKeySet,
        newlyInstalledDrawerAppKeys,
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
        if (!showRecentlyUsedSection || isSearching) {
            emptyList()
        } else {
            buildDrawerRecentlyUsed(
                state = state,
                appsByKey = appsByKey,
                allNotifiedAppKeys = allNotifiedAppKeys,
                drawerFolders = drawerFolders,
                pinnedDrawerAppKeySet = pinnedDrawerAppKeySet,
                pinnedDrawerShortcutIdSet = pinnedDrawerShortcutIdSet,
                pinnedDrawerContactKeySet = pinnedDrawerContactKeySet,
                newlyInstalledDrawerAppKeys = newlyInstalledDrawerAppKeys,
                notifiedDrawerAppKeys = notifiedDrawerAppKeys,
                mostUsedTiles = mostUsedTiles,
                hiddenAppsInHighlights = hiddenAppsInHighlights,
                hiddenShortcutsInHighlights = hiddenShortcutsInHighlights,
                hiddenContactsInHighlights = hiddenContactsInHighlights,
                hiddenFoldersInHighlights = hiddenFoldersInHighlights,
                nowMillis = nowMillis
            )
        }
    }

    // Exclude items already shown in Pinned, Most Used, or Recently Used so
    // Pinned -> Folders -> Most Used -> Recently Used -> Rest of Apps has zero duplicates
    val restUnifiedTiles = remember(unifiedTiles, pinnedDrawerAppKeySet, pinnedDrawerShortcutIdSet, pinnedDrawerContactKeySet, newlyInstalledDrawerAppKeys, notifiedDrawerAppKeys, mostUsedTiles, resolvedRecentlyUsed, isSearching) {
        if (isSearching) {
            unifiedTiles
        } else {
            excludeShownFromUnifiedTiles(
                unifiedTiles = unifiedTiles,
                pinnedDrawerAppKeySet = pinnedDrawerAppKeySet,
                pinnedDrawerShortcutIdSet = pinnedDrawerShortcutIdSet,
                pinnedDrawerContactKeySet = pinnedDrawerContactKeySet,
                newlyInstalledDrawerAppKeys = newlyInstalledDrawerAppKeys,
                notifiedDrawerAppKeys = notifiedDrawerAppKeys,
                mostUsedTiles = mostUsedTiles,
                resolvedRecentlyUsed = resolvedRecentlyUsed
            )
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
        newlyInstalledDrawerApps = newlyInstalledDrawerApps,
        notifiedDrawerApps = notifiedDrawerApps,
        mostUsedTiles = mostUsedTiles,
        drawerFolders = drawerFolders,
        unifiedTiles = unifiedTiles,
        isSearching = isSearching,
        resolvedRecentlyUsed = resolvedRecentlyUsed,
        restUnifiedTiles = restUnifiedTiles,
        visibleAppShortcuts = visibleAppShortcuts,
        visibleContacts = visibleContacts
    )
}

private fun matchAzRank(label: String, letter: String): Int {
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

private fun filterAndRankFolders(
    source: List<LauncherFolder>,
    query: String,
    azLetter: String?
): List<LauncherFolder> {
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

private fun filterAndRankTiles(
    source: List<DrawerUnifiedTile>,
    query: String,
    azLetter: String?
): List<DrawerUnifiedTile> {
    val q = query.trim()
    if (q.isNotEmpty()) {
        return source
            .mapNotNull { tile ->
                val rank = when (tile) {
                    is DrawerUnifiedTile.AppTile ->
                        AppSearchMatcher.labelOrPackageMatchRank(tile.app.label, tile.app.packageName, q)
                    is DrawerUnifiedTile.ShortcutTile ->
                        AppSearchMatcher.labelOrPackageMatchRank(tile.shortcut.label, tile.shortcut.packageName, q)
                    is DrawerUnifiedTile.ContactTile -> ContactsRepository.matchRank(tile.contact, q)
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

private fun resolveDrawerFolders(
    state: LauncherState,
    allApps: List<AppInfo>,
    appsByKey: Map<String, AppInfo>,
    allNotifiedAppKeys: List<String>,
    showFoldersSection: Boolean,
    manuallyHiddenFolderIds: Set<String>,
    hiddenFoldersInDrawer: Set<String>,
    searchQuery: String,
    nowMillis: Long
): List<LauncherFolder> {
    val q = searchQuery.trim()
    if (q.isEmpty() && !showFoldersSection) return emptyList()
    val profileAppKeys = if (state.settings.showOtherAppsFolderInDrawer) {
        allApps.mapTo(LinkedHashSet(allApps.size)) { it.key }
    } else {
        emptySet()
    }
    return buildList {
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
            if (state.settings.showOtherAppsFolderInDrawer) {
                state.resolveFolder(SmartFolders.OTHER_APPS_ID, profileAppKeys, nowMillis)?.let { add(it) }
            }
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
            if (state.settings.showOtherAppsFolderInDrawer) {
                state.resolveFolder(SmartFolders.OTHER_APPS_ID, profileAppKeys, nowMillis)?.let { otherSmart ->
                    if (AppSearchMatcher.labelOrPackageMatchRank(otherSmart.name, "", q) >= 0) {
                        add(otherSmart)
                    }
                }
            }
        }
    }
}

private fun buildDrawerUnifiedTiles(
    state: LauncherState,
    allApps: List<AppInfo>,
    hiddenAppsInDrawer: Set<String>,
    hiddenShortcutsInDrawer: Set<String>,
    hiddenContactsInDrawer: Set<String>,
    manuallyHiddenAppKeys: Set<String>,
    manuallyHiddenShortcutIds: Set<String>,
    manuallyHiddenContactKeys: Set<String>,
    searchQuery: String
): List<DrawerUnifiedTile> {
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
        return (shortcuts + contacts + apps).sortedBy { it.sortLabel.lowercase() }
    }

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
        addAll(state.pinnedDrawerContactLookupKeys)
        state.folders.values.forEach { addAll(it.contactLookupKeys) }
    }
    val digitsQ = q.filter { it.isDigit() }
    searchableContactKeys
        .filterNot { it in manuallyHiddenContactKeys }
        .mapNotNull { state.cachedContacts[it] }
        .forEach { c ->
            val bestRank = ContactsRepository.matchRank(c, q, digitsQ)
            if (bestRank >= 0) {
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

    return ranked
        .sortedWith(
            compareBy<Pair<Int, DrawerUnifiedTile>> { it.first }
                .thenBy { it.second.sortLabel.lowercase() }
        )
        .map { it.second }
}

private fun buildDrawerRecentlyUsed(
    state: LauncherState,
    appsByKey: Map<String, AppInfo>,
    allNotifiedAppKeys: List<String>,
    drawerFolders: List<LauncherFolder>,
    pinnedDrawerAppKeySet: Set<String>,
    pinnedDrawerShortcutIdSet: Set<String>,
    pinnedDrawerContactKeySet: Set<String>,
    newlyInstalledDrawerAppKeys: Set<String>,
    notifiedDrawerAppKeys: Set<String>,
    mostUsedTiles: List<ResolvedMostUsedTile>,
    hiddenAppsInHighlights: Set<String>,
    hiddenShortcutsInHighlights: Set<String>,
    hiddenContactsInHighlights: Set<String>,
    hiddenFoldersInHighlights: Set<String>,
    nowMillis: Long
): List<ResolvedRecentlyUsedItem> {
    val shownFolderIds = drawerFolders.mapTo(HashSet()) { it.id }
    val muApps = mostUsedTiles.filterIsInstance<ResolvedMostUsedTile.AppTile>().mapTo(HashSet()) { it.app.key }
    val muShortcuts = mostUsedTiles.filterIsInstance<ResolvedMostUsedTile.ShortcutTile>().mapTo(HashSet()) { it.shortcut.id }
    val muContacts = mostUsedTiles.filterIsInstance<ResolvedMostUsedTile.ContactTile>().mapTo(HashSet()) { it.contact.lookupKey }
    val limit = state.settings.recentlyUsedLimit.coerceIn(
        RecentlyUsedConfig.MIN_LIMIT,
        RecentlyUsedConfig.MAX_LIMIT
    )
    return state.recentlyUsedItems.mapNotNull { item ->
        when (item) {
            is RecentlyUsedItem.App -> {
                if (!state.settings.recentlyUsedIncludeApps || item.appKey in pinnedDrawerAppKeySet || item.appKey in newlyInstalledDrawerAppKeys || item.appKey in muApps || item.appKey in notifiedDrawerAppKeys || item.appKey in hiddenAppsInHighlights) null
                else appsByKey[item.appKey]?.let { ResolvedRecentlyUsedItem.AppItem(item, it) }
            }
            is RecentlyUsedItem.Shortcut -> {
                if (!state.settings.recentlyUsedIncludeShortcuts || item.shortcutId in pinnedDrawerShortcutIdSet || item.shortcutId in muShortcuts || item.shortcutId in hiddenShortcutsInHighlights) null
                else state.pinnedShortcuts[item.shortcutId]?.let { ResolvedRecentlyUsedItem.ShortcutItem(item, it) }
            }
            is RecentlyUsedItem.Folder -> {
                if (!state.settings.recentlyUsedIncludeFolders || item.folderId in shownFolderIds || item.folderId in hiddenFoldersInHighlights) null
                else state.resolveFolder(
                    folderId = item.folderId,
                    availableAppKeys = appsByKey.keys,
                    nowMillis = nowMillis,
                    notifiedAppKeys = allNotifiedAppKeys
                )?.let {
                    ResolvedRecentlyUsedItem.FolderItem(item, it)
                }
            }
            is RecentlyUsedItem.Contact -> {
                if (!state.settings.recentlyUsedIncludeContacts || item.lookupKey in pinnedDrawerContactKeySet || item.lookupKey in muContacts || item.lookupKey in hiddenContactsInHighlights) null
                else state.cachedContacts[item.lookupKey]?.let { ResolvedRecentlyUsedItem.ContactItem(item, it) }
            }
        }
    }.take(limit)
}

private fun excludeShownFromUnifiedTiles(
    unifiedTiles: List<DrawerUnifiedTile>,
    pinnedDrawerAppKeySet: Set<String>,
    pinnedDrawerShortcutIdSet: Set<String>,
    pinnedDrawerContactKeySet: Set<String>,
    newlyInstalledDrawerAppKeys: Set<String>,
    notifiedDrawerAppKeys: Set<String>,
    mostUsedTiles: List<ResolvedMostUsedTile>,
    resolvedRecentlyUsed: List<ResolvedRecentlyUsedItem>
): List<DrawerUnifiedTile> {
    if (
        pinnedDrawerAppKeySet.isEmpty() &&
        pinnedDrawerShortcutIdSet.isEmpty() &&
        pinnedDrawerContactKeySet.isEmpty() &&
        newlyInstalledDrawerAppKeys.isEmpty() &&
        notifiedDrawerAppKeys.isEmpty() &&
        mostUsedTiles.isEmpty() &&
        resolvedRecentlyUsed.isEmpty()
    ) {
        return unifiedTiles
    }
    val shownApps = HashSet<String>().apply {
        addAll(pinnedDrawerAppKeySet)
        addAll(newlyInstalledDrawerAppKeys)
        addAll(notifiedDrawerAppKeys)
        mostUsedTiles.filterIsInstance<ResolvedMostUsedTile.AppTile>().forEach { add(it.app.key) }
        resolvedRecentlyUsed.filterIsInstance<ResolvedRecentlyUsedItem.AppItem>().forEach { add(it.app.key) }
    }
    val shownShortcuts = HashSet<String>().apply {
        addAll(pinnedDrawerShortcutIdSet)
        mostUsedTiles.filterIsInstance<ResolvedMostUsedTile.ShortcutTile>().forEach { add(it.shortcut.id) }
        resolvedRecentlyUsed.filterIsInstance<ResolvedRecentlyUsedItem.ShortcutItem>().forEach { add(it.shortcut.id) }
    }
    val shownContacts = HashSet<String>().apply {
        addAll(pinnedDrawerContactKeySet)
        mostUsedTiles.filterIsInstance<ResolvedMostUsedTile.ContactTile>().forEach { add(it.contact.lookupKey) }
        resolvedRecentlyUsed.filterIsInstance<ResolvedRecentlyUsedItem.ContactItem>().forEach { add(it.contact.lookupKey) }
    }
    return unifiedTiles.filterNot { tile ->
        when (tile) {
            is DrawerUnifiedTile.AppTile -> tile.app.key in shownApps
            is DrawerUnifiedTile.ShortcutTile -> tile.shortcut.id in shownShortcuts
            is DrawerUnifiedTile.ContactTile -> tile.contact.lookupKey in shownContacts
        }
    }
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
    isBottomAzPadMode: Boolean
): AppDrawerAzData {
    val isSearching = catalog.isSearching
    val showOtherAppsSection = catalog.showOtherAppsSection
    val pinnedDrawerTiles = catalog.pinnedDrawerTiles
    val newlyInstalledDrawerApps = catalog.newlyInstalledDrawerApps
    val drawerFolders = catalog.drawerFolders
    val notifiedDrawerApps = catalog.notifiedDrawerApps
    val mostUsedTiles = catalog.mostUsedTiles
    val resolvedRecentlyUsed = catalog.resolvedRecentlyUsed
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
        newlyInstalledDrawerApps.size,
        drawerFolders.size,
        notifiedDrawerApps.size,
        mostUsedTiles.size,
        resolvedRecentlyUsed.size,
        restUnifiedTiles.size
    ) {
        effectiveSectionOrder.filter { sec ->
            when (sec) {
                DrawerSectionOption.PINNED -> pinnedDrawerTiles.isNotEmpty()
                DrawerSectionOption.NEWLY_INSTALLED -> newlyInstalledDrawerApps.isNotEmpty()
                DrawerSectionOption.FOLDERS -> drawerFolders.isNotEmpty()
                DrawerSectionOption.NOTIFICATIONS -> notifiedDrawerApps.isNotEmpty()
                DrawerSectionOption.MOST_USED -> mostUsedTiles.isNotEmpty()
                DrawerSectionOption.RECENTLY_USED -> resolvedRecentlyUsed.isNotEmpty()
                DrawerSectionOption.OTHER_APPS -> (isSearching || showOtherAppsSection) && restUnifiedTiles.isNotEmpty()
            }
        }
    }

    // Complete A–Z catalog: includes ALL installed apps (even those inside folders/Home) plus
    // shortcuts & contacts from the Drawer and from inside folders (including nested folders).
    // Also populated when a letter is chosen from Smart Hub's floating A–Z pad even if Drawer rail is Off.
    val needsAzCatalog = azRailPosition != DrawerAzRailPosition.OFF || selectedAzLetter != null
    val azCatalogTiles = remember(
        allApps,
        state.folders,
        state.drawerShortcutIds,
        state.pinnedDrawerItemOrder,
        state.pinnedShortcuts,
        state.drawerContactLookupKeys,
        state.cachedContacts,
        manuallyHiddenAppKeys,
        manuallyHiddenShortcutIds,
        manuallyHiddenContactKeys,
        isSearching,
        filterMode,
        needsAzCatalog
    ) {
        if (!needsAzCatalog || isSearching || filterMode != DrawerFilterMode.ALL) {
            emptyList()
        } else {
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
    // Cached per letter so gliding back and forth across letters is O(1).
    val azFilterCache = remember(azCatalogTiles) { HashMap<String, AzLetterFilterResult>(28) }
    val azFilterResult = remember(selectedAzLetter, azCatalogTiles, isSearching) {
        val letter = selectedAzLetter?.takeIf { !isSearching && it != "★" }
            ?: return@remember null
        azFilterCache.getOrPut(letter) {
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
                val targetChar = letter.firstOrNull()?.uppercaseChar()
                if (targetChar == null) {
                    AzLetterFilterResult(letter = letter, startsWith = emptyList(), contains = emptyList())
                } else {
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
        state.pinnedDrawerItemOrder,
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
                DrawerFilterMode.ADDED ->
                    state.collectAddedShortcuts().map { it.label } +
                        state.collectAddedContacts().map { it.displayName }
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
        if (!isBottomAzPadMode || isSearching) emptyList()
        else buildAzPadGridRowsFromLabels(azPadLabels)
    }

    return AppDrawerAzData(
        activeOrderedSections = activeOrderedSections,
        azRailEntries = azRailEntries,
        azFilterResult = azFilterResult,
        showAzRail = showAzRail,
        azPadGridRows = azPadGridRows
    )
}

internal fun buildAzPadGridRowsFromLabels(labels: List<String>): List<List<DrawerAzPadCell>> {
    if (labels.isEmpty()) return emptyList()
    val presentLetters = BooleanArray(26)
    val leadingDigits = BooleanArray(10)
    var hasLeadingSymbol = false
    labels.forEach { rawLabel ->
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
        DrawerAzPadCell(label = c.toString(), hasMatches = presentLetters[c - 'A'])
    }
    return buildList {
        val activeDigits = ('0'..'9').filter { d -> leadingDigits[d - '0'] }
        if (activeDigits.isNotEmpty()) {
            add(activeDigits.map { d -> DrawerAzPadCell(label = d.toString(), hasMatches = true) })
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
