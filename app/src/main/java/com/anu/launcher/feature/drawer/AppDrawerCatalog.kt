package com.anu.launcher.feature.drawer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import com.anu.launcher.data.ContactsRepository
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AppSearchMatcher
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.ContactInfo
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.DrawerBrowseSection
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.DrawerHiddenItemKeys
import com.anu.launcher.model.DrawerPinnedItemKeys
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.DrawerViewType
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.FrequentConfig
import com.anu.launcher.model.FrequentEntry
import com.anu.launcher.model.NewlyInstalledConfig
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.feature.notifications.LocalNotificationLiveFeed

@Immutable
data class AppDrawerOverlayData(
    val allApps: List<AppInfo>,
    val appsByKey: Map<String, AppInfo>,
    val shortcutIcons: Map<String, ImageBitmap?>,
    val cachedContactPhotos: Map<String, ImageBitmap?>,
    val appShortcutSearchResults: List<AvailableAppShortcutItem> = emptyList(),
    val contactSearchResults: List<ContactInfo>,
    val hasContactsPermission: Boolean,
    val searchQuery: String,
    val selectedAzLetter: String? = null,
    val filterMode: DrawerFilterMode = DrawerFilterMode.ALL,
    val autoFocusSearch: Boolean,
    val refreshKey: Int = 0
)

@Immutable
data class AppDrawerOverlayDragState(
    val isDraggingOverHome: Boolean,
    val isDraggingInOverlay: Boolean,
    val draggedAppKey: String?,
    val draggedShortcutId: String? = null,
    val draggedContactLookupKey: String? = null,
    val hoverTarget: HoverTarget?
)

@Immutable
data class AppDrawerOverlayActions(
    val onSelectFilterMode: (DrawerFilterMode) -> Unit = {},
    val onSelectSortMode: (DrawerSortMode) -> Unit = {},
    val onSelectViewType: (DrawerViewType) -> Unit = {},
    val onSearchAutoFocusConsumed: () -> Unit,
    val onRegisterBounds: (key: String, rect: Rect) -> Unit,
    val onUnregisterBounds: (key: String) -> Unit,
    val onRegisterTopY: (Float) -> Unit = {},
    val onSearchQueryChange: (String) -> Unit,
    val onSelectAzLetter: (String?) -> Unit = {},
    val onClose: () -> Unit,
    val onCreateFolder: () -> Unit,
    val onReorderFavourites: () -> Unit = {},
    val onAddShortcut: () -> Unit,
    val onAddContact: () -> Unit,
    val onCreateContact: () -> Unit,
    val onOpenDrawerSections: () -> Unit = {},
    val onOpenSettings: () -> Unit,
    val onBackupLayout: () -> Unit,
    val onRestoreLayout: () -> Unit,
    val onRequestContactsPermission: () -> Unit,
    val onLaunchApp: (AppInfo) -> Unit,
    val onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    val onLaunchAvailableShortcut: (AvailableAppShortcutItem) -> Unit = {},
    val onPinAvailableShortcut: (AvailableAppShortcutItem) -> Unit = {},
    val onOpenContact: (CachedContact) -> Unit,
    val onDialContact: (CachedContact) -> Unit,
    val onMessageContact: (CachedContact) -> Unit,
    val onLongPressContact: (CachedContact) -> Unit,
    val onFolderClick: (LauncherFolder) -> Unit,
    val onClearUsageSuggestions: () -> Unit,
    val onStartDrag: (DragPayload, Offset) -> Unit,
    val onEndDrag: (wasShortLongPress: Boolean) -> Unit,
    val onRegisterScrollController: ((isScrolled: () -> Boolean, scrollToTop: () -> Unit) -> Unit)? = null,
    val onUnregisterScrollController: (() -> Unit)? = null,
    val onRegisterSearchOverlayCloser: ((isOpen: () -> Boolean, close: () -> Unit) -> Unit)? = null,
    val onUnregisterSearchOverlayCloser: (() -> Unit)? = null
)

internal sealed interface DrawerTile {
    val stableKey: String
    val sortLabel: String

    data class AppTile(val app: AppInfo) : DrawerTile {
        override val stableKey: String get() = "app_${app.key}"
        override val sortLabel: String get() = app.label
    }

    data class ShortcutTile(val shortcut: PinnedShortcut) : DrawerTile {
        override val stableKey: String get() = "shortcut_${shortcut.id}"
        override val sortLabel: String get() = shortcut.label
    }

    data class ContactTile(val contact: CachedContact) : DrawerTile {
        override val stableKey: String get() = "contact_${contact.lookupKey}"
        override val sortLabel: String get() = contact.displayName
    }

    data class FolderTile(val folder: LauncherFolder) : DrawerTile {
        override val stableKey: String get() = "folder_${folder.id}"
        override val sortLabel: String get() = folder.name
    }
}

internal data class DrawerAzResult(
    val letter: String,
    val startsWith: List<DrawerTile>,
    val contains: List<DrawerTile>
)

internal class AppDrawerCatalogData(
    val isSearching: Boolean,
    val totalFoldersCount: Int,
    val totalAddedCount: Int,
    val totalHiddenCount: Int,
    val hasReorderableFavourites: Boolean,
    val notifiedTiles: List<DrawerTile>,
    val favouriteTiles: List<DrawerTile>,
    val frequentTiles: List<DrawerTile>,
    val newlyInstalledTiles: List<DrawerTile>,
    val browseFolders: List<LauncherFolder>,
    val uncategorizedTiles: List<DrawerTile>,
    val searchMatchingFolders: List<LauncherFolder>,
    val searchMatchingTiles: List<DrawerTile>,
    val visibleAppShortcuts: List<AvailableAppShortcutItem>,
    val visibleContacts: List<ContactInfo>,
    val azPadRowsProvider: () -> List<List<DrawerAzPadCell>>,
    val azResult: DrawerAzResult?,
    val filteredFolders: List<LauncherFolder>,
    val filteredAddedTiles: List<DrawerTile>,
    val filteredHiddenFolders: List<LauncherFolder>,
    val filteredHiddenTiles: List<DrawerTile>,
    val sortedBrowseTiles: List<DrawerTile>
)

@Composable
internal fun rememberAppDrawerCatalog(
    state: LauncherState,
    effectiveApps: List<AppInfo>,
    allApps: List<AppInfo>,
    appsByKey: Map<String, AppInfo>,
    appShortcutSearchResults: List<AvailableAppShortcutItem>,
    contactSearchResults: List<ContactInfo>,
    hasContactsPermission: Boolean,
    searchQuery: String,
    selectedAzLetter: String?,
    filterMode: DrawerFilterMode,
    sortMode: DrawerSortMode,
    isWorkTabBrowsing: Boolean,
    refreshKey: Int,
    columns: Int
): AppDrawerCatalogData {
    val needsNotifiedKeys = !isWorkTabBrowsing && (
        state.settings.showNotificationsFolderInDrawer ||
            (searchQuery.isBlank() && selectedAzLetter == null && filterMode == DrawerFilterMode.ALL && sortMode == DrawerSortMode.SMART)
        )
    val notifiedAppKeys = if (needsNotifiedKeys) {
        LocalNotificationLiveFeed.current.notifiedAppKeys
    } else {
        emptyList()
    }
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

    val allCreatedFolders = remember(state.folders) {
        state.folders.values
            .filterNot { SmartFolders.isSmartFolder(it.id) }
            .sortedBy { it.name.lowercase() }
    }
    val allAddedTiles = remember(
        state.pinnedShortcuts,
        state.cachedContacts,
        state.drawerShortcutIds,
        state.pinnedDrawerItemOrder,
        state.drawerContactLookupKeys,
        state.folders,
        state.pages
    ) {
        val shortcuts = state.collectAddedShortcuts().map { DrawerTile.ShortcutTile(it) }
        val contacts = state.collectAddedContacts().map { DrawerTile.ContactTile(it) }
        (shortcuts + contacts).sortedBy { it.sortLabel.lowercase() }
    }
    val allHiddenFolders = remember(state.drawerFolderIds, state.folders, manuallyHiddenFolderIds) {
        if (manuallyHiddenFolderIds.isEmpty()) emptyList()
        else state.drawerFolderIds
            .filter { it in manuallyHiddenFolderIds }
            .mapNotNull { state.folders[it] }
            .sortedBy { it.name.lowercase() }
    }
    val allHiddenTiles = remember(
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
            val hApps = allApps.filter { it.key in manuallyHiddenAppKeys }.map { DrawerTile.AppTile(it) }
            val hShortcuts = state.drawerShortcutIds
                .filter { it in manuallyHiddenShortcutIds }
                .mapNotNull { state.pinnedShortcuts[it] }
                .map { DrawerTile.ShortcutTile(it) }
            val hContacts = state.drawerContactLookupKeys
                .filter { it in manuallyHiddenContactKeys }
                .mapNotNull { state.cachedContacts[it] }
                .map { DrawerTile.ContactTile(it) }
            (hShortcuts + hContacts + hApps).sortedBy { it.sortLabel.lowercase() }
        }
    }

    val nowMillis = remember(state.usageStats, refreshKey) { System.currentTimeMillis() }
    val isSearching = searchQuery.isNotBlank()
    val effectiveAppKeySet = remember(effectiveApps) { effectiveApps.mapTo(HashSet()) { it.key } }
    val isDefaultSectionedBrowse = !isSearching &&
        selectedAzLetter == null &&
        filterMode == DrawerFilterMode.ALL &&
        sortMode == DrawerSortMode.SMART &&
        !isWorkTabBrowsing
    val isFoldersSectionHidden = DrawerBrowseSection.FOLDERS in state.settings.hiddenDrawerSections

    val orderedPinnedTokens = remember(
        state.pinnedDrawerItemOrder,
        state.pinnedShortcuts,
        state.cachedContacts
    ) {
        state.orderedPinnedDrawerItemTokens()
    }

    // 0. Notifications section (active notified apps in live notification order)
    val notifiedTiles = remember(
        isDefaultSectionedBrowse,
        notifiedAppKeys,
        appsByKey,
        effectiveAppKeySet,
        manuallyHiddenAppKeys
    ) {
        if (!isDefaultSectionedBrowse || notifiedAppKeys.isEmpty()) {
            emptyList()
        } else {
            notifiedAppKeys
                .asSequence()
                .distinct()
                .filter { key -> key in effectiveAppKeySet && key !in manuallyHiddenAppKeys }
                .mapNotNull { key -> appsByKey[key]?.let { DrawerTile.AppTile(it) } }
                .toList()
        }
    }

    // 1. Favourites section
    val favouriteTiles = remember(
        isDefaultSectionedBrowse,
        orderedPinnedTokens,
        appsByKey,
        effectiveAppKeySet,
        state.pinnedShortcuts,
        state.cachedContacts,
        manuallyHiddenAppKeys,
        manuallyHiddenShortcutIds,
        manuallyHiddenContactKeys
    ) {
        if (!isDefaultSectionedBrowse || orderedPinnedTokens.isEmpty()) {
            emptyList()
        } else {
            buildList<DrawerTile> {
                orderedPinnedTokens.forEach { token ->
                    val appKey = DrawerPinnedItemKeys.appKeyFrom(token)
                    val scId = DrawerPinnedItemKeys.shortcutIdFrom(token)
                    val contactKey = DrawerPinnedItemKeys.contactLookupKeyFrom(token)
                    when {
                        appKey != null && appKey !in manuallyHiddenAppKeys && appKey in effectiveAppKeySet ->
                            appsByKey[appKey]?.let { add(DrawerTile.AppTile(it)) }
                        scId != null && scId !in manuallyHiddenShortcutIds ->
                            state.pinnedShortcuts[scId]?.let { add(DrawerTile.ShortcutTile(it)) }
                        contactKey != null && contactKey !in manuallyHiddenContactKeys ->
                            state.cachedContacts[contactKey]?.let { add(DrawerTile.ContactTile(it)) }
                    }
                }
            }
        }
    }
    val favouriteStableKeys = remember(favouriteTiles) {
        favouriteTiles.mapTo(HashSet(favouriteTiles.size)) { it.stableKey }
    }

    // 2. Frequent (unified Frecency blend, deduplicated against Favourites)
    val frequentTiles = remember(
        isDefaultSectionedBrowse,
        state.usageStats,
        state.folders,
        state.pinnedShortcuts,
        state.cachedContacts,
        state.settings.frequentIncludeApps,
        state.settings.frequentIncludeShortcuts,
        state.settings.frequentIncludeContacts,
        state.settings.frequentIncludeFolders,
        state.settings.frequentDrawerLimit,
        effectiveAppKeySet,
        appsByKey,
        manuallyHiddenAppKeys,
        manuallyHiddenFolderIds,
        manuallyHiddenShortcutIds,
        manuallyHiddenContactKeys,
        favouriteStableKeys,
        notifiedAppKeys,
        columns,
        nowMillis
    ) {
        if (!isDefaultSectionedBrowse) {
            emptyList()
        } else {
            val seen = HashSet<String>(favouriteStableKeys)
            val frequentLimit = FrequentConfig.resolveDrawerLimit(state.settings.frequentDrawerLimit, columns)
            val eligibleAppKeys = if (manuallyHiddenAppKeys.isEmpty()) {
                effectiveAppKeySet
            } else {
                effectiveAppKeySet - manuallyHiddenAppKeys
            }
            val topEntries = state.topFrequentEntries(
                limit = frequentLimit + seen.size + manuallyHiddenShortcutIds.size + manuallyHiddenContactKeys.size + manuallyHiddenFolderIds.size,
                availableAppKeys = eligibleAppKeys,
                nowMillis = nowMillis
            )
            val out = ArrayList<DrawerTile>(frequentLimit)
            for (entry in topEntries) {
                if (out.size >= frequentLimit) break
                val tile: DrawerTile? = when (entry) {
                    is FrequentEntry.App -> appsByKey[entry.appKey]?.let { DrawerTile.AppTile(it) }
                    is FrequentEntry.Shortcut -> {
                        if (entry.shortcutId in manuallyHiddenShortcutIds) null
                        else state.pinnedShortcuts[entry.shortcutId]?.let { DrawerTile.ShortcutTile(it) }
                    }
                    is FrequentEntry.Contact -> {
                        if (entry.contact.lookupKey in manuallyHiddenContactKeys) null
                        else DrawerTile.ContactTile(entry.contact)
                    }
                    is FrequentEntry.Folder -> {
                        if (entry.folderId in manuallyHiddenFolderIds) null
                        else state.resolveFolder(
                            folderId = entry.folderId,
                            availableAppKeys = appsByKey.keys,
                            nowMillis = nowMillis,
                            notifiedAppKeys = notifiedAppKeys
                        )?.let { DrawerTile.FolderTile(it) }
                    }
                }
                if (tile != null && seen.add(tile.stableKey)) {
                    out.add(tile)
                }
            }
            out
        }
    }

    // 3. Newly Installed section
    val newlyInstalledTiles = remember(
        isDefaultSectionedBrowse,
        effectiveApps,
        state.usageStats,
        manuallyHiddenAppKeys,
        favouriteStableKeys,
        nowMillis
    ) {
        if (!isDefaultSectionedBrowse) {
            emptyList()
        } else {
            NewlyInstalledConfig.resolveNewlyInstalledApps(effectiveApps, state, nowMillis)
                .filter { app -> app.key !in manuallyHiddenAppKeys && "app_${app.key}" !in favouriteStableKeys }
                .map { DrawerTile.AppTile(it) }
        }
    }

    // 4. Folders section (Smart folders + user drawer folders A-Z)
    val browseFolders = remember(
        isDefaultSectionedBrowse,
        state.drawerFolderIds,
        state.folders,
        state.settings.showFrequentFolderInDrawer,
        state.settings.showNotificationsFolderInDrawer,
        state.settings.showOtherAppsFolderInDrawer,
        state.settings.frequentIncludeApps,
        state.settings.frequentIncludeShortcuts,
        state.settings.frequentIncludeContacts,
        state.settings.frequentIncludeFolders,
        state.settings.frequentFolderLimit,
        state.usageStats,
        state.pinnedShortcuts,
        state.cachedContacts,
        manuallyHiddenFolderIds,
        effectiveAppKeySet,
        appsByKey,
        notifiedAppKeys,
        nowMillis
    ) {
        if (!isDefaultSectionedBrowse) {
            emptyList()
        } else {
            buildList {
                if (state.settings.showFrequentFolderInDrawer) {
                    state.resolveFolder(SmartFolders.FREQUENT_ID, appsByKey.keys, nowMillis)?.let { add(it) }
                }
                if (state.settings.showNotificationsFolderInDrawer) {
                    state.resolveFolder(SmartFolders.NOTIFICATIONS_ID, appsByKey.keys, nowMillis, notifiedAppKeys)?.let { add(it) }
                }
                state.drawerFolderIds
                    .filterNot { it in manuallyHiddenFolderIds }
                    .mapNotNull { state.folders[it] }
                    .sortedBy { it.name.lowercase() }
                    .forEach { add(it) }
                if (state.settings.showOtherAppsFolderInDrawer) {
                    state.resolveFolder(SmartFolders.OTHER_APPS_ID, effectiveAppKeySet, nowMillis)?.let { add(it) }
                }
            }
        }
    }

    // 5. Rest of Apps not in any folder (respects Other smart folder when enabled so uncategorized apps aren't duplicated)
    val uncategorizedTiles = remember(
        isDefaultSectionedBrowse,
        effectiveApps,
        state.folders,
        state.drawerShortcutIds,
        state.pinnedShortcuts,
        state.drawerContactLookupKeys,
        state.cachedContacts,
        state.settings.showOtherAppsFolderInDrawer,
        isFoldersSectionHidden,
        manuallyHiddenAppKeys,
        manuallyHiddenShortcutIds,
        manuallyHiddenContactKeys
    ) {
        if (!isDefaultSectionedBrowse) {
            emptyList()
        } else {
            val folderAppKeys = HashSet<String>()
            val folderShortcutIds = HashSet<String>()
            val folderContactKeys = HashSet<String>()
            if (!isFoldersSectionHidden) {
                state.folders.values.forEach { f ->
                    folderAppKeys.addAll(f.appKeys)
                    folderShortcutIds.addAll(f.shortcutIds)
                    folderContactKeys.addAll(f.contactLookupKeys)
                }
            }
            val looseShortcuts = state.drawerShortcutIds
                .filter { it !in folderShortcutIds && it !in manuallyHiddenShortcutIds }
                .mapNotNull { state.pinnedShortcuts[it] }
                .map { DrawerTile.ShortcutTile(it) }
            val looseContacts = state.drawerContactLookupKeys
                .filter { it !in folderContactKeys && it !in manuallyHiddenContactKeys }
                .mapNotNull { state.cachedContacts[it] }
                .map { DrawerTile.ContactTile(it) }
            val uncategorizedApps = if (state.settings.showOtherAppsFolderInDrawer && !isFoldersSectionHidden) {
                emptyList()
            } else {
                effectiveApps
                    .filter { it.key !in folderAppKeys && it.key !in manuallyHiddenAppKeys }
                    .map { DrawerTile.AppTile(it) }
            }
            (looseShortcuts + looseContacts + uncategorizedApps)
                .distinctBy { it.stableKey }
                .sortedBy { it.sortLabel.lowercase() }
        }
    }

    // Complete A-Z catalog computed lazily only when non-Smart sort, Work tab, or A-Z letter filter is active.
    val needsAzResult = selectedAzLetter != null && !isSearching && filterMode == DrawerFilterMode.ALL && selectedAzLetter != "★"
    val needsBrowseAllTiles = needsAzResult || (!isSearching && (sortMode != DrawerSortMode.SMART || isWorkTabBrowsing))
    val browseAllTiles = remember(
        needsBrowseAllTiles,
        isWorkTabBrowsing,
        effectiveApps,
        state.folders,
        state.drawerShortcutIds,
        state.pinnedDrawerItemOrder,
        state.pinnedShortcuts,
        state.drawerContactLookupKeys,
        state.cachedContacts,
        manuallyHiddenAppKeys,
        manuallyHiddenShortcutIds,
        manuallyHiddenContactKeys
    ) {
        if (!needsBrowseAllTiles) {
            emptyList()
        } else {
            val apps = effectiveApps
                .filterNot { it.key in manuallyHiddenAppKeys }
                .map { DrawerTile.AppTile(it) }
            if (isWorkTabBrowsing) {
                apps.sortedBy { it.sortLabel.lowercase() }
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
                    .map { DrawerTile.ShortcutTile(it) }
                val contacts = contactKeys
                    .filterNot { it in manuallyHiddenContactKeys }
                    .mapNotNull { state.cachedContacts[it] }
                    .map { DrawerTile.ContactTile(it) }
                (shortcuts + contacts + apps)
                    .distinctBy { it.stableKey }
                    .sortedBy { it.sortLabel.lowercase() }
            }
        }
    }

    val azEligibleFolders = remember(
        needsAzResult,
        isWorkTabBrowsing,
        state.folders,
        state.settings.showFrequentFolderInDrawer,
        state.settings.showNotificationsFolderInDrawer,
        state.settings.showOtherAppsFolderInDrawer,
        state.settings.frequentIncludeApps,
        state.settings.frequentIncludeShortcuts,
        state.settings.frequentIncludeContacts,
        state.settings.frequentIncludeFolders,
        state.settings.frequentFolderLimit,
        state.usageStats,
        state.pinnedShortcuts,
        state.cachedContacts,
        manuallyHiddenFolderIds,
        appsByKey,
        notifiedAppKeys,
        nowMillis
    ) {
        if (!needsAzResult || isWorkTabBrowsing) {
            emptyList()
        } else {
            buildList {
                if (state.settings.showFrequentFolderInDrawer) {
                    state.resolveFolder(SmartFolders.FREQUENT_ID, appsByKey.keys, nowMillis)?.let { add(it) }
                }
                if (state.settings.showNotificationsFolderInDrawer) {
                    state.resolveFolder(SmartFolders.NOTIFICATIONS_ID, appsByKey.keys, nowMillis, notifiedAppKeys)?.let { add(it) }
                }
                if (state.settings.showOtherAppsFolderInDrawer) {
                    state.resolveFolder(
                        SmartFolders.OTHER_APPS_ID,
                        SmartFolders.personalAndCloneAppKeys(appsByKey),
                        nowMillis
                    )?.let { add(it) }
                }
                state.folders.values
                    .filterNot { SmartFolders.isSmartFolder(it.id) || it.id in manuallyHiddenFolderIds }
                    .forEach { add(it) }
            }
        }
    }

    val azCatalogTiles = remember(needsAzResult, browseAllTiles, azEligibleFolders) {
        if (!needsAzResult) {
            emptyList()
        } else if (azEligibleFolders.isEmpty()) {
            browseAllTiles
        } else {
            (azEligibleFolders.map { DrawerTile.FolderTile(it) } + browseAllTiles)
                .sortedBy { it.sortLabel.lowercase() }
        }
    }

    // Lazily build A-Z pad grid rows on first swipe-up onto the search bar (zero upfront sort work).
    val azPadRowsProvider: () -> List<List<DrawerAzPadCell>> = remember(
        isWorkTabBrowsing,
        effectiveApps,
        state.folders,
        state.drawerShortcutIds,
        state.pinnedDrawerItemOrder,
        state.pinnedShortcuts,
        state.drawerContactLookupKeys,
        state.cachedContacts,
        manuallyHiddenAppKeys,
        manuallyHiddenFolderIds,
        manuallyHiddenShortcutIds,
        manuallyHiddenContactKeys,
        state.settings.showFrequentFolderInDrawer,
        state.settings.showNotificationsFolderInDrawer,
        state.settings.showOtherAppsFolderInDrawer,
        notifiedAppKeys
    ) {
        var cachedRows: List<List<DrawerAzPadCell>>? = null
        {
            cachedRows ?: buildAzPadGridRowsFromLabels(
                buildList {
                    effectiveApps.forEach { app ->
                        if (app.key !in manuallyHiddenAppKeys) add(app.label)
                    }
                    if (!isWorkTabBrowsing) {
                        val shortcutIds = LinkedHashSet<String>().apply {
                            addAll(state.drawerShortcutIds)
                            addAll(state.pinnedDrawerShortcutIds)
                            state.folders.values.forEach { addAll(it.shortcutIds) }
                        }
                        shortcutIds.forEach { sid ->
                            if (sid !in manuallyHiddenShortcutIds) {
                                state.pinnedShortcuts[sid]?.label?.let { add(it) }
                            }
                        }
                        val contactKeys = LinkedHashSet<String>().apply {
                            addAll(state.drawerContactLookupKeys)
                            addAll(state.pinnedDrawerContactLookupKeys)
                            state.folders.values.forEach { addAll(it.contactLookupKeys) }
                        }
                        contactKeys.forEach { ck ->
                            if (ck !in manuallyHiddenContactKeys) {
                                state.cachedContacts[ck]?.displayName?.let { add(it) }
                            }
                        }
                        if (state.settings.showFrequentFolderInDrawer) add("Frequent")
                        if (state.settings.showNotificationsFolderInDrawer && notifiedAppKeys.isNotEmpty()) add("Notifications")
                        if (state.settings.showOtherAppsFolderInDrawer) add("Other")
                        state.folders.values.forEach { f ->
                            if (!SmartFolders.isSmartFolder(f.id) && f.id !in manuallyHiddenFolderIds) {
                                add(f.name)
                            }
                        }
                    }
                }
            ).also { cachedRows = it }
        }
    }

    val searchMatchingFolders = remember(
        isSearching,
        searchQuery,
        filterMode,
        state.folders,
        state.settings.showFrequentFolderInDrawer,
        state.settings.showNotificationsFolderInDrawer,
        state.settings.showOtherAppsFolderInDrawer,
        manuallyHiddenFolderIds,
        appsByKey,
        notifiedAppKeys,
        nowMillis
    ) {
        if (!isSearching || filterMode != DrawerFilterMode.ALL) {
            emptyList()
        } else {
            val q = searchQuery.trim()
            val ranked = mutableListOf<Pair<Int, LauncherFolder>>()
            if (state.settings.showFrequentFolderInDrawer) {
                state.resolveFolder(SmartFolders.FREQUENT_ID, appsByKey.keys, nowMillis)?.let { smart ->
                    val r = AppSearchMatcher.labelOrPackageMatchRank(smart.name, "", q)
                    if (r >= 0) ranked.add(r to smart)
                }
            }
            if (state.settings.showNotificationsFolderInDrawer) {
                state.resolveFolder(SmartFolders.NOTIFICATIONS_ID, appsByKey.keys, nowMillis, notifiedAppKeys)?.let { smart ->
                    val r = AppSearchMatcher.labelOrPackageMatchRank(smart.name, "", q)
                    if (r >= 0) ranked.add(r to smart)
                }
            }
            if (state.settings.showOtherAppsFolderInDrawer) {
                state.resolveFolder(SmartFolders.OTHER_APPS_ID, SmartFolders.personalAndCloneAppKeys(appsByKey), nowMillis)?.let { smart ->
                    val r = AppSearchMatcher.labelOrPackageMatchRank(smart.name, "", q)
                    if (r >= 0) ranked.add(r to smart)
                }
            }
            state.folders.values
                .filterNot { it.id in manuallyHiddenFolderIds }
                .forEach { f ->
                    val r = AppSearchMatcher.labelOrPackageMatchRank(f.name, "", q)
                    if (r >= 0) ranked.add(r to f)
                }
            ranked
                .sortedWith(compareBy<Pair<Int, LauncherFolder>> { it.first }.thenBy { it.second.name.lowercase() })
                .map { it.second }
        }
    }

    val appNameByPkg = remember(effectiveApps) {
        effectiveApps.associate { it.packageName to it.label }
    }
    val searchMatchingTiles = remember(
        isSearching,
        searchQuery,
        effectiveApps,
        appNameByPkg,
        state.pinnedShortcuts,
        state.cachedContacts,
        state.drawerContactLookupKeys,
        state.pinnedDrawerItemOrder,
        state.folders,
        manuallyHiddenAppKeys,
        manuallyHiddenShortcutIds,
        manuallyHiddenContactKeys,
        filterMode
    ) {
        if (!isSearching || filterMode != DrawerFilterMode.ALL) {
            emptyList()
        } else {
            val q = searchQuery.trim()
            val ranked = mutableListOf<Pair<Int, DrawerTile>>()

            state.pinnedShortcuts.values
                .filterNot { it.id in manuallyHiddenShortcutIds }
                .distinctBy { sc ->
                    if (!sc.shortcutId.isNullOrBlank()) {
                        val profileSuffix = if (sc.userSerialNumber >= 0L) "#u${sc.userSerialNumber}" else ""
                        "${sc.packageName}/${sc.shortcutId}$profileSuffix"
                    } else {
                        sc.id
                    }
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
                    val bestRank = when {
                        directRank >= 0 && parentRank >= 0 -> minOf(directRank, parentRank)
                        directRank >= 0 -> directRank
                        parentRank >= 0 -> parentRank
                        else -> -1
                    }
                    if (bestRank >= 0) ranked.add(bestRank to DrawerTile.ShortcutTile(sc))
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
                    val r = ContactsRepository.matchRank(c, q, digitsQ)
                    if (r >= 0) ranked.add(r to DrawerTile.ContactTile(c))
                }

            effectiveApps
                .filterNot { it.key in manuallyHiddenAppKeys }
                .forEach { app ->
                    val r = AppSearchMatcher.labelOrPackageMatchRank(app.label, app.packageName, q)
                    if (r >= 0) ranked.add(r to DrawerTile.AppTile(app))
                }

            ranked
                .sortedWith(compareBy<Pair<Int, DrawerTile>> { it.first }.thenBy { it.second.sortLabel.lowercase() })
                .map { it.second }
        }
    }

    val azResult = remember(selectedAzLetter, azCatalogTiles, isSearching, filterMode) {
        val letter = selectedAzLetter?.takeIf { !isSearching && filterMode == DrawerFilterMode.ALL && it != "★" }
            ?: return@remember null
        // azCatalogTiles is already sorted by sortLabel.lowercase()
        if (letter == "#") {
            val starts = azCatalogTiles.filter { tile ->
                val ch = tile.sortLabel.trimStart().firstOrNull()?.uppercaseChar()
                ch != null && ch !in 'A'..'Z'
            }
            val startsKeys = starts.mapTo(HashSet()) { it.stableKey }
            val contains = azCatalogTiles.filter {
                it.stableKey !in startsKeys && it.sortLabel.any { c -> c.isDigit() }
            }
            DrawerAzResult(letter = letter, startsWith = starts, contains = contains)
        } else {
            val targetChar = letter.firstOrNull()?.uppercaseChar()
            if (targetChar == null) {
                DrawerAzResult(letter = letter, startsWith = emptyList(), contains = emptyList())
            } else {
                val starts = azCatalogTiles.filter {
                    it.sortLabel.trimStart().firstOrNull()?.uppercaseChar() == targetChar
                }
                val startsKeys = starts.mapTo(HashSet()) { it.stableKey }
                val contains = azCatalogTiles
                    .filter { it.stableKey !in startsKeys && it.sortLabel.contains(targetChar, ignoreCase = true) }
                    .sortedWith(
                        compareByDescending<DrawerTile> {
                            AppSearchMatcher.hasWordStartingWithChar(it.sortLabel, targetChar)
                        }.thenBy { it.sortLabel.lowercase() }
                    )
                DrawerAzResult(letter = letter, startsWith = starts, contains = contains)
            }
        }
    }

    val filteredFolders = remember(allCreatedFolders, searchQuery, filterMode) {
        if (filterMode != DrawerFilterMode.FOLDERS) emptyList()
        else filterDrawerFolders(allCreatedFolders, searchQuery)
    }
    val filteredAddedTiles = remember(allAddedTiles, searchQuery, filterMode) {
        if (filterMode != DrawerFilterMode.ADDED) emptyList()
        else filterDrawerTiles(allAddedTiles, searchQuery)
    }
    val filteredHiddenFolders = remember(allHiddenFolders, searchQuery, filterMode) {
        if (filterMode != DrawerFilterMode.HIDDEN) emptyList()
        else filterDrawerFolders(allHiddenFolders, searchQuery)
    }
    val filteredHiddenTiles = remember(allHiddenTiles, searchQuery, filterMode) {
        if (filterMode != DrawerFilterMode.HIDDEN) emptyList()
        else filterDrawerTiles(allHiddenTiles, searchQuery)
    }

    val sortedBrowseTiles = remember(browseAllTiles, sortMode, isSearching, isWorkTabBrowsing) {
        if (isSearching || (sortMode == DrawerSortMode.SMART && !isWorkTabBrowsing)) {
            emptyList()
        } else {
            val timestampOf: ((AppInfo) -> Long)? = when (sortMode) {
                DrawerSortMode.RECENTLY_INSTALLED -> AppInfo::firstInstallTime
                DrawerSortMode.RECENTLY_UPDATED -> AppInfo::lastUpdateTime
                DrawerSortMode.SMART, DrawerSortMode.NAME -> null
            }
            if (timestampOf == null) browseAllTiles
            else browseAllTiles.sortedWith(
                compareByDescending<DrawerTile> { if (it is DrawerTile.AppTile) timestampOf(it.app) else -1L }
                    .thenBy { it.sortLabel.lowercase() }
            )
        }
    }

    val visibleAppShortcuts = remember(isSearching, appShortcutSearchResults, searchMatchingTiles) {
        if (!isSearching || appShortcutSearchResults.isEmpty()) {
            emptyList()
        } else {
            val shownKeys = searchMatchingTiles
                .filterIsInstance<DrawerTile.ShortcutTile>()
                .mapNotNull { tile ->
                    val sid = tile.shortcut.shortcutId
                    if (!sid.isNullOrBlank()) "${tile.shortcut.packageName}/$sid" else null
                }
                .toSet()
            appShortcutSearchResults.filterNot { item ->
                "${item.packageName}/${item.shortcutInfo.id}" in shownKeys
            }
        }
    }
    val visibleContacts = if (isSearching && hasContactsPermission) contactSearchResults else emptyList()

    return AppDrawerCatalogData(
        isSearching = isSearching,
        totalFoldersCount = allCreatedFolders.size,
        totalAddedCount = allAddedTiles.size,
        totalHiddenCount = allHiddenFolders.size + allHiddenTiles.size,
        hasReorderableFavourites = orderedPinnedTokens.size >= 2,
        notifiedTiles = notifiedTiles,
        favouriteTiles = favouriteTiles,
        frequentTiles = frequentTiles,
        newlyInstalledTiles = newlyInstalledTiles,
        browseFolders = browseFolders,
        uncategorizedTiles = uncategorizedTiles,
        searchMatchingFolders = searchMatchingFolders,
        searchMatchingTiles = searchMatchingTiles,
        visibleAppShortcuts = visibleAppShortcuts,
        visibleContacts = visibleContacts,
        azPadRowsProvider = azPadRowsProvider,
        azResult = azResult,
        filteredFolders = filteredFolders,
        filteredAddedTiles = filteredAddedTiles,
        filteredHiddenFolders = filteredHiddenFolders,
        filteredHiddenTiles = filteredHiddenTiles,
        sortedBrowseTiles = sortedBrowseTiles
    )
}

private inline fun <T> filterAndSortByRank(
    source: List<T>,
    query: String,
    rankOf: (T, String) -> Int,
    crossinline labelOf: (T) -> String
): List<T> {
    val q = query.trim()
    if (q.isEmpty()) return source
    return source
        .mapNotNull { item -> rankOf(item, q).takeIf { it >= 0 }?.let { item to it } }
        .sortedWith(compareBy<Pair<T, Int>> { it.second }.thenBy { labelOf(it.first).lowercase() })
        .map { it.first }
}

private fun filterDrawerFolders(source: List<LauncherFolder>, query: String): List<LauncherFolder> =
    filterAndSortByRank(source, query, { f, q -> AppSearchMatcher.labelOrPackageMatchRank(f.name, "", q) }, LauncherFolder::name)

private fun filterDrawerTiles(source: List<DrawerTile>, query: String): List<DrawerTile> =
    filterAndSortByRank(
        source = source,
        query = query,
        rankOf = { tile, q ->
            when (tile) {
                is DrawerTile.AppTile -> AppSearchMatcher.labelOrPackageMatchRank(tile.app.label, tile.app.packageName, q)
                is DrawerTile.ShortcutTile -> AppSearchMatcher.labelOrPackageMatchRank(tile.shortcut.label, tile.shortcut.packageName, q)
                is DrawerTile.ContactTile -> ContactsRepository.matchRank(tile.contact, q)
                is DrawerTile.FolderTile -> AppSearchMatcher.labelOrPackageMatchRank(tile.folder.name, "", q)
            }
        },
        labelOf = DrawerTile::sortLabel
    )
