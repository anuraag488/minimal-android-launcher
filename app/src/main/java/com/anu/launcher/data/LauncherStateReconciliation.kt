package com.anu.launcher.data

import android.appwidget.AppWidgetManager
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AppUsageStats
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.DrawerPinnedItemKeys
import com.anu.launcher.model.DrawerHiddenItemKeys
import com.anu.launcher.model.FolderItemOrderKeys
import com.anu.launcher.model.HomeGestureAction
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HomePage
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.MostUsedKeys
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.RecentSearchItem
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.SmartHubWidget

internal fun pruneEmptyPagesFromState(current: LauncherState): LauncherState {
    if (current.pages.size <= 1) return current
    if (current.pages.none { it.items.isEmpty() }) return current
    val primaryId = current.pages.getOrNull(current.safePrimaryPageIndex)?.id
    val nonEmpty = current.pages.filter { it.items.isNotEmpty() }
    val keptPages = if (nonEmpty.isNotEmpty()) {
        nonEmpty
    } else {
        listOf(current.pages[current.safePrimaryPageIndex])
    }
    if (keptPages.size == current.pages.size) return current
    val nextPrimary = primaryId
        ?.let { pid -> keptPages.indexOfFirst { it.id == pid }.takeIf { it >= 0 } }
        ?: current.safePrimaryPageIndex.coerceIn(0, (keptPages.size - 1).coerceAtLeast(0))
    return current.copy(
        pages = keptPages,
        primaryPageIndex = nextPrimary
    )
}

internal fun shortcutCanonicalKey(sc: PinnedShortcut): String {
    LauncherBuiltinShortcuts.resolveAction(sc)?.let { return "builtin:${it.id}" }
    return when {
        LauncherBuiltinShortcuts.isNotificationHistory(sc) -> "builtin:notification_history"
        LauncherBuiltinShortcuts.isPopupWidget(sc) -> "id:${sc.id}"
        !sc.shortcutId.isNullOrBlank() -> "sc:${sc.packageName}/${sc.shortcutId}"
        !sc.intentUri.isNullOrBlank() -> "uri:${sc.intentUri}"
        else -> "id:${sc.id}"
    }
}

internal fun findExistingMatchingShortcut(
    current: LauncherState,
    candidate: PinnedShortcut
): PinnedShortcut? {
    current.pinnedShortcuts[candidate.id]?.let { return it }
    val targetKey = shortcutCanonicalKey(candidate)
    return current.pinnedShortcuts.values.firstOrNull { shortcutCanonicalKey(it) == targetKey }
}

internal fun mergeWithExistingShortcut(
    current: LauncherState,
    candidate: PinnedShortcut
): Pair<String, PinnedShortcut> {
    val existing = findExistingMatchingShortcut(current, candidate)
    val resolvedId = existing?.id ?: candidate.id
    val merged = if (existing != null) {
        existing.copy(
            label = candidate.label.ifBlank { existing.label },
            iconBase64 = candidate.iconBase64 ?: existing.iconBase64
        )
    } else {
        candidate
    }
    return resolvedId to merged
}

internal fun findExistingContactLookupKey(
    current: LauncherState,
    candidate: CachedContact
): String? {
    if (candidate.lookupKey in current.cachedContacts) return candidate.lookupKey
    if (candidate.contactId > 0L) {
        return current.cachedContacts.values
            .firstOrNull { it.contactId == candidate.contactId }
            ?.lookupKey
    }
    return null
}

internal fun pruneOrphanPinnedShortcuts(current: LauncherState): LauncherState {
    val referencedShortcuts = buildSet {
        current.pages.forEach { page ->
            page.items.filterIsInstance<HomeItem.PinnedShortcutRef>()
                .forEach { add(it.shortcutId) }
        }
        current.folders.values.forEach { folder ->
            folder.shortcutIds.forEach { add(it) }
        }
        current.drawerShortcutIds.forEach { add(it) }
        current.pinnedDrawerShortcutIds.forEach { add(it) }
        current.appUsageStats.keys.forEach { key ->
            MostUsedKeys.shortcutIdFromKey(key)?.let { add(it) }
        }
        current.recentSearchItems.filterIsInstance<RecentSearchItem.Shortcut>()
            .forEach { add(it.shortcutId) }
        current.notificationCardContainers.forEach { container ->
            container.manualItemTokens.forEach { tok ->
                if (tok.startsWith("shortcut:")) {
                    val sid = tok.removePrefix("shortcut:")
                    if (sid.isNotBlank()) add(sid)
                }
            }
        }
        current.smartHubWidgets.forEach { hw ->
            hw.canvasIcons.forEach { icon ->
                if (icon.token.startsWith("shortcut:")) {
                    val sid = icon.token.removePrefix("shortcut:")
                    if (sid.isNotBlank()) add(sid)
                }
            }
        }
        val gs = current.settings
        if (gs.doubleTapHomeAction == HomeGestureAction.LAUNCH_SHORTCUT && gs.doubleTapHomeTarget.isNotBlank()) {
            add(gs.doubleTapHomeTarget)
        }
        if (gs.swipeUpHomeAction == HomeGestureAction.LAUNCH_SHORTCUT && gs.swipeUpHomeTarget.isNotBlank()) {
            add(gs.swipeUpHomeTarget)
        }
        if (gs.swipeDownHomeAction == HomeGestureAction.LAUNCH_SHORTCUT && gs.swipeDownHomeTarget.isNotBlank()) {
            add(gs.swipeDownHomeTarget)
        }
    }
    val nextPinned = if (
        current.pinnedShortcuts.isNotEmpty() &&
        !current.pinnedShortcuts.keys.all { it in referencedShortcuts }
    ) {
        current.pinnedShortcuts.filterKeys { it in referencedShortcuts }
    } else {
        current.pinnedShortcuts
    }

    val referencedContacts = buildSet {
        current.pages.forEach { page ->
            page.items.filterIsInstance<HomeItem.ContactRef>()
                .forEach { add(it.lookupKey) }
        }
        current.folders.values.forEach { folder ->
            folder.contactLookupKeys.forEach { add(it) }
        }
        current.drawerContactLookupKeys.forEach { add(it) }
        current.appUsageStats.keys.forEach { key ->
            MostUsedKeys.contactLookupKeyFromKey(key)?.let { add(it) }
        }
        current.recentSearchItems.filterIsInstance<RecentSearchItem.Contact>()
            .forEach { add(it.lookupKey) }
        current.notificationCardContainers.forEach { container ->
            container.manualItemTokens.forEach { tok ->
                if (tok.startsWith("contact:")) {
                    val lk = tok.removePrefix("contact:")
                    if (lk.isNotBlank()) add(lk)
                }
            }
        }
        current.smartHubWidgets.forEach { hw ->
            hw.canvasIcons.forEach { icon ->
                if (icon.token.startsWith("contact:")) {
                    val lk = icon.token.removePrefix("contact:")
                    if (lk.isNotBlank()) add(lk)
                }
            }
        }
    }
    val nextContacts = if (
        current.cachedContacts.isNotEmpty() &&
        !current.cachedContacts.keys.all { it in referencedContacts }
    ) {
        current.cachedContacts.filterKeys { it in referencedContacts }
    } else {
        current.cachedContacts
    }

    fun isValidItemToken(token: String): Boolean = when {
        token.startsWith("shortcut:") -> token.removePrefix("shortcut:") in nextPinned
        token.startsWith("contact:") -> token.removePrefix("contact:") in nextContacts
        token.startsWith("folder:") -> {
            val fid = token.removePrefix("folder:")
            SmartFolders.isSmartFolder(fid) || fid in current.folders
        }
        else -> true
    }

    var hubWidgetsChanged = false
    val nextSmartHubWidgets = if (current.smartHubWidgets.any { hw -> hw.canvasIcons.any { !isValidItemToken(it.token) } }) {
        hubWidgetsChanged = true
        current.smartHubWidgets.map { hw ->
            if (hw.canvasIcons.all { isValidItemToken(it.token) }) {
                hw
            } else {
                hw.copy(canvasIcons = hw.canvasIcons.filter { isValidItemToken(it.token) })
            }
        }
    } else {
        current.smartHubWidgets
    }

    var containersChanged = false
    val nextContainers = if (
        current.notificationCardContainers.any { c ->
            c.manualItemTokens.any { !isValidItemToken(it) } ||
                c.customItemOrder.any { !isValidItemToken(it) } ||
                c.excludedItemTokens.any { !isValidItemToken(it) } ||
                c.sourceFolderIds.any { fid -> !SmartFolders.isSmartFolder(fid) && fid !in current.folders }
        }
    ) {
        containersChanged = true
        current.notificationCardContainers.map { c ->
            val nextManual = c.manualItemTokens.filter(::isValidItemToken)
            val nextOrder = c.customItemOrder.filter(::isValidItemToken)
            val nextExcluded = c.excludedItemTokens.filter(::isValidItemToken)
            val nextSourceFolders = c.sourceFolderIds.filter { fid ->
                SmartFolders.isSmartFolder(fid) || fid in current.folders
            }
            if (
                nextManual.size == c.manualItemTokens.size &&
                nextOrder.size == c.customItemOrder.size &&
                nextExcluded.size == c.excludedItemTokens.size &&
                nextSourceFolders.size == c.sourceFolderIds.size
            ) {
                c
            } else {
                c.copy(
                    manualItemTokens = nextManual,
                    customItemOrder = nextOrder,
                    excludedItemTokens = nextExcluded,
                    sourceFolderIds = nextSourceFolders
                )
            }
        }
    } else {
        current.notificationCardContainers
    }

    var recentsChanged = false
    val nextRecents = if (
        current.recentSearchItems.any { item ->
            when (item) {
                is RecentSearchItem.Folder -> !SmartFolders.isSmartFolder(item.folderId) && item.folderId !in current.folders
                is RecentSearchItem.Shortcut -> item.shortcutId !in nextPinned
                is RecentSearchItem.Contact -> item.lookupKey !in nextContacts
                else -> false
            }
        }
    ) {
        recentsChanged = true
        current.recentSearchItems.filter { item ->
            when (item) {
                is RecentSearchItem.Folder -> SmartFolders.isSmartFolder(item.folderId) || item.folderId in current.folders
                is RecentSearchItem.Shortcut -> item.shortcutId in nextPinned
                is RecentSearchItem.Contact -> item.lookupKey in nextContacts
                else -> true
            }
        }
    } else {
        current.recentSearchItems
    }

    val drawerFolderSet = current.drawerFolderIds.toSet()
    val drawerShortcutSet = current.drawerShortcutIds.toSet()
    val drawerContactSet = current.drawerContactLookupKeys.toSet()
    val nextHidden = if (current.hiddenDrawerItemKeys.isNotEmpty()) {
        current.hiddenDrawerItemKeys.filterTo(LinkedHashSet()) { token ->
            val fid = DrawerHiddenItemKeys.folderIdFrom(token)
            val sid = DrawerHiddenItemKeys.shortcutIdFrom(token)
            val lk = DrawerHiddenItemKeys.contactLookupKeyFrom(token)
            when {
                fid != null -> fid in drawerFolderSet
                sid != null -> sid in nextPinned && sid in drawerShortcutSet
                lk != null -> lk in nextContacts && lk in drawerContactSet
                else -> true
            }
        }
    } else {
        current.hiddenDrawerItemKeys
    }

    if (
        nextPinned === current.pinnedShortcuts &&
        nextContacts === current.cachedContacts &&
        !hubWidgetsChanged &&
        !containersChanged &&
        !recentsChanged &&
        nextHidden.size == current.hiddenDrawerItemKeys.size
    ) {
        return current
    }
    return current.copy(
        pinnedShortcuts = nextPinned,
        cachedContacts = nextContacts,
        smartHubWidgets = nextSmartHubWidgets,
        notificationCardContainers = nextContainers,
        recentSearchItems = nextRecents,
        hiddenDrawerItemKeys = nextHidden
    )
}

internal fun isShortcutPinnedAnywhere(current: LauncherState, shortcutId: String): Boolean {
    if (shortcutId in current.drawerShortcutIds) return true
    if (shortcutId in current.pinnedDrawerShortcutIds) return true
    if (current.folders.values.any { shortcutId in it.shortcutIds }) return true
    val manualToken = "shortcut:$shortcutId"
    if (current.notificationCardContainers.any { manualToken in it.manualItemTokens }) return true
    if (current.smartHubWidgets.any { hw -> hw.canvasIcons.any { it.token == manualToken } }) return true
    val gs = current.settings
    if (
        (gs.doubleTapHomeAction == HomeGestureAction.LAUNCH_SHORTCUT && gs.doubleTapHomeTarget == shortcutId) ||
        (gs.swipeUpHomeAction == HomeGestureAction.LAUNCH_SHORTCUT && gs.swipeUpHomeTarget == shortcutId) ||
        (gs.swipeDownHomeAction == HomeGestureAction.LAUNCH_SHORTCUT && gs.swipeDownHomeTarget == shortcutId)
    ) {
        return true
    }
    return current.pages.any { page ->
        page.items.any { it is HomeItem.PinnedShortcutRef && it.shortcutId == shortcutId }
    }
}

internal fun pruneDeletedTokensFromHubs(
    current: LauncherState,
    deletedFolderIds: Set<String> = emptySet(),
    deletedShortcutIds: Set<String> = emptySet(),
    deletedContactKeys: Set<String> = emptySet()
): LauncherState {
    if (deletedFolderIds.isEmpty() && deletedShortcutIds.isEmpty() && deletedContactKeys.isEmpty()) {
        return current
    }
    val removedTokens = buildSet {
        deletedFolderIds.forEach { add("folder:$it") }
        deletedShortcutIds.forEach { add("shortcut:$it") }
        deletedContactKeys.forEach { add("contact:$it") }
    }
    var containersChanged = false
    val nextContainers = current.notificationCardContainers.map { container ->
        val nextManual = container.manualItemTokens.filterNot { it in removedTokens }
        val nextOrder = container.customItemOrder.filterNot { it in removedTokens }
        val nextExcluded = container.excludedItemTokens.filterNot { it in removedTokens }
        val nextSourceFolders = if (deletedFolderIds.isNotEmpty()) {
            container.sourceFolderIds.filterNot { it in deletedFolderIds }
        } else {
            container.sourceFolderIds
        }
        if (
            nextManual.size != container.manualItemTokens.size ||
            nextOrder.size != container.customItemOrder.size ||
            nextExcluded.size != container.excludedItemTokens.size ||
            nextSourceFolders.size != container.sourceFolderIds.size
        ) {
            containersChanged = true
            container.copy(
                manualItemTokens = nextManual,
                customItemOrder = nextOrder,
                excludedItemTokens = nextExcluded,
                sourceFolderIds = nextSourceFolders
            )
        } else {
            container
        }
    }
    var widgetsChanged = false
    val nextHubWidgets = current.smartHubWidgets.map { hw ->
        if (hw.canvasIcons.any { it.token in removedTokens }) {
            widgetsChanged = true
            hw.copy(canvasIcons = hw.canvasIcons.filterNot { it.token in removedTokens })
        } else {
            hw
        }
    }
    if (!containersChanged && !widgetsChanged) return current
    return current.copy(
        notificationCardContainers = if (containersChanged) nextContainers else current.notificationCardContainers,
        smartHubWidgets = if (widgetsChanged) nextHubWidgets else current.smartHubWidgets
    )
}

internal fun collectExclusivelyOwnedSubtree(current: LauncherState, rootFolderId: String): Set<String> {
    val toDelete = LinkedHashSet<String>()
    val queue = ArrayDeque<String>()
    queue.add(rootFolderId)
    toDelete.add(rootFolderId)
    while (queue.isNotEmpty()) {
        val curId = queue.removeFirst()
        val cur = current.folders[curId] ?: continue
        cur.childFolderIds.forEach { cid ->
            if (cid !in toDelete) {
                val linkedElsewhere = current.isFolderOnHome(cid) ||
                    cid in current.drawerFolderIds ||
                    current.folders.values.any { it.id !in toDelete && cid in it.childFolderIds }
                if (!linkedElsewhere) {
                    toDelete.add(cid)
                    queue.addLast(cid)
                }
            }
        }
    }
    return toDelete
}

internal data class PreparedRestoreResult(
    val cleanedState: LauncherState,
    val widgetIdsToDelete: List<Int>,
    val summary: RestoreSummary
)

internal fun prepareRestoredState(
    currentState: LauncherState,
    restoredRaw: LauncherState,
    isWidgetBound: (Int) -> Boolean,
    isProviderInstalled: (String) -> Boolean
): PreparedRestoreResult {
    var widgetsNeedRebind = 0
    var skippedUnavailable = 0

    fun <T> reconcileWidget(
        item: T,
        widgetId: Int,
        provider: String?,
        clearId: (T) -> T
    ): T? = when {
        widgetId != AppWidgetManager.INVALID_APPWIDGET_ID && isWidgetBound(widgetId) -> item
        provider != null && isProviderInstalled(provider) -> {
            widgetsNeedRebind++
            clearId(item)
        }
        else -> {
            skippedUnavailable++
            null
        }
    }

    fun collectAllBoundWidgetIds(
        pages: List<HomePage>,
        folders: Map<String, LauncherFolder>,
        hubWidgets: List<SmartHubWidget>,
        shortcuts: Map<String, PinnedShortcut>
    ): Set<Int> = buildSet {
        pages.forEach { p -> p.items.filterIsInstance<HomeItem.Widget>().forEach { add(it.appWidgetId) } }
        folders.values.forEach { f -> f.widgets.forEach { add(it.appWidgetId) } }
        hubWidgets.forEach { hw -> hw.slots.forEach { add(it.appWidgetId) } }
        shortcuts.values.forEach { add(it.popupWidgetId) }
        remove(AppWidgetManager.INVALID_APPWIDGET_ID)
    }

    val cleanedPages = restoredRaw.pages.map { page ->
        val keptItems = page.items.mapNotNull { item ->
            if (item is HomeItem.Widget) {
                reconcileWidget(item, item.appWidgetId, item.providerComponent) {
                    it.copy(appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID)
                }
            } else {
                item
            }
        }
        page.copy(items = keptItems)
    }.ifEmpty { listOf(HomePage(id = "page_default")) }

    val cleanedFolders = restoredRaw.folders.mapValues { (_, folder) ->
        folder.copy(
            widgets = folder.widgets.mapNotNull { fw ->
                reconcileWidget(fw, fw.appWidgetId, fw.providerComponent) {
                    it.copy(appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID)
                }
            }
        )
    }

    val cleanedSmartHubWidgets = restoredRaw.smartHubWidgets.map { hw ->
        hw.copy(
            slots = hw.slots.mapNotNull { slot ->
                reconcileWidget(slot, slot.appWidgetId, slot.providerComponent) {
                    it.copy(appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID)
                }
            }
        )
    }

    val cleanedPinnedShortcuts = linkedMapOf<String, PinnedShortcut>()
    restoredRaw.pinnedShortcuts.forEach { (scId, sc) ->
        val kept = if (LauncherBuiltinShortcuts.isPopupWidget(sc)) {
            reconcileWidget(sc, sc.popupWidgetId, sc.popupWidgetProvider) {
                it.copy(popupWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID)
            }
        } else {
            sc
        }
        if (kept != null) cleanedPinnedShortcuts[scId] = kept
    }

    val allRestoredWidgetIds = collectAllBoundWidgetIds(
        cleanedPages, cleanedFolders, cleanedSmartHubWidgets, cleanedPinnedShortcuts
    )
    val existingWidgetIds = collectAllBoundWidgetIds(
        currentState.pages, currentState.folders, currentState.smartHubWidgets, currentState.pinnedShortcuts
    )
    val widgetIdsToDelete = existingWidgetIds.filterNot { it in allRestoredWidgetIds }

    val droppedShortcutIds = restoredRaw.pinnedShortcuts.keys - cleanedPinnedShortcuts.keys
    val finalPages = if (droppedShortcutIds.isEmpty()) cleanedPages else cleanedPages.map { page ->
        page.copy(items = page.items.filterNot { it is HomeItem.PinnedShortcutRef && it.shortcutId in droppedShortcutIds })
    }
    val finalFolders = if (droppedShortcutIds.isEmpty()) cleanedFolders else cleanedFolders.mapValues { (_, f) ->
        if (f.shortcutIds.any { it in droppedShortcutIds }) {
            f.copy(
                shortcutIds = f.shortcutIds.filterNot { it in droppedShortcutIds },
                customItemOrder = f.customItemOrder.filterNot { tok ->
                    droppedShortcutIds.any { sid -> tok == FolderItemOrderKeys.forShortcut(sid) }
                }
            )
        } else {
            f
        }
    }
    val droppedPinTokens = droppedShortcutIds.mapTo(HashSet()) { DrawerPinnedItemKeys.forShortcut(it) }
    val droppedUsageKeys = droppedShortcutIds.mapTo(HashSet()) { MostUsedKeys.forShortcut(it) }
    val restoredDraft = restoredRaw.copy(
        folders = finalFolders,
        pages = finalPages,
        drawerShortcutIds = restoredRaw.drawerShortcutIds.filterNot { it in droppedShortcutIds },
        pinnedDrawerItemOrder = restoredRaw.pinnedDrawerItemOrder.filterNot { it in droppedPinTokens },
        recentSearchItems = restoredRaw.recentSearchItems.filterNot {
            it is RecentSearchItem.Shortcut && it.shortcutId in droppedShortcutIds
        },
        appUsageStats = if (droppedUsageKeys.isEmpty()) restoredRaw.appUsageStats else restoredRaw.appUsageStats - droppedUsageKeys,
        smartHubWidgets = cleanedSmartHubWidgets,
        pinnedShortcuts = cleanedPinnedShortcuts,
        settings = restoredRaw.settings.let { rs ->
            val dtDropped = rs.doubleTapHomeAction == HomeGestureAction.LAUNCH_SHORTCUT &&
                (rs.doubleTapHomeTarget.isBlank() || rs.doubleTapHomeTarget !in cleanedPinnedShortcuts)
            val suDropped = rs.swipeUpHomeAction == HomeGestureAction.LAUNCH_SHORTCUT &&
                (rs.swipeUpHomeTarget.isBlank() || rs.swipeUpHomeTarget !in cleanedPinnedShortcuts)
            val sdDropped = rs.swipeDownHomeAction == HomeGestureAction.LAUNCH_SHORTCUT &&
                (rs.swipeDownHomeTarget.isBlank() || rs.swipeDownHomeTarget !in cleanedPinnedShortcuts)
            rs.copy(
                weatherApiKey = rs.weatherApiKey.ifBlank { currentState.settings.weatherApiKey },
                openWeatherApiKey = rs.openWeatherApiKey.ifBlank { currentState.settings.openWeatherApiKey },
                doubleTapHomeAction = if (dtDropped) HomeGestureAction.NONE else rs.doubleTapHomeAction,
                doubleTapHomeTarget = if (dtDropped) "" else rs.doubleTapHomeTarget,
                swipeUpHomeAction = if (suDropped) HomeGestureAction.NONE else rs.swipeUpHomeAction,
                swipeUpHomeTarget = if (suDropped) "" else rs.swipeUpHomeTarget,
                swipeDownHomeAction = if (sdDropped) HomeGestureAction.NONE else rs.swipeDownHomeAction,
                swipeDownHomeTarget = if (sdDropped) "" else rs.swipeDownHomeTarget
            )
        },
        primaryPageIndex = restoredRaw.primaryPageIndex.coerceIn(0, (finalPages.size - 1).coerceAtLeast(0))
    )
    val cleanedState = pruneOrphanPinnedShortcuts(
        pruneDeletedTokensFromHubs(restoredDraft, deletedShortcutIds = droppedShortcutIds)
    )

    return PreparedRestoreResult(
        cleanedState = cleanedState,
        widgetIdsToDelete = widgetIdsToDelete,
        summary = RestoreSummary(
            pageCount = cleanedState.pages.size,
            folderCount = cleanedState.folders.size,
            widgetsNeedRebind = widgetsNeedRebind,
            skippedUnavailableWidgets = skippedUnavailable
        )
    )
}

internal fun reconcileInstalledAppsState(
    current: LauncherState,
    installedApps: List<AppInfo>
): LauncherState? {
    if (installedApps.isEmpty()) return null
    val installedByKey = installedApps.associateBy { it.key }
    val installedByPkg = installedApps.groupBy { it.packageName }

    fun remapAppKey(storedKey: String): String {
        if (storedKey in installedByKey) return storedKey
        val hashIdx = storedKey.indexOf("#u")
        val targetSerial = if (hashIdx >= 0) storedKey.substring(hashIdx + 2).toLongOrNull() else null
        val pkg = storedKey.substringBefore('/')
        val replacement = if (pkg.isNotBlank()) {
            installedByPkg[pkg]?.firstOrNull { candidate ->
                if (targetSerial != null) {
                    !candidate.isPersonalProfile && candidate.userSerialNumber == targetSerial
                } else {
                    candidate.isPersonalProfile
                }
            }
        } else {
            null
        }
        return if (replacement != null && replacement.key != storedKey) replacement.key else storedKey
    }

    var pagesChanged = false
    val updatedPages = current.pages.map { page ->
        var pageModified = false
        val seenPageAppKeys = HashSet<String>()
        val nextItems = page.items.mapNotNull { item ->
            if (item is HomeItem.AppShortcut) {
                val mapped = remapAppKey(item.appKey)
                if (!seenPageAppKeys.add(mapped)) {
                    pageModified = true
                    null
                } else if (mapped != item.appKey) {
                    pageModified = true
                    item.copy(appKey = mapped)
                } else {
                    item
                }
            } else {
                item
            }
        }
        if (pageModified) {
            pagesChanged = true
            page.copy(items = nextItems)
        } else {
            page
        }
    }

    var foldersChanged = false
    val updatedFolders = LinkedHashMap<String, LauncherFolder>(current.folders.size)
    val allFolderAppKeys = HashSet<String>()

    current.folders.forEach { (id, folder) ->
        var keysChanged = false
        val remappedOrder = folder.customItemOrder.toMutableList()
        val nextAppKeys = folder.appKeys.map { storedKey ->
            val mapped = remapAppKey(storedKey)
            if (mapped != storedKey) {
                keysChanged = true
                val oldToken = FolderItemOrderKeys.forApp(storedKey)
                val newToken = FolderItemOrderKeys.forApp(mapped)
                val ordIdx = remappedOrder.indexOf(oldToken)
                if (ordIdx >= 0) remappedOrder[ordIdx] = newToken
            }
            mapped
        }.distinct()

        allFolderAppKeys.addAll(nextAppKeys)
        if (keysChanged) {
            foldersChanged = true
            updatedFolders[id] = folder.copy(
                appKeys = nextAppKeys,
                customItemOrder = remappedOrder.distinct()
            )
        } else {
            updatedFolders[id] = folder
        }
    }

    val nextRemembered = LinkedHashMap<String, String>()
    allFolderAppKeys.forEach { key ->
        val liveLabel = installedByKey[key]?.label
        val existingLabel = current.rememberedAppLabels[key]
        val resolved = liveLabel ?: existingLabel
        if (!resolved.isNullOrBlank()) {
            nextRemembered[key] = resolved
        }
    }

    var pinnedChanged = false
    val updatedPinnedOrder = current.pinnedDrawerItemOrder.map { token ->
        val storedAppKey = DrawerPinnedItemKeys.appKeyFrom(token) ?: return@map token
        val mapped = remapAppKey(storedAppKey)
        if (mapped != storedAppKey) {
            pinnedChanged = true
            DrawerPinnedItemKeys.forApp(mapped)
        } else {
            token
        }
    }.distinct()

    var hiddenChanged = false
    val updatedHiddenKeys = current.hiddenDrawerItemKeys.mapTo(LinkedHashSet()) { token ->
        val storedAppKey = DrawerHiddenItemKeys.appKeyFrom(token) ?: return@mapTo token
        val mapped = remapAppKey(storedAppKey)
        if (mapped != storedAppKey) {
            hiddenChanged = true
            DrawerHiddenItemKeys.forApp(mapped)
        } else {
            token
        }
    }

    var lockedChanged = false
    val updatedLockedKeys = current.lockedAppKeys.mapTo(LinkedHashSet()) { storedAppKey ->
        val mapped = remapAppKey(storedAppKey)
        if (mapped != storedAppKey) {
            lockedChanged = true
        }
        mapped
    }

    var containersChanged = false
    val updatedContainers = current.notificationCardContainers.map { container ->
        var containerModified = false
        fun remapAppToken(tok: String): String {
            if (!tok.startsWith("app:")) return tok
            val oldKey = tok.removePrefix("app:")
            val newKey = remapAppKey(oldKey)
            if (newKey != oldKey) {
                containerModified = true
                return "app:$newKey"
            }
            return tok
        }
        val nextManual = container.manualItemTokens.map(::remapAppToken).distinct()
        val nextOrder = container.customItemOrder.map(::remapAppToken).distinct()
        val nextExcluded = container.excludedItemTokens.map(::remapAppToken).distinct()
        if (containerModified) {
            containersChanged = true
            container.copy(
                manualItemTokens = nextManual,
                customItemOrder = nextOrder,
                excludedItemTokens = nextExcluded
            )
        } else {
            container
        }
    }

    var hubWidgetsChanged = false
    val updatedHubWidgets = current.smartHubWidgets.map { hw ->
        if (hw.canvasIcons.isEmpty()) {
            hw
        } else {
            var iconsModified = false
            val nextIcons = hw.canvasIcons.map { icon ->
                if (icon.token.startsWith("app:")) {
                    val mapped = "app:${remapAppKey(icon.token.removePrefix("app:"))}"
                    if (mapped != icon.token) {
                        iconsModified = true
                        icon.copy(token = mapped)
                    } else {
                        icon
                    }
                } else {
                    icon
                }
            }
            if (iconsModified) {
                hubWidgetsChanged = true
                hw.copy(canvasIcons = nextIcons)
            } else {
                hw
            }
        }
    }

    var recentChanged = false
    val updatedRecent = current.recentSearchItems.map { item ->
        if (item is RecentSearchItem.App) {
            val mapped = remapAppKey(item.appKey)
            if (mapped != item.appKey) {
                recentChanged = true
                RecentSearchItem.App(mapped)
            } else {
                item
            }
        } else {
            item
        }
    }.distinctBy { it.id }

    var usageChanged = false
    val updatedUsage = LinkedHashMap<String, AppUsageStats>(current.appUsageStats.size)
    current.appUsageStats.forEach { (key, stats) ->
        val mappedKey = if (MostUsedKeys.isShortcutKey(key) || MostUsedKeys.isContactKey(key)) {
            key
        } else {
            val remapped = remapAppKey(key)
            if (remapped != key) usageChanged = true
            remapped
        }
        val prev = updatedUsage[mappedKey]
        updatedUsage[mappedKey] = if (prev == null) {
            stats
        } else {
            AppUsageStats(
                score = prev.score + stats.score,
                lastLaunchMillis = maxOf(prev.lastLaunchMillis, stats.lastLaunchMillis),
                totalLaunches = prev.totalLaunches + stats.totalLaunches
            )
        }
    }

    val curSettings = current.settings
    val nextDoubleTapTarget = if (
        curSettings.doubleTapHomeAction == HomeGestureAction.LAUNCH_APP &&
        curSettings.doubleTapHomeTarget.isNotBlank()
    ) {
        remapAppKey(curSettings.doubleTapHomeTarget)
    } else {
        curSettings.doubleTapHomeTarget
    }
    val nextSwipeUpTarget = if (
        curSettings.swipeUpHomeAction == HomeGestureAction.LAUNCH_APP &&
        curSettings.swipeUpHomeTarget.isNotBlank()
    ) {
        remapAppKey(curSettings.swipeUpHomeTarget)
    } else {
        curSettings.swipeUpHomeTarget
    }
    val nextSwipeDownTarget = if (
        curSettings.swipeDownHomeAction == HomeGestureAction.LAUNCH_APP &&
        curSettings.swipeDownHomeTarget.isNotBlank()
    ) {
        remapAppKey(curSettings.swipeDownHomeTarget)
    } else {
        curSettings.swipeDownHomeTarget
    }
    val gesturesChanged = nextDoubleTapTarget != curSettings.doubleTapHomeTarget ||
        nextSwipeUpTarget != curSettings.swipeUpHomeTarget ||
        nextSwipeDownTarget != curSettings.swipeDownHomeTarget

    var customLabelsChanged = false
    val updatedCustomLabels = LinkedHashMap<String, String>(current.customAppLabels.size)
    current.customAppLabels.forEach { (storedKey, lbl) ->
        val mapped = remapAppKey(storedKey)
        if (mapped != storedKey) customLabelsChanged = true
        if (mapped !in updatedCustomLabels) {
            updatedCustomLabels[mapped] = lbl
        }
    }

    var aliasesChanged = false
    val updatedAliases = LinkedHashMap<String, String>(current.appSearchAliases.size)
    current.appSearchAliases.forEach { (storedKey, aliases) ->
        val mapped = remapAppKey(storedKey)
        if (mapped != storedKey) aliasesChanged = true
        if (mapped !in updatedAliases) {
            updatedAliases[mapped] = aliases
        }
    }

    val labelsChanged = nextRemembered != current.rememberedAppLabels
    if (
        !pagesChanged &&
        !foldersChanged &&
        !labelsChanged &&
        !customLabelsChanged &&
        !aliasesChanged &&
        !pinnedChanged &&
        !hiddenChanged &&
        !lockedChanged &&
        !containersChanged &&
        !hubWidgetsChanged &&
        !recentChanged &&
        !usageChanged &&
        !gesturesChanged
    ) {
        return null
    }

    return current.copy(
        settings = if (gesturesChanged) {
            curSettings.copy(
                doubleTapHomeTarget = nextDoubleTapTarget,
                swipeUpHomeTarget = nextSwipeUpTarget,
                swipeDownHomeTarget = nextSwipeDownTarget
            )
        } else {
            curSettings
        },
        pages = if (pagesChanged) updatedPages else current.pages,
        folders = if (foldersChanged) updatedFolders else current.folders,
        rememberedAppLabels = nextRemembered,
        customAppLabels = if (customLabelsChanged) updatedCustomLabels else current.customAppLabels,
        appSearchAliases = if (aliasesChanged) updatedAliases else current.appSearchAliases,
        pinnedDrawerItemOrder = if (pinnedChanged) updatedPinnedOrder else current.pinnedDrawerItemOrder,
        hiddenDrawerItemKeys = if (hiddenChanged) updatedHiddenKeys else current.hiddenDrawerItemKeys,
        lockedAppKeys = if (lockedChanged) updatedLockedKeys else current.lockedAppKeys,
        notificationCardContainers = if (containersChanged) updatedContainers else current.notificationCardContainers,
        smartHubWidgets = if (hubWidgetsChanged) updatedHubWidgets else current.smartHubWidgets,
        recentSearchItems = if (recentChanged) updatedRecent else current.recentSearchItems,
        appUsageStats = if (usageChanged) updatedUsage else current.appUsageStats
    )
}
