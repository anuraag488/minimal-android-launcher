package com.anu.launcher.ui.components

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items as lazyRowItems
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.CompactChipConfig
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.DrawerPinnedItemKeys
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.MostUsedEntry
import com.anu.launcher.model.NotificationCardContainerConfig
import com.anu.launcher.model.NotificationCardContainerSource
import com.anu.launcher.model.MostUsedKeys
import com.anu.launcher.model.NewlyInstalledConfig
import com.anu.launcher.model.NotificationCardContainerSortMode
import com.anu.launcher.model.NotificationCardContainerStyle
import com.anu.launcher.model.NotificationCardItemContainer
import androidx.compose.ui.geometry.Offset
import com.anu.launcher.model.FloatingSearchExtraButton
import com.anu.launcher.model.FloatingSearchGestureAction
import com.anu.launcher.model.NotificationCardSearchPosition
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.RecentSearchItem
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.ui.screens.AZ_PAD_ALL_SENTINEL
import com.anu.launcher.ui.screens.ActiveAzPadOverlayState
import com.anu.launcher.ui.screens.AzPadHitResult
import com.anu.launcher.ui.screens.DrawerAzPadBoundsHolder
import com.anu.launcher.ui.screens.DrawerAzPadCell
import com.anu.launcher.ui.screens.DrawerFilterButton
import com.anu.launcher.ui.screens.DrawerOverflowMenuButton
import com.anu.launcher.ui.screens.DrawerSortButton
import com.anu.launcher.ui.theme.LocalLauncherPalette
import kotlin.math.roundToInt
import com.anu.launcher.ui.theme.LocalLauncherIconShape
import com.anu.launcher.ui.theme.LocalLauncherCornerRadiusDp
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.TextStyle
import com.anu.launcher.model.CompactChipMetrics
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.FolderSortMode
import androidx.compose.runtime.LaunchedEffect
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.SmartHubWidget
import androidx.compose.runtime.DisposableEffect
import com.anu.launcher.model.SmartHubWidgetSlot


class NotificationCardQuickHubBridge(
    val launcherState: LauncherState = LauncherState(),
    val allApps: List<AppInfo> = emptyList(),
    val appsByKey: Map<String, AppInfo> = emptyMap(),
    val appIconByPackage: Map<String, ImageBitmap?> = emptyMap(),
    val shortcutIcons: Map<String, ImageBitmap?> = emptyMap(),
    val cachedContactPhotos: Map<String, ImageBitmap?> = emptyMap(),
    val notifications: List<ActiveNotificationItem> = emptyList(),
    val notifiedAppKeys: List<String> = emptyList(),
    val searchPosition: NotificationCardSearchPosition = NotificationCardSearchPosition.OFF,
    val containers: List<NotificationCardItemContainer> = emptyList(),
    val smartHubWidgets: List<SmartHubWidget> = emptyList(),
    val editingSmartHubWidgetId: String? = null,
    val azPadRows: List<List<DrawerAzPadCell>> = emptyList(),
    val foldersCount: Int = 0,
    val addedItemsCount: Int = 0,
    val hiddenItemsCount: Int = 0,
    val hasReorderablePinnedItems: Boolean = false,
    val onLaunchApp: (AppInfo) -> Unit = {},
    val onLongPressApp: (AppInfo, Rect?) -> Unit = { _, _ -> },
    val onLaunchShortcut: (PinnedShortcut) -> Unit = {},
    val onLongPressShortcut: (PinnedShortcut, Rect?) -> Unit = { _, _ -> },
    val onOpenContact: (CachedContact) -> Unit = {},
    val onLongPressContact: (CachedContact, Rect?) -> Unit = { _, _ -> },
    val onOpenFolder: (LauncherFolder, Rect?) -> Unit = { _, _ -> },
    val onLongPressFolder: (LauncherFolder, Rect?) -> Unit = { _, _ -> },
    val onOpenDrawer: () -> Unit = {},
    val onOpenDrawerSearch: () -> Unit = {},
    val onOpenDrawerWithAzLetter: (String) -> Unit = {},
    val onLockScreen: () -> Unit = {},
    val onUpdateAzPadOverlay: (ActiveAzPadOverlayState?) -> Unit = {},
    val onSelectSortModeAndOpenDrawer: (DrawerSortMode) -> Unit = {},
    val onSelectFilterModeAndOpenDrawer: (DrawerFilterMode) -> Unit = {},
    val onCreateDrawerFolder: () -> Unit = {},
    val onReorderPinnedItems: () -> Unit = {},
    val onAddDrawerShortcut: () -> Unit = {},
    val onAddDrawerContact: () -> Unit = {},
    val onCreateContact: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onBackupLayout: () -> Unit = {},
    val onRestoreLayout: () -> Unit = {},
    val onSetEditingSmartHubWidgetId: (String?) -> Unit = {},
    val onAddWidgetToSmartHubContainer: (String) -> Unit = {},
    val onToggleSmartHubWidgetSlotPadding: (containerId: String, slotId: String) -> Unit = { _, _ -> },
    val onOpenSmartHubWidgetSettings: (Int) -> Unit = {},
    val onRebindSmartHubWidgetSlot: (containerId: String, slot: SmartHubWidgetSlot) -> Unit = { _, _ -> },
    val onDeleteSmartHubWidgetSlot: (containerId: String, slotId: String) -> Unit = { _, _ -> },
    val onAddIconsToSmartHubCanvas: (containerId: String) -> Unit = {},
    val onMoveOrResizeSmartHubCanvasWidget: (containerId: String, slotId: String, newRect: GridRect) -> Boolean = { _, _, _ -> false },
    val onMoveSmartHubCanvasIcon: (containerId: String, iconId: String, targetCol: Int, targetRow: Int) -> Boolean = { _, _, _, _ -> false },
    val onDeleteSmartHubCanvasIcon: (containerId: String, iconId: String) -> Unit = { _, _ -> },
    val onUpdateSmartHubCanvasGridSize: (containerId: String, gridColumns: Int?, gridRows: Int?) -> Boolean = { _, _, _ -> false },
    val onSetSmartHubCanvasDynamicHeight: (containerId: String, dynamicHeight: Boolean) -> Unit = { _, _ -> },
    val onLongPressCanvasIcon: (containerId: String, iconId: String, tile: QuickHubTileItem, anchorRect: Rect?) -> Unit = { _, _, _, _ -> },
    val onLongPressCanvasWidget: (containerId: String, slotId: String, anchorRect: Rect?) -> Unit = { _, _, _ -> },
    val onLongPressSmartHubContainer: (cardId: String, sectionToken: String) -> Unit = { _, _ -> }
)

val LocalNotificationCardQuickHubBridge = compositionLocalOf { NotificationCardQuickHubBridge() }

sealed interface QuickHubTileItem {
    val uniqueKey: String
    val label: String

    data class AppTile(val app: AppInfo, val isPinned: Boolean) : QuickHubTileItem {
        override val uniqueKey: String get() = "app:${app.key}"
        override val label: String get() = app.label
    }

    data class ShortcutTile(val shortcut: PinnedShortcut, val isPinned: Boolean) : QuickHubTileItem {
        override val uniqueKey: String get() = "shortcut:${shortcut.id}"
        override val label: String get() = shortcut.label
    }

    data class ContactTile(val contact: CachedContact) : QuickHubTileItem {
        override val uniqueKey: String get() = "contact:${contact.lookupKey}"
        override val label: String get() = contact.displayName
    }

    data class FolderTile(val folder: LauncherFolder, val isLinked: Boolean) : QuickHubTileItem {
        override val uniqueKey: String get() = "folder:${folder.id}"
        override val label: String get() = folder.name
    }
}

internal fun resolveQuickHubItems(
    container: NotificationCardItemContainer,
    bridge: NotificationCardQuickHubBridge,
    applyMaxLimit: Boolean = true,
    externalExcludedKeys: Set<String> = emptySet()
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
            externalExcludedKeys = emptySet()
        ).forEach { excludedKeys.add(it.uniqueKey) }
    }

    val notifiedAppKeys: List<String> = if (bridge.notifiedAppKeys.isNotEmpty() || bridge.notifications.isEmpty()) {
        bridge.notifiedAppKeys
    } else {
        computeNotifiedAppKeys(bridge.notifications, bridge.allApps)
    }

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
                val hasExclusions = excludedKeys.isNotEmpty()
                val limit = when {
                    useSourceSplit -> (maxOf(container.maxItems, 24) + excludedKeys.size + 12).coerceAtMost(60)
                    hasExclusions && container.maxItems > 0 -> (container.maxItems + excludedKeys.size + 8).coerceAtMost(48)
                    hasExclusions -> 40
                    container.sources.size == 1 && container.maxItems > 0 -> container.maxItems
                    container.maxItems > 0 -> (container.maxItems + 12).coerceAtMost(30)
                    else -> 24
                }
                val entries = state.topMostUsedEntries(
                    limit = limit,
                    availableAppKeys = appsByKey.keys,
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
                val nowMs = System.currentTimeMillis()
                for (folderId in container.sourceFolderIds) {
                    val folder = state.resolveFolder(
                        folderId = folderId,
                        availableAppKeys = appsByKey.keys,
                        nowMillis = nowMs,
                        notifiedAppKeys = notifiedAppKeys
                    ) ?: continue
                    val folderTiles = mutableListOf<QuickHubTileItem>()
                    folder.childFolderIds.forEach { childId ->
                        state.resolveFolder(
                            folderId = childId,
                            availableAppKeys = appsByKey.keys,
                            nowMillis = nowMs,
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
                                quickHubTileUsageScore(tile, state, nowMs)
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
                    nowMillis = System.currentTimeMillis()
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
            val nowMs = System.currentTimeMillis()
            result.sortedWith(
                compareByDescending<QuickHubTileItem> { tile ->
                    quickHubTileUsageScore(tile, state, nowMs)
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
    bridge: NotificationCardQuickHubBridge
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
            externalExcludedKeys = extExcluded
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
            externalExcludedKeys = extExcluded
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

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun NotificationCardQuickContainerCard(
    container: NotificationCardItemContainer,
    bridge: NotificationCardQuickHubBridge,
    cardCornerRadius: Dp,
    cardId: String = "",
    onLongPressCard: () -> Unit,
    preResolvedItems: List<QuickHubTileItem>? = null,
    stickyScrollPastTopPx: (() -> Float)? = null
) {
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    val items = preResolvedItems ?: remember(
        container,
        bridge.launcherState,
        bridge.allApps,
        bridge.notifications
    ) {
        resolveQuickHubItems(container, bridge)
    }
    if (items.isEmpty()) return

    val isLauncherStarted = LocalIsLauncherStarted.current
    var expanded by remember(container.id, container.autoCollapse, container.showHeader) {
        mutableStateOf(!(container.autoCollapse && container.showHeader))
    }
    LaunchedEffect(isLauncherStarted, container.autoCollapse, container.showHeader) {
        if (!isLauncherStarted && container.autoCollapse && container.showHeader) {
            expanded = false
        }
    }
    DisposableEffect(cardId, container.id, container.autoCollapse, container.showHeader) {
        val regKey = "$cardId:container:${container.id}"
        if (cardId.isNotEmpty() && container.autoCollapse && container.showHeader) {
            NotificationUiRuntimeStore.registerAutoCollapseController(
                key = regKey,
                isExpanded = { expanded },
                collapse = { expanded = false }
            )
        } else {
            NotificationUiRuntimeStore.unregisterAutoCollapseController(regKey)
        }
        onDispose {
            NotificationUiRuntimeStore.unregisterAutoCollapseController(regKey)
        }
    }
    val onTileActivated: () -> Unit = {
        if (container.autoCollapse && container.showHeader) {
            expanded = false
        }
    }
    val shape = RoundedCornerShape(cardCornerRadius)
    val onWallpaper = palette.isTransparentTheme || palette.cardSurface.alpha < 0.05f
    val iconShape = bridge.launcherState.settings.iconShape
    val state = bridge.launcherState

    val cardSurfaceMod = Modifier
        .wallpaperBlurBackdrop(shape = shape)
        .then(
            if (palette.isTransparentTheme) {
                Modifier.frostedGlassSurface(
                    palette = palette,
                    shape = shape,
                    surfaceColor = palette.cardSurfaceSubtle,
                    borderWidth = 0.75.dp,
                    elevatedSheen = false
                )
            } else {
                Modifier
                    .clip(shape)
                    .background(palette.cardSurfaceSubtle)
                    .border(0.75.dp, palette.borderSubtle, shape)
            }
        )
        .combinedClickable(onClick = {}, onLongClick = onLongPressCard)

    val renderHeader: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .combinedClickable(
                    onClick = { expanded = !expanded },
                    onLongClick = onLongPressCard
                )
                .padding(horizontal = 2.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${container.title} (${items.size})",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                painter = painterResource(if (expanded) R.drawable.ic_arrow_up else R.drawable.ic_arrow_down),
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = palette.textMuted,
                modifier = Modifier.size(16.dp)
            )
        }
    }

    val renderBody: @Composable () -> Unit = {
            if (container.style == NotificationCardContainerStyle.HORIZONTAL_ROW) {
                val iconSize = (42.dp * (state.settings.iconSizePercent / 100f)).coerceIn(28.dp, 54.dp)
                val tileWidth = (iconSize + 18.dp).coerceIn(52.dp, 74.dp)
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    lazyRowItems(items, key = { "${container.id}_${it.uniqueKey}" }) { tile ->
                        var tileBounds by remember(tile.uniqueKey) { mutableStateOf<Rect?>(null) }
                        Column(
                            modifier = Modifier
                                .width(tileWidth)
                                .onGloballyPositioned { tileBounds = it.boundsInRoot() }
                                .clip(RoundedCornerShape(12.dp))
                                .combinedClickable(
                                    onClick = {
                                        onTileActivated()
                                        triggerQuickHubTileClick(tile, tileBounds, bridge)
                                    },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        triggerQuickHubTileLongPress(tile, tileBounds, bridge)
                                    }
                                )
                                .padding(vertical = 2.dp, horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            QuickHubTileIcon(
                                tile = tile,
                                size = iconSize,
                                bridge = bridge,
                                iconShape = iconShape,
                                showBadges = true
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            GridTileLabel(tile.label, onWallpaper = onWallpaper)
                        }
                    }
                }
            } else if (container.style == NotificationCardContainerStyle.CHIPS) {
                val chipMetrics = remember(
                    container.chipSizePercent,
                    state.settings.compactChipSizePercent,
                    state.settings.compactChipCornerRadiusDp
                ) {
                    CompactChipConfig.metrics(
                        sizePercent = container.chipSizePercent ?: state.settings.compactChipSizePercent,
                        cornerRadiusDp = state.settings.compactChipCornerRadiusDp
                    )
                }
                val chipCols = CompactChipConfig.sanitizeColumns(container.chipColumns)
                val chipShape = RoundedCornerShape(chipMetrics.cornerRadiusDp.dp)
                val badgesByPackage = LocalNotificationBadgesByPackage.current
                val chipBg = palette.cardSurfaceElevated.copy(alpha = if (palette.isTransparentTheme) 0.78f else 0.95f)
                val chipLabelStyle = MaterialTheme.typography.labelMedium.copy(
                    fontSize = chipMetrics.textSizeSp.sp,
                    lineHeight = (chipMetrics.textSizeSp + 3f).sp
                )
                if (chipCols > CompactChipConfig.AUTO_COLUMNS) {
                    val chipRows = remember(items, chipCols) { items.chunked(chipCols) }
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(chipMetrics.chipSpacingDp.dp)
                    ) {
                        chipRows.forEach { rowTiles ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(chipMetrics.chipSpacingDp.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                rowTiles.forEach { tile ->
                                    QuickHubCompactChipItem(
                                        tile = tile,
                                        bridge = bridge,
                                        iconShape = iconShape,
                                        chipMetrics = chipMetrics,
                                        chipShape = chipShape,
                                        chipBg = chipBg,
                                        chipLabelStyle = chipLabelStyle,
                                        badgesByPackage = badgesByPackage,
                                        fillLabelWeight = true,
                                        onAfterClick = onTileActivated,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(chipCols - rowTiles.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                } else {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(chipMetrics.chipSpacingDp.dp),
                        verticalArrangement = Arrangement.spacedBy(chipMetrics.chipSpacingDp.dp)
                    ) {
                        items.forEach { tile ->
                            QuickHubCompactChipItem(
                                tile = tile,
                                bridge = bridge,
                                iconShape = iconShape,
                                chipMetrics = chipMetrics,
                                chipShape = chipShape,
                                chipBg = chipBg,
                                chipLabelStyle = chipLabelStyle,
                                badgesByPackage = badgesByPackage,
                                fillLabelWeight = false,
                                onAfterClick = onTileActivated
                            )
                        }
                    }
                }
            } else {
                val cols = container.columns.coerceIn(
                    NotificationCardContainerConfig.MIN_COLUMNS,
                    NotificationCardContainerConfig.MAX_COLUMNS
                )
                val rows = remember(items, cols) { items.chunked(cols) }
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val hGap = 4.dp
                    val colW = ((maxWidth - hGap * (cols - 1)) / cols).coerceAtLeast(36.dp)
                    val baseIcon = if (cols >= 6) 36.dp else if (cols == 5) 42.dp else 46.dp
                    val iconSize = (baseIcon * (state.settings.iconSizePercent / 100f))
                        .coerceIn(26.dp, (colW - 6.dp).coerceAtLeast(26.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        rows.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(hGap)
                            ) {
                                rowItems.forEach { tile ->
                                    var tileBounds by remember(tile.uniqueKey) { mutableStateOf<Rect?>(null) }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .onGloballyPositioned { tileBounds = it.boundsInRoot() }
                                            .clip(RoundedCornerShape(12.dp))
                                            .combinedClickable(
                                                onClick = {
                                                    onTileActivated()
                                                    triggerQuickHubTileClick(tile, tileBounds, bridge)
                                                },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    triggerQuickHubTileLongPress(tile, tileBounds, bridge)
                                                }
                                            )
                                            .padding(vertical = 2.dp, horizontal = 2.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        QuickHubTileIcon(
                                            tile = tile,
                                            size = iconSize,
                                            bridge = bridge,
                                            iconShape = iconShape,
                                            showBadges = true
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        GridTileLabel(tile.label, onWallpaper = onWallpaper)
                                    }
                                }
                                repeat(cols - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
    }

    if (container.showHeader && expanded && stickyScrollPastTopPx != null) {
        StickyHeaderCard(
            stickyEnabled = true,
            scrollPastTopPx = stickyScrollPastTopPx,
            surfaceModifier = cardSurfaceMod,
            horizontalPadding = 8.dp,
            verticalPadding = 6.dp,
            headerGap = 6.dp,
            topBorderColor = palette.borderSubtle,
            header = renderHeader,
            body = { renderBody() }
        )
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(cardSurfaceMod)
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            if (container.showHeader) {
                renderHeader()
                if (expanded) {
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
            if (expanded || !container.showHeader) {
                renderBody()
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickHubCompactChipItem(
    tile: QuickHubTileItem,
    bridge: NotificationCardQuickHubBridge,
    iconShape: IconShapeOption,
    chipMetrics: CompactChipMetrics,
    chipShape: RoundedCornerShape,
    chipBg: Color,
    chipLabelStyle: TextStyle,
    badgesByPackage: Map<String, NotificationBadgeInfo>,
    fillLabelWeight: Boolean,
    onAfterClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    val badgeAppearance = LocalIconBadgeAppearance.current
    var tileBounds by remember(tile.uniqueKey) { mutableStateOf<Rect?>(null) }
    val tileBadge = quickHubChipBadgeInfo(tile, bridge.launcherState, bridge.appsByKey, badgesByPackage)
    val isTilePinned = when (tile) {
        is QuickHubTileItem.AppTile -> tile.isPinned
        is QuickHubTileItem.ShortcutTile -> tile.isPinned
        else -> false
    }
    val isTileLinked = (tile as? QuickHubTileItem.FolderTile)?.isLinked == true
    val shortcutTile = tile as? QuickHubTileItem.ShortcutTile
    val hasShortcutOwner = shortcutTile != null && !LauncherBuiltinShortcuts.isBuiltin(shortcutTile.shortcut)
    val shortcutOwnerIcon = if (hasShortcutOwner) {
        shortcutTile?.let { bridge.appIconByPackage[it.shortcut.packageName] }
    } else {
        null
    }
    Row(
        modifier = modifier
            .onGloballyPositioned { tileBounds = it.boundsInRoot() }
            .clip(chipShape)
            .background(chipBg)
            .border(0.75.dp, palette.borderSubtle, chipShape)
            .combinedClickable(
                onClick = {
                    onAfterClick()
                    triggerQuickHubTileClick(tile, tileBounds, bridge)
                },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    triggerQuickHubTileLongPress(tile, tileBounds, bridge)
                }
            )
            .padding(
                start = chipMetrics.hPadStartDp.dp,
                end = chipMetrics.hPadEndDp.dp,
                top = chipMetrics.vPadDp.dp,
                bottom = chipMetrics.vPadDp.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(
            LocalNotificationBadgesByPackage provides emptyMap(),
            LocalIconBadgeAppearance provides badgeAppearance.copy(suppressIconOverlayBadges = true)
        ) {
            QuickHubTileIcon(
                tile = tile,
                size = chipMetrics.iconSizeDp.dp,
                bridge = bridge,
                iconShape = iconShape,
                showBadges = false
            )
        }
        Spacer(modifier = Modifier.width(chipMetrics.iconLabelGapDp.dp))
        Text(
            text = tile.label,
            style = chipLabelStyle,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = fillLabelWeight)
        )
        CompactChipTrailingBadges(
            chipScale = chipMetrics.sizePercent / 100f,
            isPinned = isTilePinned,
            notificationBadge = tileBadge,
            isLinked = isTileLinked,
            showShortcutOwner = hasShortcutOwner,
            shortcutOwnerIcon = shortcutOwnerIcon
        )
    }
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

@Composable
internal fun QuickHubTileIcon(
    tile: QuickHubTileItem,
    size: Dp,
    bridge: NotificationCardQuickHubBridge,
    iconShape: IconShapeOption,
    showBadges: Boolean
) {
    when (tile) {
        is QuickHubTileItem.AppTile -> AppIconImage(
            app = tile.app,
            size = size,
            iconShape = iconShape,
            showNotificationBadge = showBadges,
            isPinnedBadge = showBadges && tile.isPinned
        )
        is QuickHubTileItem.ShortcutTile -> PinnedShortcutIcon(
            shortcut = tile.shortcut,
            icon = bridge.shortcutIcons[tile.shortcut.id],
            parentAppIcon = bridge.appIconByPackage[tile.shortcut.packageName],
            size = size,
            iconShape = iconShape,
            isPinnedBadge = showBadges && tile.isPinned
        )
        is QuickHubTileItem.ContactTile -> ContactAvatarIcon(
            displayName = tile.contact.displayName,
            photo = bridge.cachedContactPhotos[tile.contact.lookupKey],
            size = size,
            iconShape = iconShape,
            showBadge = showBadges
        )
        is QuickHubTileItem.FolderTile -> FolderPreviewIcon(
            folder = tile.folder,
            appsByKey = bridge.appsByKey,
            isLinked = tile.isLinked,
            size = size,
            iconShape = iconShape,
            pinnedShortcuts = bridge.launcherState.pinnedShortcuts,
            shortcutIcons = bridge.shortcutIcons,
            cachedContacts = bridge.launcherState.cachedContacts,
            cachedContactPhotos = bridge.cachedContactPhotos,
            showNotificationBadge = showBadges
        )
    }
}

private fun quickHubChipBadgeInfo(
    tile: QuickHubTileItem,
    state: LauncherState,
    appsByKey: Map<String, AppInfo>,
    badgesByPackage: Map<String, NotificationBadgeInfo>
): NotificationBadgeInfo? = when (tile) {
    is QuickHubTileItem.AppTile -> badgesByPackage[tile.app.packageName]
    is QuickHubTileItem.ShortcutTile -> {
        if (LauncherBuiltinShortcuts.isAllNotifications(tile.shortcut)) {
            var total = 0
            var anyUnseen = false
            badgesByPackage.values.forEach { info ->
                total += info.count
                if (info.hasUnseen) anyUnseen = true
            }
            if (total > 0) NotificationBadgeInfo(total, anyUnseen) else null
        } else {
            null
        }
    }
    is QuickHubTileItem.FolderTile -> {
        val allAppKeys = if (SmartFolders.isSmartFolder(tile.folder.id)) {
            tile.folder.appKeys
        } else {
            state.collectFolderAppKeysRecursive(tile.folder.id)
        }
        var total = 0
        var anyUnseen = false
        val seenPkgs = HashSet<String>()
        allAppKeys.forEach { ak ->
            val pkg = appsByKey[ak]?.packageName ?: return@forEach
            if (seenPkgs.add(pkg)) {
                badgesByPackage[pkg]?.let { info ->
                    total += info.count
                    if (info.hasUnseen) anyUnseen = true
                }
            }
        }
        if (total > 0) NotificationBadgeInfo(total, anyUnseen) else null
    }
    else -> null
}

internal fun triggerQuickHubTileClick(
    tile: QuickHubTileItem,
    bounds: Rect?,
    bridge: NotificationCardQuickHubBridge
) {
    when (tile) {
        is QuickHubTileItem.AppTile -> bridge.onLaunchApp(tile.app)
        is QuickHubTileItem.ShortcutTile -> bridge.onLaunchShortcut(tile.shortcut)
        is QuickHubTileItem.ContactTile -> bridge.onOpenContact(tile.contact)
        is QuickHubTileItem.FolderTile -> bridge.onOpenFolder(tile.folder, bounds)
    }
}

internal fun triggerQuickHubTileLongPress(
    tile: QuickHubTileItem,
    bounds: Rect?,
    bridge: NotificationCardQuickHubBridge
) {
    when (tile) {
        is QuickHubTileItem.AppTile -> bridge.onLongPressApp(tile.app, bounds)
        is QuickHubTileItem.ShortcutTile -> bridge.onLongPressShortcut(tile.shortcut, bounds)
        is QuickHubTileItem.ContactTile -> bridge.onLongPressContact(tile.contact, bounds)
        is QuickHubTileItem.FolderTile -> bridge.onLongPressFolder(tile.folder, bounds)
    }
}

private class FloatingSearchCoordsHolder {
    var coords: LayoutCoordinates? = null
    var lastRect: Rect? = null
}

private enum class FloatingSearchActiveGestureMode {
    NONE,
    AZ_PAD,
    SCRUB_ACTIONS,
    HANDLED
}

/**
 * Floating Search button inside Smart Hub:
 * - Configurable Tap, Long Press, Swipe Up, and Slide Left/Right gestures
 * - Slide Left/Right (when set to Expand Actions) expands Sort / Filter / 3-Dot Menu in user-defined order
 *   and allows scrubbing continuously across those buttons before lifting the finger to open a menu directly
 * - Drag up (default) opens the unclipped floating A–Z pad
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun NotificationCardFloatingSearchCluster(
    bridge: NotificationCardQuickHubBridge,
    position: NotificationCardSearchPosition,
    onWidgetOptionsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val swipeUpTriggerPx = with(density) { 14.dp.toPx() }
    val slideTriggerPx = with(density) { 12.dp.toPx() }
    val azPadGapSlopPx = with(density) { 8.dp.toPx() }
    val scrubVerticalSlopPx = with(density) { 18.dp.toPx() }
    val scrubHorizSlopPx = with(density) { 4.dp.toPx() }
    val buttonCoordsHolder = remember { FloatingSearchCoordsHolder() }
    val azBoundsHolder = remember { DrawerAzPadBoundsHolder() }
    val extraButtonRects = remember { HashMap<FloatingSearchExtraButton, Rect>() }

    var showExtraButtons by remember { mutableStateOf(false) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var filterMenuExpanded by remember { mutableStateOf(false) }
    var overflowMenuExpanded by remember { mutableStateOf(false) }
    var hoveredExtraButton by remember { mutableStateOf<FloatingSearchExtraButton?>(null) }
    var isAzPadActive by remember { mutableStateOf(false) }

    val settings = bridge.launcherState.settings
    val buttonOrder = remember(settings.floatingSearchButtonOrder) {
        FloatingSearchExtraButton.sanitizeOrder(settings.floatingSearchButtonOrder)
    }

    val latestBridge by rememberUpdatedState(bridge)
    val latestAzRows by rememberUpdatedState(bridge.azPadRows)
    val latestTapAction by rememberUpdatedState(settings.floatingSearchTapAction)
    val latestLongPressAction by rememberUpdatedState(settings.floatingSearchLongPressAction)
    val latestSwipeUpAction by rememberUpdatedState(settings.floatingSearchSwipeUpAction)
    val latestSlideAction by rememberUpdatedState(settings.floatingSearchSlideAction)
    val latestButtonOrder by rememberUpdatedState(buttonOrder)

    fun collapseSearchCluster() {
        showExtraButtons = false
        sortMenuExpanded = false
        filterMenuExpanded = false
        overflowMenuExpanded = false
        hoveredExtraButton = null
    }

    fun collapseExtrasIfNoMenuOpen() {
        if (!sortMenuExpanded && !filterMenuExpanded && !overflowMenuExpanded) {
            showExtraButtons = false
        }
    }

    LaunchedEffect(showExtraButtons) {
        if (!showExtraButtons) {
            extraButtonRects.clear()
        }
    }

    val isLauncherStarted = LocalIsLauncherStarted.current
    LaunchedEffect(isLauncherStarted) {
        if (!isLauncherStarted) {
            collapseSearchCluster()
        }
    }

    BackHandler(enabled = showExtraButtons || sortMenuExpanded || filterMenuExpanded || overflowMenuExpanded) {
        collapseSearchCluster()
    }

    @Composable
    fun SearchCircleButton() {
        val highlighted = isAzPadActive || showExtraButtons
        val iconShape = LocalLauncherIconShape.current
        val searchBtnShape = remember(iconShape) { iconComposeShape(iconShape) }
        Surface(
            shape = searchBtnShape,
            color = Color.Transparent,
            shadowElevation = 8.dp
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .wallpaperBlurBackdrop(
                        shape = searchBtnShape,
                        enabled = !showExtraButtons,
                        ignoreParentBlur = true
                    )
                    .frostedGlassSurface(
                        palette = palette,
                        shape = searchBtnShape,
                        surfaceColor = if (highlighted) palette.primaryContainer else palette.dialogSurface,
                        borderWidth = if (highlighted) 1.5.dp else 1.dp,
                        elevatedSheen = true
                    )
                    .onGloballyPositioned { coords ->
                        buttonCoordsHolder.coords = coords
                        buttonCoordsHolder.lastRect = coords.boundsInRoot()
                    }
                    .pointerInput(swipeUpTriggerPx, slideTriggerPx, azPadGapSlopPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            val startPos = down.position
                            val startTime = SystemClock.uptimeMillis()
                            val longPressMs = 280L
                            var mode = FloatingSearchActiveGestureMode.NONE
                            var pointerDown = true
                            var hoveredLetter: String? = null
                            var hasEnteredPad = false

                            fun currentButtonRect(): Rect? {
                                val c = buttonCoordsHolder.coords
                                return if (c != null && c.isAttached) c.boundsInRoot() else buttonCoordsHolder.lastRect
                            }

                            fun startAzPadMode(): Boolean {
                                if (latestAzRows.isEmpty()) return false
                                mode = FloatingSearchActiveGestureMode.AZ_PAD
                                isAzPadActive = true
                                showExtraButtons = false
                                sortMenuExpanded = false
                                filterMenuExpanded = false
                                overflowMenuExpanded = false
                                hoveredExtraButton = null
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                val btnRect = currentButtonRect()
                                latestBridge.onUpdateAzPadOverlay(
                                    ActiveAzPadOverlayState(
                                        rows = latestAzRows,
                                        hoveredLabel = null,
                                        activeAzLetter = null,
                                        anchorButtonRect = btnRect,
                                        boundsHolder = azBoundsHolder
                                    )
                                )
                                return true
                            }

                            fun executeDiscrete(action: FloatingSearchGestureAction) {
                                when (action) {
                                    FloatingSearchGestureAction.OFF -> Unit
                                    FloatingSearchGestureAction.OPEN_SEARCH -> {
                                        showExtraButtons = false
                                        latestBridge.onOpenDrawerSearch()
                                    }
                                    FloatingSearchGestureAction.OPEN_DRAWER -> {
                                        showExtraButtons = false
                                        latestBridge.onOpenDrawer()
                                    }
                                    FloatingSearchGestureAction.EXPAND_ACTIONS -> {
                                        showExtraButtons = !showExtraButtons
                                        if (!showExtraButtons) {
                                            sortMenuExpanded = false
                                            filterMenuExpanded = false
                                            overflowMenuExpanded = false
                                        }
                                    }
                                    FloatingSearchGestureAction.OPEN_AZ_PAD -> {
                                        startAzPadMode()
                                    }
                                    FloatingSearchGestureAction.LOCK_SCREEN -> {
                                        showExtraButtons = false
                                        latestBridge.onLockScreen()
                                    }
                                }
                            }

                            fun startGestureAction(
                                action: FloatingSearchGestureAction,
                                allowScrubOnExpand: Boolean
                            ) {
                                when (action) {
                                    FloatingSearchGestureAction.OFF -> Unit
                                    FloatingSearchGestureAction.OPEN_AZ_PAD -> {
                                        if (!startAzPadMode()) {
                                            mode = FloatingSearchActiveGestureMode.HANDLED
                                        }
                                    }
                                    FloatingSearchGestureAction.EXPAND_ACTIONS -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        if (allowScrubOnExpand) {
                                            showExtraButtons = true
                                            sortMenuExpanded = false
                                            filterMenuExpanded = false
                                            overflowMenuExpanded = false
                                            hoveredExtraButton = null
                                            mode = FloatingSearchActiveGestureMode.SCRUB_ACTIONS
                                        } else {
                                            showExtraButtons = !showExtraButtons
                                            if (!showExtraButtons) {
                                                sortMenuExpanded = false
                                                filterMenuExpanded = false
                                                overflowMenuExpanded = false
                                            }
                                            mode = FloatingSearchActiveGestureMode.HANDLED
                                        }
                                    }
                                    FloatingSearchGestureAction.OPEN_SEARCH -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        showExtraButtons = false
                                        latestBridge.onOpenDrawerSearch()
                                        mode = FloatingSearchActiveGestureMode.HANDLED
                                    }
                                    FloatingSearchGestureAction.OPEN_DRAWER -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        showExtraButtons = false
                                        latestBridge.onOpenDrawer()
                                        mode = FloatingSearchActiveGestureMode.HANDLED
                                    }
                                    FloatingSearchGestureAction.LOCK_SCREEN -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        showExtraButtons = false
                                        latestBridge.onLockScreen()
                                        mode = FloatingSearchActiveGestureMode.HANDLED
                                    }
                                }
                            }

                            fun hitTestExtraButton(rootPos: Offset): FloatingSearchExtraButton? {
                                for (btn in latestButtonOrder) {
                                    val rect = extraButtonRects[btn] ?: continue
                                    if (
                                        rootPos.x >= rect.left - scrubHorizSlopPx &&
                                        rootPos.x <= rect.right + scrubHorizSlopPx &&
                                        rootPos.y >= rect.top - scrubVerticalSlopPx &&
                                        rootPos.y <= rect.bottom + scrubVerticalSlopPx
                                    ) {
                                        return btn
                                    }
                                }
                                return null
                            }

                            try {
                                while (pointerDown && mode == FloatingSearchActiveGestureMode.NONE) {
                                    val lpAction = latestLongPressAction
                                    val event = if (lpAction != FloatingSearchGestureAction.OFF) {
                                        val elapsed = SystemClock.uptimeMillis() - startTime
                                        val remaining = (longPressMs - elapsed).coerceAtLeast(1L)
                                        withTimeoutOrNull(remaining) { awaitPointerEvent() }
                                    } else {
                                        awaitPointerEvent()
                                    }
                                    if (event == null) {
                                        startGestureAction(
                                            action = lpAction,
                                            allowScrubOnExpand = !showExtraButtons
                                        )
                                        break
                                    }
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null || !change.pressed) {
                                        change?.consume()
                                        pointerDown = false
                                        break
                                    }
                                    val dx = change.position.x - startPos.x
                                    val dyUp = startPos.y - change.position.y
                                    val absDx = kotlin.math.abs(dx)
                                    val absDy = kotlin.math.abs(dyUp)

                                    if (
                                        latestSwipeUpAction != FloatingSearchGestureAction.OFF &&
                                        dyUp >= swipeUpTriggerPx &&
                                        dyUp > absDx * 1.15f
                                    ) {
                                        change.consume()
                                        startGestureAction(
                                            action = latestSwipeUpAction,
                                            allowScrubOnExpand = true
                                        )
                                        break
                                    }

                                    if (
                                        latestSlideAction != FloatingSearchGestureAction.OFF &&
                                        absDx >= slideTriggerPx &&
                                        absDx >= absDy
                                    ) {
                                        change.consume()
                                        startGestureAction(
                                            action = latestSlideAction,
                                            allowScrubOnExpand = true
                                        )
                                        break
                                    }
                                }

                                if (mode == FloatingSearchActiveGestureMode.NONE) {
                                    val tapAction = latestTapAction
                                    if (showExtraButtons && (tapAction == FloatingSearchGestureAction.OFF || tapAction == FloatingSearchGestureAction.EXPAND_ACTIONS)) {
                                        showExtraButtons = false
                                        sortMenuExpanded = false
                                        filterMenuExpanded = false
                                        overflowMenuExpanded = false
                                    } else {
                                        executeDiscrete(tapAction)
                                    }
                                    return@awaitEachGesture
                                }

                                while (pointerDown) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null || !change.pressed) {
                                        change?.consume()
                                        pointerDown = false
                                        break
                                    }
                                    change.consume()
                                    val coords = buttonCoordsHolder.coords
                                    if (coords == null || !coords.isAttached) continue
                                    val rootPos = coords.localToRoot(change.position)

                                    when (mode) {
                                        FloatingSearchActiveGestureMode.AZ_PAD -> {
                                            val btnRect = currentButtonRect()
                                            when (val hit = azBoundsHolder.hitTest(rootPos, latestAzRows, azPadGapSlopPx)) {
                                                AzPadHitResult.NotLaidOut -> Unit
                                                is AzPadHitResult.Cell -> {
                                                    hasEnteredPad = true
                                                    if (hit.cell.hasMatches && hoveredLetter != hit.cell.label) {
                                                        hoveredLetter = hit.cell.label
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        latestBridge.onUpdateAzPadOverlay(
                                                            ActiveAzPadOverlayState(
                                                                rows = latestAzRows,
                                                                hoveredLabel = hoveredLetter,
                                                                activeAzLetter = hoveredLetter,
                                                                anchorButtonRect = btnRect,
                                                                boundsHolder = azBoundsHolder
                                                            )
                                                        )
                                                    }
                                                }
                                                AzPadHitResult.InsideEmpty -> {
                                                    hasEnteredPad = true
                                                }
                                                AzPadHitResult.OutsidePad -> {
                                                    val padRect = azBoundsHolder.padRect
                                                    val swipedAway = padRect != null && (
                                                        rootPos.x < padRect.left ||
                                                            rootPos.x > padRect.right ||
                                                            rootPos.y < padRect.top ||
                                                            (btnRect != null && rootPos.y > btnRect.bottom)
                                                        )
                                                    if ((hasEnteredPad || swipedAway) && hoveredLetter != AZ_PAD_ALL_SENTINEL) {
                                                        hoveredLetter = AZ_PAD_ALL_SENTINEL
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        latestBridge.onUpdateAzPadOverlay(
                                                            ActiveAzPadOverlayState(
                                                                rows = latestAzRows,
                                                                hoveredLabel = AZ_PAD_ALL_SENTINEL,
                                                                activeAzLetter = null,
                                                                anchorButtonRect = btnRect,
                                                                boundsHolder = azBoundsHolder
                                                            )
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        FloatingSearchActiveGestureMode.SCRUB_ACTIONS -> {
                                            val hitBtn = hitTestExtraButton(rootPos)
                                            if (hitBtn != hoveredExtraButton) {
                                                hoveredExtraButton = hitBtn
                                                if (hitBtn != null) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            }
                                        }
                                        else -> Unit
                                    }
                                }

                                when (mode) {
                                    FloatingSearchActiveGestureMode.AZ_PAD -> {
                                        val chosen = hoveredLetter?.takeIf { it != AZ_PAD_ALL_SENTINEL }
                                        if (chosen != null) {
                                            latestBridge.onOpenDrawerWithAzLetter(chosen)
                                        }
                                    }
                                    FloatingSearchActiveGestureMode.SCRUB_ACTIONS -> {
                                        when (hoveredExtraButton) {
                                            FloatingSearchExtraButton.SORT -> {
                                                sortMenuExpanded = true
                                                filterMenuExpanded = false
                                                overflowMenuExpanded = false
                                            }
                                            FloatingSearchExtraButton.FILTER -> {
                                                filterMenuExpanded = true
                                                sortMenuExpanded = false
                                                overflowMenuExpanded = false
                                            }
                                            FloatingSearchExtraButton.MENU -> {
                                                overflowMenuExpanded = true
                                                sortMenuExpanded = false
                                                filterMenuExpanded = false
                                            }
                                            null -> Unit
                                        }
                                    }
                                    else -> Unit
                                }
                            } finally {
                                hoveredExtraButton = null
                                if (mode == FloatingSearchActiveGestureMode.AZ_PAD) {
                                    isAzPadActive = false
                                    latestBridge.onUpdateAzPadOverlay(null)
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_search),
                    contentDescription = "Floating Search (configurable tap, hold, swipe up & slide gestures)",
                    tint = if (highlighted) palette.onPrimaryContainer else palette.textPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }

    @Composable
    fun ExtraThreeButtons() {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            buttonOrder.forEach { btn ->
                val isBtnHovered = hoveredExtraButton == btn
                val trackModifier = Modifier.onGloballyPositioned { coords ->
                    extraButtonRects[btn] = coords.boundsInRoot()
                }
                when (btn) {
                    FloatingSearchExtraButton.SORT -> {
                        DrawerSortButton(
                            sortMode = bridge.launcherState.settings.drawerSortMode,
                            isAtTop = false,
                            expandedOverride = sortMenuExpanded,
                            onExpandedChange = { open ->
                                sortMenuExpanded = open
                                if (!open) collapseExtrasIfNoMenuOpen()
                            },
                            highlighted = isBtnHovered,
                            onSelectSortMode = { mode ->
                                sortMenuExpanded = false
                                showExtraButtons = false
                                bridge.onSelectSortModeAndOpenDrawer(mode)
                            },
                            modifier = trackModifier
                        )
                    }
                    FloatingSearchExtraButton.FILTER -> {
                        DrawerFilterButton(
                            filterMode = DrawerFilterMode.ALL,
                            foldersCount = bridge.foldersCount,
                            addedItemsCount = bridge.addedItemsCount,
                            hiddenItemsCount = bridge.hiddenItemsCount,
                            isAtTop = false,
                            expandedOverride = filterMenuExpanded,
                            onExpandedChange = { open ->
                                filterMenuExpanded = open
                                if (!open) collapseExtrasIfNoMenuOpen()
                            },
                            highlighted = isBtnHovered,
                            onSelectFilterMode = { mode ->
                                filterMenuExpanded = false
                                showExtraButtons = false
                                bridge.onSelectFilterModeAndOpenDrawer(mode)
                            },
                            modifier = trackModifier
                        )
                    }
                    FloatingSearchExtraButton.MENU -> {
                        DrawerOverflowMenuButton(
                            overflowMenuExpanded = overflowMenuExpanded,
                            onOverflowExpandedChange = { open ->
                                overflowMenuExpanded = open
                                if (!open) collapseExtrasIfNoMenuOpen()
                            },
                            onCreateDrawerFolder = {
                                overflowMenuExpanded = false
                                showExtraButtons = false
                                bridge.onCreateDrawerFolder()
                            },
                            isEditLocked = bridge.launcherState.settings.lockLayoutEditing,
                            hasReorderablePinnedItems = bridge.hasReorderablePinnedItems,
                            onReorderPinnedItems = {
                                overflowMenuExpanded = false
                                showExtraButtons = false
                                bridge.onReorderPinnedItems()
                            },
                            onAddDrawerShortcut = {
                                overflowMenuExpanded = false
                                showExtraButtons = false
                                bridge.onAddDrawerShortcut()
                            },
                            onAddDrawerContact = {
                                overflowMenuExpanded = false
                                showExtraButtons = false
                                bridge.onAddDrawerContact()
                            },
                            onCreateContact = {
                                overflowMenuExpanded = false
                                showExtraButtons = false
                                bridge.onCreateContact()
                            },
                            onOpenSettings = {
                                overflowMenuExpanded = false
                                showExtraButtons = false
                                bridge.onOpenSettings()
                            },
                            onBackupLayout = {
                                overflowMenuExpanded = false
                                showExtraButtons = false
                                bridge.onBackupLayout()
                            },
                            onRestoreLayout = {
                                overflowMenuExpanded = false
                                showExtraButtons = false
                                bridge.onRestoreLayout()
                            },
                            onWidgetOptionsClick = {
                                overflowMenuExpanded = false
                                showExtraButtons = false
                                onWidgetOptionsClick()
                            },
                            isAtTop = false,
                            highlighted = isBtnHovered,
                            modifier = trackModifier
                        )
                    }
                }
            }
        }
    }

    val cornerRadiusDp = LocalLauncherCornerRadiusDp.current
    val capsuleShape = if (cornerRadiusDp >= 22) {
        RoundedCornerShape(999.dp)
    } else {
        RoundedCornerShape((cornerRadiusDp * 1.1f).roundToInt().coerceIn(0, 26).dp)
    }
    val clusterEnter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) +
        scaleIn(MaterialTheme.motionScheme.fastSpatialSpec(), initialScale = 0.84f)
    val clusterExit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
        scaleOut(MaterialTheme.motionScheme.fastSpatialSpec(), targetScale = 0.84f)
    Row(
        modifier = modifier
            .then(
                if (showExtraButtons) {
                    Modifier
                        .wallpaperBlurBackdrop(
                            shape = capsuleShape,
                            enabled = true,
                            ignoreParentBlur = true
                        )
                        .frostedGlassSurface(
                            palette = palette,
                            shape = capsuleShape,
                            surfaceColor = palette.dialogSurface.copy(alpha = 0.94f),
                            borderWidth = 1.dp,
                            elevatedSheen = true
                        )
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                } else {
                    Modifier
                }
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (position == NotificationCardSearchPosition.BOTTOM_RIGHT) {
            AnimatedVisibility(
                visible = showExtraButtons,
                enter = clusterEnter,
                exit = clusterExit
            ) {
                ExtraThreeButtons()
            }
            SearchCircleButton()
        } else {
            SearchCircleButton()
            AnimatedVisibility(
                visible = showExtraButtons,
                enter = clusterEnter,
                exit = clusterExit
            ) {
                ExtraThreeButtons()
            }
        }
    }
}
