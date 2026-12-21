package com.anu.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.ContactsRepository
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AppSearchMatcher
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.HideFolderAppsMode
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.model.HiddenFolderItemsInDrawer
import com.anu.launcher.model.AppProfileType

data class DrawerPickerSelection(
    val appKeys: List<String> = emptyList(),
    val shortcutIds: List<String> = emptyList(),
    val contactLookupKeys: List<String> = emptyList(),
    val folderIds: List<String> = emptyList()
)

private enum class DrawerPickerCategory(val label: String) {
    ALL("All"),
    APPS("Apps"),
    SHORTCUTS("Shortcuts"),
    CONTACTS("Contacts"),
    FOLDERS("Folders")
}

private sealed interface DrawerPickerEntry {
    val token: String
    val label: String
    val subtitle: String?
    val category: DrawerPickerCategory
    val isHiddenInDrawer: Boolean
    val isAlreadyPlaced: Boolean
    val alreadyPlacedLabel: String?

    data class AppEntry(
        val app: AppInfo,
        override val isHiddenInDrawer: Boolean,
        override val isAlreadyPlaced: Boolean,
        override val alreadyPlacedLabel: String?
    ) : DrawerPickerEntry {
        override val token: String get() = "app:${app.key}"
        override val label: String get() = app.label
        override val subtitle: String? get() = null
        override val category: DrawerPickerCategory get() = DrawerPickerCategory.APPS
    }

    data class ShortcutEntry(
        val shortcut: PinnedShortcut,
        override val subtitle: String?,
        override val isHiddenInDrawer: Boolean,
        override val isAlreadyPlaced: Boolean,
        override val alreadyPlacedLabel: String?
    ) : DrawerPickerEntry {
        override val token: String get() = "shortcut:${shortcut.id}"
        override val label: String get() = shortcut.label
        override val category: DrawerPickerCategory get() = DrawerPickerCategory.SHORTCUTS
    }

    data class ContactEntry(
        val contact: CachedContact,
        override val isHiddenInDrawer: Boolean,
        override val isAlreadyPlaced: Boolean,
        override val alreadyPlacedLabel: String?
    ) : DrawerPickerEntry {
        override val token: String get() = "contact:${contact.lookupKey}"
        override val label: String get() = contact.displayName
        override val subtitle: String? get() = contact.primaryPhone ?: "Contact"
        override val category: DrawerPickerCategory get() = DrawerPickerCategory.CONTACTS
    }

    data class FolderEntry(
        val folder: LauncherFolder,
        override val subtitle: String?,
        override val isHiddenInDrawer: Boolean,
        override val isAlreadyPlaced: Boolean,
        override val alreadyPlacedLabel: String?
    ) : DrawerPickerEntry {
        override val token: String get() = "folder:${folder.id}"
        override val label: String get() = folder.name
        override val category: DrawerPickerCategory get() = DrawerPickerCategory.FOLDERS
    }
}

@Composable
fun DrawerItemPickerDialog(
    title: String,
    launcherState: LauncherState,
    allApps: List<AppInfo>,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    notifiedAppKeys: List<String> = emptyList(),
    initialName: String? = null,
    editingFolderId: String? = null,
    allowSmartFolders: Boolean = false,
    initialSelectedAppKeys: Set<String> = emptySet(),
    initialSelectedShortcutIds: Set<String> = emptySet(),
    initialSelectedContactKeys: Set<String> = emptySet(),
    initialSelectedFolderIds: Set<String> = emptySet(),
    alreadyPlacedAppKeys: Set<String> = emptySet(),
    alreadyPlacedShortcutIds: Set<String> = emptySet(),
    alreadyPlacedContactKeys: Set<String> = emptySet(),
    alreadyPlacedFolderIds: Set<String> = emptySet(),
    alreadyPlacedBadgeText: String = "On page",
    requireNonEmptySelection: Boolean = false,
    confirmLabel: String,
    autoSelectTokenEvent: Pair<Int, String>? = null,
    onCreateShortcutClick: (() -> Unit)? = null,
    onCreateContactClick: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onConfirm: (folderName: String, selection: DrawerPickerSelection) -> Unit
) {
    val palette = LocalLauncherPalette.current
    val iconShape = launcherState.settings.iconShape
    var folderName by remember(editingFolderId, title) { mutableStateOf(initialName ?: "") }
    var search by remember(editingFolderId, title) { mutableStateOf("") }
    var selectedCategory by remember(editingFolderId, title) { mutableStateOf(DrawerPickerCategory.ALL) }
    var hideFolderItems by remember(editingFolderId, title) {
        mutableStateOf(launcherState.settings.hideFolderAppsMode != HideFolderAppsMode.OFF)
    }
    var showHidden by remember(editingFolderId, title) { mutableStateOf(false) }

    var selectedApps by remember(editingFolderId, title) { mutableStateOf(initialSelectedAppKeys) }
    var selectedShortcuts by remember(editingFolderId, title) { mutableStateOf(initialSelectedShortcutIds) }
    var selectedContacts by remember(editingFolderId, title) { mutableStateOf(initialSelectedContactKeys) }
    var selectedFolders by remember(editingFolderId, title) { mutableStateOf(initialSelectedFolderIds) }

    // Auto-select shortcuts or contacts newly added to App Drawer while this picker is open
    var knownDrawerShortcuts by remember(editingFolderId, title) { mutableStateOf(launcherState.drawerShortcutIds.toSet()) }
    var knownDrawerContacts by remember(editingFolderId, title) { mutableStateOf(launcherState.drawerContactLookupKeys.toSet()) }
    LaunchedEffect(launcherState.drawerShortcutIds) {
        val currentSet = launcherState.drawerShortcutIds.toSet()
        val added = currentSet - knownDrawerShortcuts
        if (added.isNotEmpty()) {
            selectedShortcuts = selectedShortcuts + added.filterNot { it in alreadyPlacedShortcutIds }
        }
        knownDrawerShortcuts = currentSet
    }
    LaunchedEffect(launcherState.drawerContactLookupKeys) {
        val currentSet = launcherState.drawerContactLookupKeys.toSet()
        val added = currentSet - knownDrawerContacts
        if (added.isNotEmpty()) {
            selectedContacts = selectedContacts + added.filterNot { it in alreadyPlacedContactKeys }
        }
        knownDrawerContacts = currentSet
    }
    var lastHandledAutoSelectTick by remember { mutableIntStateOf(autoSelectTokenEvent?.first ?: 0) }
    LaunchedEffect(autoSelectTokenEvent) {
        val ev = autoSelectTokenEvent ?: return@LaunchedEffect
        if (ev.first != lastHandledAutoSelectTick) {
            lastHandledAutoSelectTick = ev.first
            val tok = ev.second
            when {
                tok.startsWith("shortcut:") -> {
                    val sid = tok.removePrefix("shortcut:")
                    if (sid.isNotBlank() && sid !in alreadyPlacedShortcutIds) {
                        selectedShortcuts = selectedShortcuts + sid
                    }
                }
                tok.startsWith("contact:") -> {
                    val lk = tok.removePrefix("contact:")
                    if (lk.isNotBlank() && lk !in alreadyPlacedContactKeys) {
                        selectedContacts = selectedContacts + lk
                    }
                }
            }
        }
    }

    val installedKeys = remember(allApps) { allApps.mapTo(HashSet()) { it.key } }
    val preservedUninstalled = remember(selectedApps, installedKeys) {
        selectedApps.filter { it !in installedKeys }
    }

    val pickerEntries = rememberDrawerPickerEntries(
        launcherState = launcherState,
        allApps = allApps,
        appsByKey = appsByKey,
        notifiedAppKeys = notifiedAppKeys,
        editingFolderId = editingFolderId,
        allowSmartFolders = allowSmartFolders,
        initialSelectedShortcutIds = initialSelectedShortcutIds,
        initialSelectedContactKeys = initialSelectedContactKeys,
        alreadyPlacedAppKeys = alreadyPlacedAppKeys,
        alreadyPlacedShortcutIds = alreadyPlacedShortcutIds,
        alreadyPlacedContactKeys = alreadyPlacedContactKeys,
        alreadyPlacedFolderIds = alreadyPlacedFolderIds,
        alreadyPlacedBadgeText = alreadyPlacedBadgeText,
        hideFolderItems = hideFolderItems,
        showHidden = showHidden,
        selectedApps = selectedApps,
        selectedShortcuts = selectedShortcuts,
        selectedContacts = selectedContacts,
        selectedFolders = selectedFolders,
        selectedCategory = selectedCategory,
        search = search
    )
    val hiddenEntriesCount = pickerEntries.hiddenEntriesCount
    val categoryCounts = pickerEntries.categoryCounts
    val filteredEntries = pickerEntries.filteredEntries

    val totalSelectedCount = selectedApps.count { it in installedKeys } +
        selectedShortcuts.size +
        selectedContacts.size +
        selectedFolders.size

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary
            )

            if (initialName != null) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Folder name") },
                    placeholder = { Text("e.g. Social, Work, Tools") }
                )
            }

            DrawerPickerFilterHeader(
                search = search,
                onSearchChange = { search = it },
                selectedCategory = selectedCategory,
                onSelectCategory = { selectedCategory = it },
                categoryCounts = categoryCounts,
                hideFolderItems = hideFolderItems,
                onToggleHideFolderItems = { hideFolderItems = !hideFolderItems },
                showHidden = showHidden,
                hiddenEntriesCount = hiddenEntriesCount,
                onToggleShowHidden = { showHidden = !showHidden },
                onCreateShortcutClick = onCreateShortcutClick,
                onCreateContactClick = onCreateContactClick,
                preservedUninstalled = preservedUninstalled,
                rememberedAppLabels = launcherState.rememberedAppLabels,
                onForgetUninstalled = { selectedApps = selectedApps - preservedUninstalled.toSet() }
            )

            Spacer(modifier = Modifier.height(8.dp))
            if (filteredEntries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (search.isNotBlank()) "No matching items" else "No items available",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(filteredEntries, key = { it.token }) { entry ->
                        val isChecked = when (entry) {
                            is DrawerPickerEntry.AppEntry -> entry.app.key in selectedApps
                            is DrawerPickerEntry.ShortcutEntry -> entry.shortcut.id in selectedShortcuts
                            is DrawerPickerEntry.ContactEntry -> entry.contact.lookupKey in selectedContacts
                            is DrawerPickerEntry.FolderEntry -> entry.folder.id in selectedFolders
                        }
                        val toggleEntry: () -> Unit = {
                            if (!entry.isAlreadyPlaced) {
                                when (entry) {
                                    is DrawerPickerEntry.AppEntry -> {
                                        selectedApps = if (isChecked) selectedApps - entry.app.key else selectedApps + entry.app.key
                                    }
                                    is DrawerPickerEntry.ShortcutEntry -> {
                                        selectedShortcuts = if (isChecked) selectedShortcuts - entry.shortcut.id else selectedShortcuts + entry.shortcut.id
                                    }
                                    is DrawerPickerEntry.ContactEntry -> {
                                        selectedContacts = if (isChecked) selectedContacts - entry.contact.lookupKey else selectedContacts + entry.contact.lookupKey
                                    }
                                    is DrawerPickerEntry.FolderEntry -> {
                                        selectedFolders = if (isChecked) selectedFolders - entry.folder.id else selectedFolders + entry.folder.id
                                    }
                                }
                            }
                        }

                        DrawerPickerEntryRow(
                            entry = entry,
                            isChecked = isChecked,
                            onToggle = toggleEntry,
                            launcherState = launcherState,
                            appsByKey = appsByKey,
                            appIconByPackage = appIconByPackage,
                            shortcutIcons = shortcutIcons,
                            cachedContactPhotos = cachedContactPhotos,
                            iconShape = iconShape
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (preservedUninstalled.isNotEmpty()) {
                        "$totalSelectedCount selected (+${preservedUninstalled.size} uninstalled)"
                    } else {
                        "$totalSelectedCount selected"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textMuted
                )
                Row {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.cancel))
                    }
                    val canConfirm = !requireNonEmptySelection || totalSelectedCount > 0
                    TextButton(
                        enabled = canConfirm,
                        onClick = {
                            val orderedApps = (
                                allApps.filter { it.key in selectedApps }.map { it.key } +
                                    preservedUninstalled
                                ).distinct()
                            val orderedShortcuts = selectedShortcuts.toList()
                            val orderedContacts = selectedContacts.toList()
                            val orderedFolders = selectedFolders.toList()
                            onConfirm(
                                folderName.trim().ifEmpty { "Folder" },
                                DrawerPickerSelection(
                                    appKeys = orderedApps,
                                    shortcutIds = orderedShortcuts,
                                    contactLookupKeys = orderedContacts,
                                    folderIds = orderedFolders
                                )
                            )
                        }
                    ) {
                        val resolvedConfirm = if (requireNonEmptySelection && totalSelectedCount > 0) {
                            "$confirmLabel ($totalSelectedCount)"
                        } else {
                            confirmLabel
                        }
                        Text(resolvedConfirm)
                    }
                }
            }
        }
    }
}

private data class DrawerPickerEntriesState(
    val hiddenEntriesCount: Int,
    val categoryCounts: Map<DrawerPickerCategory, Int>,
    val filteredEntries: List<DrawerPickerEntry>
)

@Composable
private fun rememberDrawerPickerEntries(
    launcherState: LauncherState,
    allApps: List<AppInfo>,
    appsByKey: Map<String, AppInfo>,
    notifiedAppKeys: List<String>,
    editingFolderId: String?,
    allowSmartFolders: Boolean,
    initialSelectedShortcutIds: Set<String>,
    initialSelectedContactKeys: Set<String>,
    alreadyPlacedAppKeys: Set<String>,
    alreadyPlacedShortcutIds: Set<String>,
    alreadyPlacedContactKeys: Set<String>,
    alreadyPlacedFolderIds: Set<String>,
    alreadyPlacedBadgeText: String,
    hideFolderItems: Boolean,
    showHidden: Boolean,
    selectedApps: Set<String>,
    selectedShortcuts: Set<String>,
    selectedContacts: Set<String>,
    selectedFolders: Set<String>,
    selectedCategory: DrawerPickerCategory,
    search: String
): DrawerPickerEntriesState {
    val itemsInOtherFolders = remember(launcherState.folders, editingFolderId) {
        val apps = HashSet<String>()
        val shortcuts = HashSet<String>()
        val contacts = HashSet<String>()
        val nestedFolders = HashSet<String>()
        launcherState.folders.values.forEach { folder ->
            if (folder.id != editingFolderId) {
                apps.addAll(folder.appKeys)
                shortcuts.addAll(folder.shortcutIds)
                contacts.addAll(folder.contactLookupKeys)
                nestedFolders.addAll(folder.childFolderIds)
            }
        }
        HiddenFolderItemsInDrawer(
            appKeys = apps,
            shortcutIds = shortcuts,
            contactLookupKeys = contacts,
            nestedFolderIds = nestedFolders
        )
    }

    val appLabelByPkg = remember(allApps) {
        allApps.associate { it.packageName to it.label }
    }

    val allCatalogEntries = remember(
        launcherState,
        allApps,
        appsByKey,
        notifiedAppKeys,
        editingFolderId,
        allowSmartFolders,
        alreadyPlacedAppKeys,
        alreadyPlacedShortcutIds,
        alreadyPlacedContactKeys,
        alreadyPlacedFolderIds,
        alreadyPlacedBadgeText
    ) {
        val entries = mutableListOf<DrawerPickerEntry>()

        // 1. Folders (Smart folders when adding to Home, plus all eligible user folders)
        if (allowSmartFolders) {
            launcherState.resolveFolder(SmartFolders.MOST_USED_ID, appsByKey.keys)?.let { smart ->
                val placed = smart.id in alreadyPlacedFolderIds
                entries.add(
                    DrawerPickerEntry.FolderEntry(
                        folder = smart,
                        subtitle = "Smart folder",
                        isHiddenInDrawer = false,
                        isAlreadyPlaced = placed,
                        alreadyPlacedLabel = if (placed) "On Home" else null
                    )
                )
            }
            launcherState.resolveFolder(
                folderId = SmartFolders.NOTIFICATIONS_ID,
                availableAppKeys = appsByKey.keys,
                notifiedAppKeys = notifiedAppKeys
            )?.let { notifSmart ->
                val placed = notifSmart.id in alreadyPlacedFolderIds
                entries.add(
                    DrawerPickerEntry.FolderEntry(
                        folder = notifSmart,
                        subtitle = "Smart folder",
                        isHiddenInDrawer = false,
                        isAlreadyPlaced = placed,
                        alreadyPlacedLabel = if (placed) "On Home" else null
                    )
                )
            }
            val personalKeys = appsByKey.values
                .asSequence()
                .filter { it.profileType == AppProfileType.PERSONAL || it.profileType == AppProfileType.CLONE }
                .mapTo(LinkedHashSet()) { it.key }
            launcherState.resolveFolder(
                folderId = SmartFolders.OTHER_APPS_ID,
                availableAppKeys = personalKeys
            )?.let { otherSmart ->
                val placed = otherSmart.id in alreadyPlacedFolderIds
                entries.add(
                    DrawerPickerEntry.FolderEntry(
                        folder = otherSmart,
                        subtitle = "Smart folder • Uncategorized apps",
                        isHiddenInDrawer = false,
                        isAlreadyPlaced = placed,
                        alreadyPlacedLabel = if (placed) "On Home" else null
                    )
                )
            }
        }

        launcherState.folders.values
            .filter { candidate ->
                !SmartFolders.isSmartFolder(candidate.id) &&
                    candidate.id != editingFolderId &&
                    (editingFolderId == null || !launcherState.isDescendantFolder(candidate.id, editingFolderId))
            }
            .sortedBy { it.name.lowercase() }
            .forEach { folder ->
                val count = folder.appKeys.size +
                    folder.shortcutIds.size +
                    folder.contactLookupKeys.size +
                    folder.childFolderIds.size
                val placed = folder.id in alreadyPlacedFolderIds
                entries.add(
                    DrawerPickerEntry.FolderEntry(
                        folder = folder,
                        subtitle = "Folder • $count item${if (count == 1) "" else "s"}",
                        isHiddenInDrawer = launcherState.isFolderHiddenInDrawer(folder.id),
                        isAlreadyPlaced = placed,
                        alreadyPlacedLabel = if (placed) "On Home" else null
                    )
                )
            }

        // 2. Shortcuts from App Drawer library (and any already selected in this folder)
        val shortcutIdsPool = LinkedHashSet<String>().apply {
            addAll(launcherState.drawerShortcutIds)
            addAll(initialSelectedShortcutIds)
        }
        shortcutIdsPool
            .mapNotNull { launcherState.pinnedShortcuts[it] }
            .sortedBy { it.label.lowercase() }
            .forEach { sc ->
                val parentName = appLabelByPkg[sc.packageName]
                val placed = sc.id in alreadyPlacedShortcutIds
                entries.add(
                    DrawerPickerEntry.ShortcutEntry(
                        shortcut = sc,
                        subtitle = if (!parentName.isNullOrBlank()) "Shortcut • $parentName" else "Shortcut",
                        isHiddenInDrawer = launcherState.isShortcutHiddenInDrawer(sc.id),
                        isAlreadyPlaced = placed,
                        alreadyPlacedLabel = if (placed) alreadyPlacedBadgeText else null
                    )
                )
            }

        // 3. Contacts from App Drawer library (and any already selected in this folder)
        val contactKeysPool = LinkedHashSet<String>().apply {
            addAll(launcherState.drawerContactLookupKeys)
            addAll(initialSelectedContactKeys)
        }
        contactKeysPool
            .mapNotNull { launcherState.cachedContacts[it] }
            .sortedBy { it.displayName.lowercase() }
            .forEach { contact ->
                val placed = contact.lookupKey in alreadyPlacedContactKeys
                entries.add(
                    DrawerPickerEntry.ContactEntry(
                        contact = contact,
                        isHiddenInDrawer = launcherState.isContactHiddenInDrawer(contact.lookupKey),
                        isAlreadyPlaced = placed,
                        alreadyPlacedLabel = if (placed) alreadyPlacedBadgeText else null
                    )
                )
            }

        // 4. Installed Apps
        allApps.forEach { app ->
            val placed = app.key in alreadyPlacedAppKeys
            entries.add(
                DrawerPickerEntry.AppEntry(
                    app = app,
                    isHiddenInDrawer = launcherState.isAppHiddenInDrawer(app.key),
                    isAlreadyPlaced = placed,
                    alreadyPlacedLabel = if (placed) alreadyPlacedBadgeText else null
                )
            )
        }

        entries
    }

    val hiddenEntriesCount = remember(allCatalogEntries) {
        allCatalogEntries.count { it.isHiddenInDrawer }
    }

    val visibilityFiltered = remember(
        allCatalogEntries,
        hideFolderItems,
        showHidden,
        itemsInOtherFolders,
        selectedApps,
        selectedShortcuts,
        selectedContacts,
        selectedFolders
    ) {
        allCatalogEntries.filter { entry ->
            val isCurrentlySelected = when (entry) {
                is DrawerPickerEntry.AppEntry -> entry.app.key in selectedApps
                is DrawerPickerEntry.ShortcutEntry -> entry.shortcut.id in selectedShortcuts
                is DrawerPickerEntry.ContactEntry -> entry.contact.lookupKey in selectedContacts
                is DrawerPickerEntry.FolderEntry -> entry.folder.id in selectedFolders
            }
            if (!showHidden && entry.isHiddenInDrawer && !isCurrentlySelected) {
                return@filter false
            }
            if (hideFolderItems && !isCurrentlySelected) {
                val isInOtherFolder = when (entry) {
                    is DrawerPickerEntry.AppEntry -> entry.app.key in itemsInOtherFolders.appKeys
                    is DrawerPickerEntry.ShortcutEntry -> entry.shortcut.id in itemsInOtherFolders.shortcutIds
                    is DrawerPickerEntry.ContactEntry -> entry.contact.lookupKey in itemsInOtherFolders.contactLookupKeys
                    is DrawerPickerEntry.FolderEntry -> entry.folder.id in itemsInOtherFolders.nestedFolderIds
                }
                if (isInOtherFolder) return@filter false
            }
            true
        }
    }

    val categoryCounts = remember(visibilityFiltered) {
        val counts = HashMap<DrawerPickerCategory, Int>()
        counts[DrawerPickerCategory.ALL] = visibilityFiltered.size
        visibilityFiltered.forEach { entry ->
            counts[entry.category] = (counts[entry.category] ?: 0) + 1
        }
        counts
    }

    val filteredEntries = remember(visibilityFiltered, selectedCategory, search) {
        val byCat = if (selectedCategory == DrawerPickerCategory.ALL) {
            visibilityFiltered
        } else {
            visibilityFiltered.filter { it.category == selectedCategory }
        }
        val q = search.trim()
        if (q.isEmpty()) {
            byCat
        } else {
            byCat.mapNotNull { entry ->
                val rank = when (entry) {
                    is DrawerPickerEntry.AppEntry ->
                        AppSearchMatcher.labelOrPackageMatchRank(entry.app.label, entry.app.packageName, q)
                    is DrawerPickerEntry.ShortcutEntry ->
                        AppSearchMatcher.labelOrPackageMatchRank(entry.shortcut.label, entry.shortcut.packageName, q)
                    is DrawerPickerEntry.ContactEntry -> ContactsRepository.matchRank(entry.contact, q)
                    is DrawerPickerEntry.FolderEntry ->
                        AppSearchMatcher.labelOrPackageMatchRank(entry.folder.name, "", q)
                }
                if (rank >= 0) rank to entry else null
            }
                .sortedWith(compareBy<Pair<Int, DrawerPickerEntry>> { it.first }.thenBy { it.second.label.lowercase() })
                .map { it.second }
        }
    }

    return DrawerPickerEntriesState(
        hiddenEntriesCount = hiddenEntriesCount,
        categoryCounts = categoryCounts,
        filteredEntries = filteredEntries
    )
}

@Composable
private fun DrawerPickerFilterHeader(
    search: String,
    onSearchChange: (String) -> Unit,
    selectedCategory: DrawerPickerCategory,
    onSelectCategory: (DrawerPickerCategory) -> Unit,
    categoryCounts: Map<DrawerPickerCategory, Int>,
    hideFolderItems: Boolean,
    onToggleHideFolderItems: () -> Unit,
    showHidden: Boolean,
    hiddenEntriesCount: Int,
    onToggleShowHidden: () -> Unit,
    onCreateShortcutClick: (() -> Unit)?,
    onCreateContactClick: (() -> Unit)?,
    preservedUninstalled: List<String>,
    rememberedAppLabels: Map<String, String>,
    onForgetUninstalled: () -> Unit
) {
    val palette = LocalLauncherPalette.current

    Spacer(modifier = Modifier.height(10.dp))
    OutlinedTextField(
        value = search,
        onValueChange = onSearchChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        placeholder = { Text("Search apps, shortcuts, contacts, folders…") },
        trailingIcon = if (search.isNotEmpty()) {
            {
                IconButton(onClick = { onSearchChange("") }, modifier = Modifier.size(32.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = "Clear search",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        } else {
            null
        }
    )

    Spacer(modifier = Modifier.height(8.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        DrawerPickerCategory.entries.forEach { cat ->
            val count = categoryCounts[cat] ?: 0
            if (cat == DrawerPickerCategory.ALL || count > 0 || selectedCategory == cat) {
                val isSelected = selectedCategory == cat
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceSubtle)
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) palette.primary else palette.borderSubtle,
                            shape = RoundedCornerShape(999.dp)
                        )
                        .clickable { onSelectCategory(cat) }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "${cat.label} ($count)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) palette.onPrimaryContainer else palette.textSecondary,
                        maxLines = 1
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(8.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PickerToggleChip(
            label = "Hide folder items",
            iconRes = R.drawable.ic_folder,
            checked = hideFolderItems,
            onClick = onToggleHideFolderItems
        )
        PickerToggleChip(
            label = if (hiddenEntriesCount > 0) "Show hidden ($hiddenEntriesCount)" else "Show hidden",
            iconRes = if (showHidden) R.drawable.ic_visibility else R.drawable.ic_visibility_off,
            checked = showHidden,
            onClick = onToggleShowHidden
        )
    }

    if (onCreateShortcutClick != null || onCreateContactClick != null) {
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onCreateShortcutClick != null) {
                PickerActionChip(
                    label = "New shortcut",
                    iconRes = R.drawable.ic_shortcut,
                    onClick = onCreateShortcutClick
                )
            }
            if (onCreateContactClick != null) {
                PickerActionChip(
                    label = "New contact",
                    iconRes = R.drawable.ic_person,
                    onClick = onCreateContactClick
                )
            }
        }
    }

    if (preservedUninstalled.isNotEmpty()) {
        Spacer(modifier = Modifier.height(8.dp))
        val namesPreview = preservedUninstalled
            .take(3)
            .joinToString(", ") { k -> rememberedAppLabels[k] ?: k.substringBefore('/') }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(palette.cardSurfaceSubtle)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${preservedUninstalled.size} uninstalled remembered ($namesPreview)",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onForgetUninstalled,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                modifier = Modifier.height(24.dp)
            ) {
                Text("Forget", style = MaterialTheme.typography.labelSmall, color = palette.danger)
            }
        }
    }
}

@Composable
private fun DrawerPickerEntryRow(
    entry: DrawerPickerEntry,
    isChecked: Boolean,
    onToggle: () -> Unit,
    launcherState: LauncherState,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    iconShape: IconShapeOption
) {
    val palette = LocalLauncherPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (entry.isAlreadyPlaced) 0.55f else 1f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = !entry.isAlreadyPlaced, onClick = onToggle)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = isChecked || entry.isAlreadyPlaced,
            enabled = !entry.isAlreadyPlaced,
            onCheckedChange = { onToggle() }
        )
        Spacer(modifier = Modifier.width(6.dp))
        when (entry) {
            is DrawerPickerEntry.AppEntry -> {
                AppIconImage(
                    app = entry.app,
                    size = 34.dp,
                    iconShape = iconShape
                )
            }
            is DrawerPickerEntry.ShortcutEntry -> {
                PinnedShortcutIcon(
                    shortcut = entry.shortcut,
                    icon = shortcutIcons[entry.shortcut.id],
                    parentAppIcon = appIconByPackage[entry.shortcut.packageName],
                    size = 34.dp,
                    iconShape = iconShape
                )
            }
            is DrawerPickerEntry.ContactEntry -> {
                ContactAvatarIcon(
                    displayName = entry.contact.displayName,
                    photo = cachedContactPhotos[entry.contact.lookupKey],
                    size = 34.dp,
                    iconShape = iconShape
                )
            }
            is DrawerPickerEntry.FolderEntry -> {
                FolderPreviewIcon(
                    folder = entry.folder,
                    appsByKey = appsByKey,
                    isLinked = launcherState.isFolderLinked(entry.folder.id),
                    size = 34.dp,
                    iconShape = iconShape,
                    pinnedShortcuts = launcherState.pinnedShortcuts,
                    shortcutIcons = shortcutIcons,
                    cachedContacts = launcherState.cachedContacts,
                    cachedContactPhotos = cachedContactPhotos,
                    allFolders = launcherState.folders
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.label,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            entry.subtitle?.takeIf { it.isNotBlank() }?.let { sub ->
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (entry.isHiddenInDrawer) {
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Hidden",
                style = MaterialTheme.typography.labelSmall,
                color = palette.onWarningContainer,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.warningContainer)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
        entry.alreadyPlacedLabel?.takeIf { it.isNotBlank() }?.let { placedLbl ->
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = placedLbl,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.cardSurfaceSubtle)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun PickerActionChip(
    label: String,
    iconRes: Int,
    onClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(palette.cardSurfaceSubtle)
            .border(1.dp, palette.primary.copy(alpha = 0.5f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_add),
            contentDescription = null,
            tint = palette.primary,
            modifier = Modifier.size(13.dp)
        )
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = palette.primary,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = palette.primary,
            maxLines = 1
        )
    }
}

@Composable
private fun PickerToggleChip(
    label: String,
    iconRes: Int,
    checked: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(if (checked) palette.primaryContainer else palette.cardSurfaceSubtle)
            .border(
                width = if (checked) 1.5.dp else 1.dp,
                color = if (checked) palette.primary else palette.borderSubtle,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = if (checked) palette.onPrimaryContainer else palette.textSecondary,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
            color = if (checked) palette.onPrimaryContainer else palette.textSecondary,
            maxLines = 1
        )
    }
}
