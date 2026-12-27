package com.anu.launcher.data

import android.appwidget.AppWidgetManager
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.ItemUsageStats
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
import com.anu.launcher.model.UsageKeys
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.BuiltinWidgetType
import com.anu.launcher.model.DockTokens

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
        current.usageStats.keys.forEach { key ->
            UsageKeys.shortcutIdFromKey(key)?.let { add(it) }
        }
        current.pages.forEach { page ->
            page.items.forEach { item ->
                if (item is HomeItem.BuiltinWidget && item.type == BuiltinWidgetType.ITEMS) {
                    item.itemsConfig?.manualItemTokens?.forEach { tok ->
                        if (tok.startsWith("shortcut:")) {
                            val sid = tok.removePrefix("shortcut:")
                            if (sid.isNotBlank()) add(sid)
                        }
                    }
                }
            }
        }
        current.settings.dockTokens.forEach { tok ->
            DockTokens.shortcutIdFrom(tok)?.let { add(it) }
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
        current.pinnedDrawerContactLookupKeys.forEach { add(it) }
        current.usageStats.keys.forEach { key ->
            UsageKeys.contactLookupKeyFromKey(key)?.let { add(it) }
        }
        current.pages.forEach { page ->
            page.items.forEach { item ->
                if (item is HomeItem.BuiltinWidget && item.type == BuiltinWidgetType.ITEMS) {
                    item.itemsConfig?.manualItemTokens?.forEach { tok ->
                        if (tok.startsWith("contact:")) {
                            val lk = tok.removePrefix("contact:")
                            if (lk.isNotBlank()) add(lk)
                        }
                    }
                }
            }
        }
        current.settings.dockTokens.forEach { tok ->
            DockTokens.contactLookupKeyFrom(tok)?.let { add(it) }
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

    var itemWidgetsChanged = false
    val nextPages = current.pages.map { page ->
        var pageChanged = false
        val nextItems = page.items.map { item ->
            val cfg = (item as? HomeItem.BuiltinWidget)?.takeIf { it.type == BuiltinWidgetType.ITEMS }?.itemsConfig
            if (cfg == null) {
                item
            } else {
                val nextManual = cfg.manualItemTokens.filter(::isValidItemToken)
                val nextOrder = cfg.customItemOrder.filter(::isValidItemToken)
                val nextExcluded = cfg.excludedItemTokens.filter(::isValidItemToken)
                val nextSourceFolders = cfg.sourceFolderIds.filter { fid ->
                    SmartFolders.isSmartFolder(fid) || fid in current.folders
                }
                if (
                    nextManual.size == cfg.manualItemTokens.size &&
                    nextOrder.size == cfg.customItemOrder.size &&
                    nextExcluded.size == cfg.excludedItemTokens.size &&
                    nextSourceFolders.size == cfg.sourceFolderIds.size
                ) {
                    item
                } else {
                    pageChanged = true
                    itemWidgetsChanged = true
                    item.copy(
                        itemsConfig = cfg.copy(
                            manualItemTokens = nextManual,
                            customItemOrder = nextOrder,
                            excludedItemTokens = nextExcluded,
                            sourceFolderIds = nextSourceFolders
                        )
                    )
                }
            }
        }
        if (pageChanged) page.copy(items = nextItems) else page
    }

    val cleanedDockTokens = current.settings.dockTokens.filter(::isValidItemToken)
    val dockChanged = cleanedDockTokens.size != current.settings.dockTokens.size

    var usagePruned = false
    val nextUsageStats = if (
        current.usageStats.keys.any { key ->
            val fid = UsageKeys.folderIdFromKey(key)
            val sid = UsageKeys.shortcutIdFromKey(key)
            val lk = UsageKeys.contactLookupKeyFromKey(key)
            (fid != null && fid !in current.folders) ||
                (sid != null && sid !in nextPinned) ||
                (lk != null && lk !in nextContacts)
        }
    ) {
        usagePruned = true
        current.usageStats.filterKeys { key ->
            val fid = UsageKeys.folderIdFromKey(key)
            val sid = UsageKeys.shortcutIdFromKey(key)
            val lk = UsageKeys.contactLookupKeyFromKey(key)
            when {
                fid != null -> fid in current.folders
                sid != null -> sid in nextPinned
                lk != null -> lk in nextContacts
                else -> true
            }
        }
    } else {
        current.usageStats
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

    val nextContactDefaults = if (
        current.contactDefaultActions.isNotEmpty() &&
        !current.contactDefaultActions.keys.all { it in nextContacts }
    ) {
        current.contactDefaultActions.filterKeys { it in nextContacts }
    } else {
        current.contactDefaultActions
    }

    if (
        nextPinned === current.pinnedShortcuts &&
        nextContacts === current.cachedContacts &&
        !itemWidgetsChanged &&
        !dockChanged &&
        !usagePruned &&
        nextHidden.size == current.hiddenDrawerItemKeys.size &&
        nextContactDefaults === current.contactDefaultActions
    ) {
        return current
    }
    return current.copy(
        pages = if (itemWidgetsChanged) nextPages else current.pages,
        settings = if (dockChanged) current.settings.copy(dockTokens = DockTokens.sanitize(cleanedDockTokens)) else current.settings,
        pinnedShortcuts = nextPinned,
        cachedContacts = nextContacts,
        contactDefaultActions = nextContactDefaults,
        usageStats = nextUsageStats,
        hiddenDrawerItemKeys = nextHidden
    )
}

internal fun isShortcutPinnedAnywhere(current: LauncherState, shortcutId: String): Boolean {
    if (shortcutId in current.drawerShortcutIds) return true
    if (shortcutId in current.pinnedDrawerShortcutIds) return true
    if (current.folders.values.any { shortcutId in it.shortcutIds }) return true
    val manualToken = "shortcut:$shortcutId"
    if (manualToken in current.settings.dockTokens) return true
    if (current.pages.any { page ->
            page.items.any { item ->
                item is HomeItem.BuiltinWidget &&
                    item.type == BuiltinWidgetType.ITEMS &&
                    item.itemsConfig?.manualItemTokens?.contains(manualToken) == true
            }
        }
    ) return true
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

internal fun isContactPinnedAnywhere(current: LauncherState, lookupKey: String): Boolean {
    if (lookupKey in current.drawerContactLookupKeys) return true
    if (lookupKey in current.pinnedDrawerContactLookupKeys) return true
    if (current.folders.values.any { lookupKey in it.contactLookupKeys }) return true
    val manualToken = "contact:$lookupKey"
    if (manualToken in current.settings.dockTokens) return true
    if (current.pages.any { page ->
            page.items.any { item ->
                item is HomeItem.BuiltinWidget &&
                    item.type == BuiltinWidgetType.ITEMS &&
                    item.itemsConfig?.manualItemTokens?.contains(manualToken) == true
            }
        }
    ) return true
    return current.pages.any { page ->
        page.items.any { it is HomeItem.ContactRef && it.lookupKey == lookupKey }
    }
}

internal fun pruneDeletedTokensFromWidgets(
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
    var itemsWidgetsChanged = false
    val nextPages = current.pages.map { page ->
        var pageChanged = false
        val nextItems = page.items.map { item ->
            val cfg = (item as? HomeItem.BuiltinWidget)?.takeIf { it.type == BuiltinWidgetType.ITEMS }?.itemsConfig
            if (cfg == null) {
                item
            } else {
                val nextManual = cfg.manualItemTokens.filterNot { it in removedTokens }
                val nextOrder = cfg.customItemOrder.filterNot { it in removedTokens }
                val nextExcluded = cfg.excludedItemTokens.filterNot { it in removedTokens }
                val nextSourceFolders = if (deletedFolderIds.isNotEmpty()) {
                    cfg.sourceFolderIds.filterNot { it in deletedFolderIds }
                } else {
                    cfg.sourceFolderIds
                }
                if (
                    nextManual.size != cfg.manualItemTokens.size ||
                    nextOrder.size != cfg.customItemOrder.size ||
                    nextExcluded.size != cfg.excludedItemTokens.size ||
                    nextSourceFolders.size != cfg.sourceFolderIds.size
                ) {
                    pageChanged = true
                    itemsWidgetsChanged = true
                    item.copy(
                        itemsConfig = cfg.copy(
                            manualItemTokens = nextManual,
                            customItemOrder = nextOrder,
                            excludedItemTokens = nextExcluded,
                            sourceFolderIds = nextSourceFolders
                        )
                    )
                } else {
                    item
                }
            }
        }
        if (pageChanged) page.copy(items = nextItems) else page
    }
    val nextDockTokens = current.settings.dockTokens.filterNot { it in removedTokens }
    val dockChanged = nextDockTokens.size != current.settings.dockTokens.size
    if (!itemsWidgetsChanged && !dockChanged) return current
    return current.copy(
        pages = if (itemsWidgetsChanged) nextPages else current.pages,
        settings = if (dockChanged) current.settings.copy(dockTokens = DockTokens.sanitize(nextDockTokens)) else current.settings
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
        shortcuts: Map<String, PinnedShortcut>
    ): Set<Int> = buildSet {
        pages.forEach { p -> p.items.filterIsInstance<HomeItem.Widget>().forEach { add(it.appWidgetId) } }
        folders.values.forEach { f -> f.widgets.forEach { add(it.appWidgetId) } }
        shortcuts.values.forEach { add(it.popupWidgetId) }
        remove(AppWidgetManager.INVALID_APPWIDGET_ID)
    }

    val cleanedPages = normalizeHomePages(
        pages = restoredRaw.pages.map { page ->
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
        },
        settings = restoredRaw.settings
    )

    val cleanedFolders = restoredRaw.folders.mapValues { (_, folder) ->
        folder.copy(
            widgets = folder.widgets.mapNotNull { fw ->
                reconcileWidget(fw, fw.appWidgetId, fw.providerComponent) {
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

    val droppedShortcutIds = restoredRaw.pinnedShortcuts.keys - cleanedPinnedShortcuts.keys
    val finalPages = if (droppedShortcutIds.isEmpty()) cleanedPages else cleanedPages.map { page ->
        page.copy(items = page.items.filterNot { it is HomeItem.PinnedShortcutRef && it.shortcutId in droppedShortcutIds })
    }
    val droppedFolderOrderTokens = if (droppedShortcutIds.isEmpty()) {
        emptySet()
    } else {
        droppedShortcutIds.mapTo(HashSet(droppedShortcutIds.size)) { FolderItemOrderKeys.forShortcut(it) }
    }
    val finalFolders = if (droppedShortcutIds.isEmpty()) cleanedFolders else cleanedFolders.mapValues { (_, f) ->
        if (f.shortcutIds.any { it in droppedShortcutIds } || f.customItemOrder.any { it in droppedFolderOrderTokens }) {
            f.copy(
                shortcutIds = f.shortcutIds.filterNot { it in droppedShortcutIds },
                customItemOrder = f.customItemOrder.filterNot { it in droppedFolderOrderTokens }
            )
        } else {
            f
        }
    }
    val droppedPinTokens = droppedShortcutIds.mapTo(HashSet()) { DrawerPinnedItemKeys.forShortcut(it) }
    val droppedUsageKeys = droppedShortcutIds.mapTo(HashSet()) { UsageKeys.forShortcut(it) }
    val restoredDraft = restoredRaw.copy(
        folders = finalFolders,
        pages = finalPages,
        drawerShortcutIds = restoredRaw.drawerShortcutIds.filterNot { it in droppedShortcutIds },
        pinnedDrawerItemOrder = restoredRaw.pinnedDrawerItemOrder.filterNot { it in droppedPinTokens },
        usageStats = if (droppedUsageKeys.isEmpty()) restoredRaw.usageStats else restoredRaw.usageStats - droppedUsageKeys,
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
        pruneDeletedTokensFromWidgets(restoredDraft, deletedShortcutIds = droppedShortcutIds)
    )

    val allRestoredWidgetIds = collectAllBoundWidgetIds(
        cleanedState.pages, cleanedState.folders, cleanedState.pinnedShortcuts
    )
    val existingWidgetIds = collectAllBoundWidgetIds(
        currentState.pages, currentState.folders, currentState.pinnedShortcuts
    )
    val widgetIdsToDelete = existingWidgetIds.filterNot { it in allRestoredWidgetIds }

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

    var dockTokensChanged = false
    val updatedDockTokens = current.settings.dockTokens.map { tok ->
        val oldKey = DockTokens.appKeyFrom(tok) ?: return@map tok
        val newKey = remapAppKey(oldKey)
        if (newKey != oldKey) {
            dockTokensChanged = true
            DockTokens.forApp(newKey)
        } else {
            tok
        }
    }.distinct()

    val pagesWithRemappedItems = updatedPages.map { page ->
        var pageItemsChanged = false
        val nextItems = page.items.map { item ->
            val cfg = (item as? HomeItem.BuiltinWidget)?.takeIf { it.type == BuiltinWidgetType.ITEMS }?.itemsConfig
            if (cfg == null) {
                item
            } else {
                var cfgModified = false
                fun remapAppToken(tok: String): String {
                    if (!tok.startsWith("app:")) return tok
                    val oldKey = tok.removePrefix("app:")
                    val newKey = remapAppKey(oldKey)
                    if (newKey != oldKey) {
                        cfgModified = true
                        return "app:$newKey"
                    }
                    return tok
                }
                val nextManual = cfg.manualItemTokens.map(::remapAppToken).distinct()
                val nextOrder = cfg.customItemOrder.map(::remapAppToken).distinct()
                val nextExcluded = cfg.excludedItemTokens.map(::remapAppToken).distinct()
                if (cfgModified) {
                    pageItemsChanged = true
                    pagesChanged = true
                    item.copy(
                        itemsConfig = cfg.copy(
                            manualItemTokens = nextManual,
                            customItemOrder = nextOrder,
                            excludedItemTokens = nextExcluded
                        )
                    )
                } else {
                    item
                }
            }
        }
        if (pageItemsChanged) page.copy(items = nextItems) else page
    }

    var usageChanged = false
    val updatedUsage = LinkedHashMap<String, ItemUsageStats>(current.usageStats.size)
    current.usageStats.forEach { (key, stats) ->
        val mappedKey = if (UsageKeys.isShortcutKey(key) || UsageKeys.isContactKey(key) || UsageKeys.isFolderKey(key)) {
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
            ItemUsageStats(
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

    val labelsChanged = nextRemembered != current.rememberedAppLabels
    if (
        !pagesChanged &&
        !foldersChanged &&
        !labelsChanged &&
        !pinnedChanged &&
        !hiddenChanged &&
        !lockedChanged &&
        !dockTokensChanged &&
        !usageChanged &&
        !gesturesChanged
    ) {
        return null
    }

    return current.copy(
        settings = if (gesturesChanged || dockTokensChanged) {
            curSettings.copy(
                doubleTapHomeTarget = nextDoubleTapTarget,
                swipeUpHomeTarget = nextSwipeUpTarget,
                swipeDownHomeTarget = nextSwipeDownTarget,
                dockTokens = if (dockTokensChanged) updatedDockTokens else curSettings.dockTokens
            )
        } else {
            curSettings
        },
        pages = if (pagesChanged) pagesWithRemappedItems else current.pages,
        folders = if (foldersChanged) updatedFolders else current.folders,
        rememberedAppLabels = nextRemembered,
        pinnedDrawerItemOrder = if (pinnedChanged) updatedPinnedOrder else current.pinnedDrawerItemOrder,
        hiddenDrawerItemKeys = if (hiddenChanged) updatedHiddenKeys else current.hiddenDrawerItemKeys,
        lockedAppKeys = if (lockedChanged) updatedLockedKeys else current.lockedAppKeys,
        usageStats = if (usageChanged) updatedUsage else current.usageStats
    )
}


