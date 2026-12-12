package com.anu.launcher.ui.components

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.AppSearchMatcher
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.lazy.items as lazyRowItems
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.DrawerPinnedItemKeys
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.MostUsedEntry
import com.anu.launcher.model.NotificationCardContainerConfig
import com.anu.launcher.model.NotificationCardContainerSource
import com.anu.launcher.model.NotificationCardContainerStyle
import com.anu.launcher.model.NotificationCardItemContainer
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
import com.anu.launcher.ui.theme.frostedGlassSurface
import java.util.UUID

class NotificationCardQuickHubBridge(
    val launcherState: LauncherState = LauncherState(),
    val allApps: List<AppInfo> = emptyList(),
    val appsByKey: Map<String, AppInfo> = emptyMap(),
    val appIconByPackage: Map<String, ImageBitmap?> = emptyMap(),
    val shortcutIcons: Map<String, ImageBitmap?> = emptyMap(),
    val cachedContactPhotos: Map<String, ImageBitmap?> = emptyMap(),
    val notifications: List<ActiveNotificationItem> = emptyList(),
    val searchPosition: NotificationCardSearchPosition = NotificationCardSearchPosition.OFF,
    val containers: List<NotificationCardItemContainer> = emptyList(),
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
    val onOpenDrawerSearch: () -> Unit = {},
    val onOpenDrawerWithAzLetter: (String) -> Unit = {},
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
    val onManageContainers: () -> Unit = {}
)

val LocalNotificationCardQuickHubBridge = compositionLocalOf { NotificationCardQuickHubBridge() }

internal sealed interface QuickHubTileItem {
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
    bridge: NotificationCardQuickHubBridge
): List<QuickHubTileItem> {
    val state = bridge.launcherState
    val appsByKey = bridge.appsByKey
    val seen = HashSet<String>()
    val result = mutableListOf<QuickHubTileItem>()

    fun tryAdd(tile: QuickHubTileItem): Boolean {
        if (!seen.add(tile.uniqueKey)) return false
        result.add(tile)
        return container.maxItems > 0 && result.size >= container.maxItems
    }

    val notifiedAppKeys: List<String> by lazy {
        if (bridge.notifications.isEmpty()) emptyList()
        else {
            val latestByPkg = HashMap<String, Long>()
            bridge.notifications.forEach { n ->
                val prev = latestByPkg[n.packageName] ?: 0L
                if (n.postTime > prev) latestByPkg[n.packageName] = n.postTime
            }
            bridge.allApps
                .filter { it.packageName in latestByPkg }
                .distinctBy { it.packageName }
                .sortedWith(
                    compareByDescending<AppInfo> { latestByPkg[it.packageName] ?: 0L }
                        .thenBy { it.label.lowercase() }
                )
                .map { it.key }
        }
    }

    for (source in container.sources) {
        if (container.maxItems > 0 && result.size >= container.maxItems) break
        when (source) {
            NotificationCardContainerSource.PINNED -> {
                for (token in state.orderedPinnedDrawerItemTokens()) {
                    val ak = DrawerPinnedItemKeys.appKeyFrom(token)
                    val sid = DrawerPinnedItemKeys.shortcutIdFrom(token)
                    val hitLimit = when {
                        ak != null -> appsByKey[ak]?.let { tryAdd(QuickHubTileItem.AppTile(it, isPinned = true)) } ?: false
                        sid != null -> state.pinnedShortcuts[sid]?.let { tryAdd(QuickHubTileItem.ShortcutTile(it, isPinned = true)) } ?: false
                        else -> false
                    }
                    if (hitLimit) break
                }
            }

            NotificationCardContainerSource.MOST_USED -> {
                val limit = if (container.maxItems > 0) container.maxItems + 12 else 24
                val entries = state.topMostUsedEntries(
                    limit = limit,
                    availableAppKeys = appsByKey.keys
                )
                for (entry in entries) {
                    val hitLimit = when (entry) {
                        is MostUsedEntry.App -> appsByKey[entry.appKey]?.let {
                            tryAdd(QuickHubTileItem.AppTile(it, isPinned = state.isAppPinnedInDrawer(it.key)))
                        } ?: false
                        is MostUsedEntry.Shortcut -> state.pinnedShortcuts[entry.shortcutId]?.let {
                            tryAdd(QuickHubTileItem.ShortcutTile(it, isPinned = state.isShortcutPinnedInDrawer(it.id)))
                        } ?: false
                        is MostUsedEntry.Contact -> tryAdd(QuickHubTileItem.ContactTile(entry.contact))
                    }
                    if (hitLimit) break
                }
            }

            NotificationCardContainerSource.RECENT_SEARCHES -> {
                for (recent in state.recentSearchItems) {
                    val hitLimit = when (recent) {
                        is RecentSearchItem.App -> appsByKey[recent.appKey]?.let {
                            tryAdd(QuickHubTileItem.AppTile(it, isPinned = state.isAppPinnedInDrawer(it.key)))
                        } ?: false
                        is RecentSearchItem.Shortcut -> state.pinnedShortcuts[recent.shortcutId]?.let {
                            tryAdd(QuickHubTileItem.ShortcutTile(it, isPinned = state.isShortcutPinnedInDrawer(it.id)))
                        } ?: false
                        is RecentSearchItem.Contact -> state.cachedContacts[recent.lookupKey]?.let {
                            tryAdd(QuickHubTileItem.ContactTile(it))
                        } ?: false
                        is RecentSearchItem.Folder -> state.resolveFolder(
                            folderId = recent.folderId,
                            availableAppKeys = appsByKey.keys,
                            notifiedAppKeys = notifiedAppKeys
                        )?.let { folder ->
                            tryAdd(QuickHubTileItem.FolderTile(folder, isLinked = state.isFolderLinked(folder.id)))
                        } ?: false
                    }
                    if (hitLimit) break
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
                    state.drawerFolderIds.forEach { fid ->
                        if (!state.isFolderHiddenInDrawer(fid)) {
                            state.folders[fid]?.let { add(it) }
                        }
                    }
                }
                for (folder in folderList) {
                    if (tryAdd(QuickHubTileItem.FolderTile(folder, isLinked = state.isFolderLinked(folder.id)))) break
                }
            }

            NotificationCardContainerSource.NOTIFICATIONS -> {
                for (appKey in notifiedAppKeys) {
                    val app = appsByKey[appKey] ?: continue
                    if (tryAdd(QuickHubTileItem.AppTile(app, isPinned = state.isAppPinnedInDrawer(app.key)))) break
                }
            }

            NotificationCardContainerSource.MANUAL -> {
                for (token in container.manualItemTokens) {
                    val hitLimit = when {
                        token.startsWith("app:") -> {
                            val appKey = token.removePrefix("app:")
                            appsByKey[appKey]?.let {
                                tryAdd(QuickHubTileItem.AppTile(it, isPinned = state.isAppPinnedInDrawer(it.key)))
                            } ?: false
                        }
                        token.startsWith("shortcut:") -> {
                            val sid = token.removePrefix("shortcut:")
                            state.pinnedShortcuts[sid]?.let {
                                tryAdd(QuickHubTileItem.ShortcutTile(it, isPinned = state.isShortcutPinnedInDrawer(it.id)))
                            } ?: false
                        }
                        token.startsWith("contact:") -> {
                            val lk = token.removePrefix("contact:")
                            state.cachedContacts[lk]?.let { tryAdd(QuickHubTileItem.ContactTile(it)) } ?: false
                        }
                        token.startsWith("folder:") -> {
                            val fid = token.removePrefix("folder:")
                            state.resolveFolder(
                                folderId = fid,
                                availableAppKeys = appsByKey.keys,
                                notifiedAppKeys = notifiedAppKeys
                            )?.let { folder ->
                                tryAdd(QuickHubTileItem.FolderTile(folder, isLinked = state.isFolderLinked(folder.id)))
                            } ?: false
                        }
                        else -> false
                    }
                    if (hitLimit) break
                }
            }
        }
    }
    return result
}

internal fun buildNotificationCardAzPadRows(
    state: LauncherState,
    allApps: List<AppInfo>
): List<List<DrawerAzPadCell>> {
    val labels = buildList {
        allApps.forEach { add(it.label) }
        state.drawerFolderIds.forEach { fid -> state.folders[fid]?.name?.let { add(it) } }
        state.drawerShortcutIds.forEach { sid -> state.pinnedShortcuts[sid]?.label?.let { add(it) } }
        state.drawerContactLookupKeys.forEach { lk -> state.cachedContacts[lk]?.displayName?.let { add(it) } }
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
    onLongPressCard: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val haptic = LocalHapticFeedback.current
    val items = remember(
        container,
        bridge.launcherState,
        bridge.allApps,
        bridge.notifications
    ) {
        resolveQuickHubItems(container, bridge)
    }
    if (items.isEmpty()) return

    var expanded by remember(container.id) { mutableStateOf(true) }
    val shape = RoundedCornerShape(cardCornerRadius)
    val onWallpaper = palette.isTransparentTheme || palette.cardSurface.alpha < 0.05f
    val iconShape = bridge.launcherState.settings.iconShape
    val state = bridge.launcherState

    Column(
        modifier = Modifier
            .fillMaxWidth()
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
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        if (container.showHeader) {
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
            if (expanded) {
                Spacer(modifier = Modifier.height(6.dp))
            }
        }

        if (expanded || !container.showHeader) {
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
                                    onClick = { triggerQuickHubTileClick(tile, tileBounds, bridge) },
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
                val chipShape = RoundedCornerShape((cardCornerRadius * 0.75f).coerceAtLeast(8.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items.forEach { tile ->
                        var tileBounds by remember(tile.uniqueKey) { mutableStateOf<Rect?>(null) }
                        Row(
                            modifier = Modifier
                                .onGloballyPositioned { tileBounds = it.boundsInRoot() }
                                .clip(chipShape)
                                .background(palette.cardSurfaceElevated.copy(alpha = if (palette.isTransparentTheme) 0.78f else 0.95f))
                                .border(0.75.dp, palette.borderSubtle, chipShape)
                                .combinedClickable(
                                    onClick = { triggerQuickHubTileClick(tile, tileBounds, bridge) },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        triggerQuickHubTileLongPress(tile, tileBounds, bridge)
                                    }
                                )
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            QuickHubTileIcon(
                                tile = tile,
                                size = 20.dp,
                                bridge = bridge,
                                iconShape = iconShape,
                                showBadges = false
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = tile.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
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
                                                onClick = { triggerQuickHubTileClick(tile, tileBounds, bridge) },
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
    }
}

@Composable
private fun QuickHubTileIcon(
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

private fun triggerQuickHubTileClick(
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

private fun triggerQuickHubTileLongPress(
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

/**
 * Floating Search button inside the Notification widget:
 * - Tap: opens App Drawer focused on Search
 * - Drag up: opens the unclipped floating A–Z pad; releasing on a letter opens App Drawer filtered to that letter
 * - Long-tap (hold still): expands/collapses the rest 3 App Drawer action buttons (Sort, Filter, Overflow Menu)
 */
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
    val azPadGapSlopPx = with(density) { 8.dp.toPx() }
    val buttonCoordsHolder = remember { FloatingSearchCoordsHolder() }
    val azBoundsHolder = remember { DrawerAzPadBoundsHolder() }

    var showExtraButtons by remember { mutableStateOf(false) }
    var overflowMenuExpanded by remember { mutableStateOf(false) }
    var isAzPadActive by remember { mutableStateOf(false) }

    val latestBridge by rememberUpdatedState(bridge)
    val latestAzRows by rememberUpdatedState(bridge.azPadRows)

    @Composable
    fun SearchCircleButton() {
        val highlighted = isAzPadActive || showExtraButtons
        Surface(
            shape = CircleShape,
            color = Color.Transparent,
            shadowElevation = 8.dp
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .frostedGlassSurface(
                        palette = palette,
                        shape = CircleShape,
                        surfaceColor = if (highlighted) palette.primaryContainer else palette.dialogSurface,
                        borderWidth = if (highlighted) 1.5.dp else 1.dp,
                        elevatedSheen = true
                    )
                    .onGloballyPositioned { coords ->
                        buttonCoordsHolder.coords = coords
                        buttonCoordsHolder.lastRect = coords.boundsInRoot()
                    }
                    .pointerInput(swipeUpTriggerPx, azPadGapSlopPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            val startPos = down.position
                            val startTime = SystemClock.uptimeMillis()
                            val longPressMs = 280L
                            var padOpened = false
                            var longTapFired = false
                            var pointerDown = true
                            var hoveredLetter: String? = null
                            var hasEnteredPad = false

                            fun currentButtonRect(): Rect? {
                                val c = buttonCoordsHolder.coords
                                return if (c != null && c.isAttached) c.boundsInRoot() else buttonCoordsHolder.lastRect
                            }

                            try {
                                while (pointerDown && !padOpened && !longTapFired) {
                                    val elapsed = SystemClock.uptimeMillis() - startTime
                                    val remaining = (longPressMs - elapsed).coerceAtLeast(1L)
                                    val event = withTimeoutOrNull(remaining) { awaitPointerEvent() }
                                    if (event == null) {
                                        longTapFired = true
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        showExtraButtons = !showExtraButtons
                                        break
                                    }
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null || !change.pressed) {
                                        change?.consume()
                                        pointerDown = false
                                        break
                                    }
                                    val dyUp = startPos.y - change.position.y
                                    if (dyUp >= swipeUpTriggerPx && latestAzRows.isNotEmpty()) {
                                        change.consume()
                                        padOpened = true
                                        isAzPadActive = true
                                        showExtraButtons = false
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
                                        break
                                    }
                                }

                                if (!padOpened && !longTapFired) {
                                    showExtraButtons = false
                                    latestBridge.onOpenDrawerSearch()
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
                                    if (padOpened) {
                                        val coords = buttonCoordsHolder.coords
                                        val btnRect = currentButtonRect()
                                        if (coords != null && coords.isAttached) {
                                            val rootPos = coords.localToRoot(change.position)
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
                                    }
                                }

                                if (padOpened) {
                                    val chosen = hoveredLetter?.takeIf { it != AZ_PAD_ALL_SENTINEL }
                                    if (chosen != null) {
                                        latestBridge.onOpenDrawerWithAzLetter(chosen)
                                    }
                                }
                            } finally {
                                if (padOpened) {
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
                    contentDescription = "Search apps (drag up for A–Z, hold for options)",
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
            DrawerSortButton(
                sortMode = bridge.launcherState.settings.drawerSortMode,
                isAtTop = false,
                compact = true,
                onSelectSortMode = { mode ->
                    showExtraButtons = false
                    bridge.onSelectSortModeAndOpenDrawer(mode)
                }
            )
            DrawerFilterButton(
                filterMode = DrawerFilterMode.ALL,
                foldersCount = bridge.foldersCount,
                addedItemsCount = bridge.addedItemsCount,
                hiddenItemsCount = bridge.hiddenItemsCount,
                isAtTop = false,
                compact = true,
                onSelectFilterMode = { mode ->
                    showExtraButtons = false
                    bridge.onSelectFilterModeAndOpenDrawer(mode)
                }
            )
            DrawerOverflowMenuButton(
                overflowMenuExpanded = overflowMenuExpanded,
                onOverflowExpandedChange = {
                    overflowMenuExpanded = it
                    if (!it) showExtraButtons = false
                },
                onCreateDrawerFolder = {
                    showExtraButtons = false
                    bridge.onCreateDrawerFolder()
                },
                isEditLocked = bridge.launcherState.settings.lockLayoutEditing,
                hasReorderablePinnedItems = bridge.hasReorderablePinnedItems,
                onReorderPinnedItems = {
                    showExtraButtons = false
                    bridge.onReorderPinnedItems()
                },
                onAddDrawerShortcut = {
                    showExtraButtons = false
                    bridge.onAddDrawerShortcut()
                },
                onAddDrawerContact = {
                    showExtraButtons = false
                    bridge.onAddDrawerContact()
                },
                onCreateContact = {
                    showExtraButtons = false
                    bridge.onCreateContact()
                },
                onOpenSettings = {
                    showExtraButtons = false
                    bridge.onOpenSettings()
                },
                onBackupLayout = {
                    showExtraButtons = false
                    bridge.onBackupLayout()
                },
                onRestoreLayout = {
                    showExtraButtons = false
                    bridge.onRestoreLayout()
                },
                onWidgetOptionsClick = {
                    showExtraButtons = false
                    onWidgetOptionsClick()
                },
                isAtTop = false,
                compact = true
            )
        }
    }

    val capsuleShape = RoundedCornerShape(999.dp)
    Row(
        modifier = modifier
            .then(
                if (showExtraButtons) {
                    Modifier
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
                enter = fadeIn() + scaleIn(initialScale = 0.88f),
                exit = fadeOut() + scaleOut(targetScale = 0.88f)
            ) {
                ExtraThreeButtons()
            }
            SearchCircleButton()
        } else {
            SearchCircleButton()
            AnimatedVisibility(
                visible = showExtraButtons,
                enter = fadeIn() + scaleIn(initialScale = 0.88f),
                exit = fadeOut() + scaleOut(targetScale = 0.88f)
            ) {
                ExtraThreeButtons()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationCardContainersSheetDialog(
    containers: List<NotificationCardItemContainer>,
    onDismiss: () -> Unit,
    onCreatePreset: (NotificationCardItemContainer) -> Unit,
    onCreateCustom: () -> Unit,
    onEditContainer: (NotificationCardItemContainer) -> Unit,
    onToggleContainer: (String, Boolean) -> Unit,
    onMoveContainer: (String, Int) -> Unit,
    onDeleteContainer: (String) -> Unit
) {
    val palette = LocalLauncherPalette.current

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.88f
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_apps),
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Quick Item Containers",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Show Pinned, Most Used, Recent & Folders in Notification widget",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.done),
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                QuickContainerPresetChip("+ Pinned") {
                    onCreatePreset(
                        NotificationCardItemContainer(
                            id = UUID.randomUUID().toString(),
                            title = "Pinned",
                            sources = listOf(NotificationCardContainerSource.PINNED),
                            style = NotificationCardContainerStyle.GRID,
                            columns = 5,
                            maxItems = 10
                        )
                    )
                }
                QuickContainerPresetChip("+ Most Used & Recent") {
                    onCreatePreset(
                        NotificationCardItemContainer(
                            id = UUID.randomUUID().toString(),
                            title = "Most Used & Recent",
                            sources = listOf(
                                NotificationCardContainerSource.MOST_USED,
                                NotificationCardContainerSource.RECENT_SEARCHES
                            ),
                            style = NotificationCardContainerStyle.CHIPS,
                            columns = 5,
                            maxItems = 10
                        )
                    )
                }
                QuickContainerPresetChip("+ Folders") {
                    onCreatePreset(
                        NotificationCardItemContainer(
                            id = UUID.randomUUID().toString(),
                            title = "Folders",
                            sources = listOf(NotificationCardContainerSource.FOLDERS),
                            style = NotificationCardContainerStyle.HORIZONTAL_ROW,
                            columns = 5,
                            maxItems = 0
                        )
                    )
                }
                QuickContainerPresetChip("+ Pinned Strip") {
                    onCreatePreset(
                        NotificationCardItemContainer(
                            id = UUID.randomUUID().toString(),
                            title = "Quick Dock",
                            sources = listOf(NotificationCardContainerSource.PINNED),
                            style = NotificationCardContainerStyle.HORIZONTAL_ROW,
                            columns = 5,
                            maxItems = 0,
                            showHeader = false
                        )
                    )
                }
                QuickContainerPresetChip("+ Custom", highlighted = true, onClick = onCreateCustom)
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(8.dp))

            if (containers.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No containers yet. Tap a preset or + Custom above to add one.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(containers, key = { _, item -> item.id }) { idx, container ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.cardSurfaceSubtle)
                                .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                                .clickable { onEditContainer(container) }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = container.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sourcesDesc = container.sources.joinToString(" + ") { it.label }
                                    val styleDesc = when (container.style) {
                                        NotificationCardContainerStyle.GRID -> "${container.columns} cols"
                                        NotificationCardContainerStyle.HORIZONTAL_ROW -> "Horizontal strip"
                                        NotificationCardContainerStyle.CHIPS -> "Chips"
                                    }
                                    val maxDesc = if (container.maxItems == 0) "All" else "Max ${container.maxItems}"
                                    Text(
                                        text = "$sourcesDesc • $styleDesc • $maxDesc",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Switch(
                                    checked = container.enabled,
                                    onCheckedChange = { onToggleContainer(container.id, it) }
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (idx > 0) {
                                    IconButton(
                                        onClick = { onMoveContainer(container.id, -1) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_arrow_up),
                                            contentDescription = "Move up",
                                            tint = palette.textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                if (idx < containers.lastIndex) {
                                    IconButton(
                                        onClick = { onMoveContainer(container.id, +1) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_arrow_down),
                                            contentDescription = "Move down",
                                            tint = palette.textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onEditContainer(container) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_edit),
                                        contentDescription = "Edit container",
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteContainer(container.id) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_delete),
                                        contentDescription = "Delete container",
                                        tint = palette.danger,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.done))
                }
            }
        }
    }
}

@Composable
private fun QuickContainerPresetChip(
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (highlighted) palette.primaryContainer else palette.cardSurfaceSubtle)
            .border(
                width = 1.dp,
                color = if (highlighted) palette.primary else palette.borderSubtle,
                shape = RoundedCornerShape(999.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (highlighted) palette.onPrimaryContainer else palette.textPrimary
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationCardContainerEditorDialog(
    existing: NotificationCardItemContainer?,
    launcherState: LauncherState,
    allApps: List<AppInfo>,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    onDismiss: () -> Unit,
    onSave: (NotificationCardItemContainer) -> Unit
) {
    val palette = LocalLauncherPalette.current
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var enabled by remember(existing) { mutableStateOf(existing?.enabled ?: true) }
    var selectedSources by remember(existing) {
        mutableStateOf(
            existing?.sources?.takeIf { it.isNotEmpty() } ?: listOf(NotificationCardContainerSource.PINNED)
        )
    }
    var style by remember(existing) { mutableStateOf(existing?.style ?: NotificationCardContainerStyle.GRID) }
    var columns by remember(existing) {
        mutableIntStateOf(existing?.columns ?: NotificationCardContainerConfig.DEFAULT_COLUMNS)
    }
    var maxItems by remember(existing) {
        mutableIntStateOf(existing?.maxItems ?: NotificationCardContainerConfig.DEFAULT_MAX_ITEMS)
    }
    var showHeader by remember(existing) { mutableStateOf(existing?.showHeader ?: true) }
    var manualTokens by remember(existing) { mutableStateOf(existing?.manualItemTokens ?: emptyList()) }
    var manualSearch by remember { mutableStateOf("") }

    val resolvedTitle = title.trim().ifEmpty {
        selectedSources.joinToString(" & ") { it.label }.ifEmpty { "Quick Items" }
    }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.88f
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (existing != null) "Edit Quick Container" else "New Quick Container",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.cancel),
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Container title") },
                    placeholder = { Text(resolvedTitle) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Included sources (combine one or more)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NotificationCardContainerSource.entries.forEach { src ->
                        val isSel = src in selectedSources
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (isSel) palette.primaryContainer else palette.cardSurfaceSubtle)
                                .border(
                                    width = if (isSel) 1.5.dp else 1.dp,
                                    color = if (isSel) palette.primary else palette.borderSubtle,
                                    shape = RoundedCornerShape(999.dp)
                                )
                                .clickable {
                                    selectedSources = if (isSel) {
                                        if (selectedSources.size > 1) selectedSources - src else selectedSources
                                    } else {
                                        selectedSources + src
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = src.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSel) palette.onPrimaryContainer else palette.textSecondary
                            )
                        }
                    }
                }

                if (NotificationCardContainerSource.MANUAL in selectedSources) {
                    val manualCandidates = remember(launcherState, allApps) {
                        buildList<Triple<String, String, String>> {
                            launcherState.folders.values
                                .sortedBy { it.name.lowercase() }
                                .forEach { add(Triple("folder:${it.id}", it.name, "Folder")) }
                            launcherState.pinnedShortcuts.values
                                .sortedBy { it.label.lowercase() }
                                .forEach { add(Triple("shortcut:${it.id}", it.label, "Shortcut")) }
                            launcherState.cachedContacts.values
                                .sortedBy { it.displayName.lowercase() }
                                .forEach { add(Triple("contact:${it.lookupKey}", it.displayName, "Contact")) }
                            allApps
                                .sortedBy { it.label.lowercase() }
                                .forEach { add(Triple("app:${it.key}", it.label, "App")) }
                        }
                    }
                    val filteredCandidates = remember(manualCandidates, manualSearch) {
                        val q = manualSearch.trim()
                        if (q.isEmpty()) manualCandidates
                        else manualCandidates.mapNotNull { cand ->
                            val pkg = if (cand.first.startsWith("app:")) cand.first.removePrefix("app:").substringBefore('/') else ""
                            val rank = AppSearchMatcher.labelOrPackageMatchRank(cand.second, pkg, q)
                            if (rank >= 0) cand to rank else null
                        }.sortedWith(compareBy<Pair<Triple<String, String, String>, Int>> { it.second }.thenBy { it.first.second.lowercase() })
                            .map { it.first }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.cardSurfaceSubtle)
                            .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Manual picks (${manualTokens.size} selected)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                            if (manualTokens.isNotEmpty()) {
                                TextButton(onClick = { manualTokens = emptyList() }) {
                                    Text("Clear", color = palette.danger, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        OutlinedTextField(
                            value = manualSearch,
                            onValueChange = { manualSearch = it },
                            placeholder = { Text("Search apps, folders, shortcuts, contacts…") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 180.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            filteredCandidates.take(80).forEach { (tok, lbl, kind) ->
                                val isChecked = tok in manualTokens
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            manualTokens = if (isChecked) manualTokens - tok else manualTokens + tok
                                        }
                                        .padding(vertical = 3.dp, horizontal = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = {
                                            manualTokens = if (it) (manualTokens + tok).distinct() else manualTokens - tok
                                        }
                                    )
                                    val iconShape = launcherState.settings.iconShape
                                    when {
                                        tok.startsWith("app:") -> appsByKey[tok.removePrefix("app:")]?.let { app ->
                                            AppIconImage(app = app, size = 22.dp, iconShape = iconShape)
                                            Spacer(modifier = Modifier.width(8.dp))
                                        }
                                        tok.startsWith("shortcut:") -> launcherState.pinnedShortcuts[tok.removePrefix("shortcut:")]?.let { sc ->
                                            PinnedShortcutIcon(
                                                shortcut = sc,
                                                icon = shortcutIcons[sc.id],
                                                parentAppIcon = appIconByPackage[sc.packageName],
                                                size = 22.dp,
                                                iconShape = iconShape
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                        }
                                        tok.startsWith("contact:") -> launcherState.cachedContacts[tok.removePrefix("contact:")]?.let { c ->
                                            ContactAvatarIcon(
                                                displayName = c.displayName,
                                                photo = cachedContactPhotos[c.lookupKey],
                                                size = 22.dp,
                                                iconShape = iconShape,
                                                showBadge = false
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                        }
                                        tok.startsWith("folder:") -> launcherState.folders[tok.removePrefix("folder:")]?.let { f ->
                                            FolderPreviewIcon(
                                                folder = f,
                                                appsByKey = appsByKey,
                                                isLinked = false,
                                                size = 22.dp,
                                                iconShape = iconShape
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                        }
                                    }
                                    Text(
                                        text = lbl,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = kind,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "Layout style",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NotificationCardContainerStyle.entries.forEach { option ->
                        val isSel = option == style
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSel) palette.primaryContainer else palette.cardSurfaceSubtle)
                                .border(
                                    width = if (isSel) 1.5.dp else 1.dp,
                                    color = if (isSel) palette.primary else palette.borderSubtle,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { style = option }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSel) palette.onPrimaryContainer else palette.textPrimary
                            )
                        }
                    }
                }

                if (style == NotificationCardContainerStyle.GRID) {
                    GridStepperRow(
                        title = "Grid columns",
                        value = columns,
                        min = NotificationCardContainerConfig.MIN_COLUMNS,
                        max = NotificationCardContainerConfig.MAX_COLUMNS,
                        onChange = { columns = it }
                    )
                }

                GridStepperRow(
                    title = if (maxItems == 0) "Max items (All)" else "Max items",
                    value = maxItems,
                    min = NotificationCardContainerConfig.MIN_MAX_ITEMS,
                    max = NotificationCardContainerConfig.MAX_MAX_ITEMS,
                    step = 2,
                    onChange = { maxItems = it }
                )

                SettingToggleRow(
                    title = "Show container header",
                    subtitle = "Show collapsible title bar with item count above this container",
                    checked = showHeader,
                    onCheckedChange = { showHeader = it }
                )

                SettingToggleRow(
                    title = "Enabled",
                    subtitle = "Display this container inside the Notification widget",
                    checked = enabled,
                    onCheckedChange = { enabled = it }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel))
                }
                Spacer(modifier = Modifier.width(6.dp))
                TextButton(
                    onClick = {
                        onSave(
                            NotificationCardItemContainer(
                                id = existing?.id ?: UUID.randomUUID().toString(),
                                title = resolvedTitle,
                                enabled = enabled,
                                sources = selectedSources,
                                style = style,
                                columns = columns,
                                maxItems = maxItems,
                                showHeader = showHeader,
                                manualItemTokens = manualTokens
                            )
                        )
                    }
                ) {
                    Text(
                        text = stringResource(R.string.save),
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primary
                    )
                }
            }
        }
    }
}

@Composable
fun NotificationCardHubConfigDialog(
    card: HomeItem.NotificationCard,
    allContainers: List<NotificationCardItemContainer>,
    globalShowNotifications: Boolean,
    globalShowWeatherCalendar: Boolean,
    globalPinWeatherCalendar: Boolean,
    globalSearchPosition: NotificationCardSearchPosition,
    onDismiss: () -> Unit,
    onManageGlobalContainers: () -> Unit,
    onSave: (
        showNotificationsOverride: Boolean?,
        showWeatherCalendarOverride: Boolean?,
        pinWeatherCalendarOverride: Boolean?,
        searchPositionOverride: NotificationCardSearchPosition?,
        enabledContainerIdsOverride: List<String>?
    ) -> Unit
) {
    val palette = LocalLauncherPalette.current
    var showNotifOv by remember(card.id) { mutableStateOf(card.showNotificationsOverride) }
    var showWcOv by remember(card.id) { mutableStateOf(card.showWeatherCalendarOverride) }
    var pinWcOv by remember(card.id) { mutableStateOf(card.pinWeatherCalendarOverride) }
    var searchPosOv by remember(card.id) { mutableStateOf(card.searchPositionOverride) }
    var useCustomContainers by remember(card.id) { mutableStateOf(card.enabledContainerIdsOverride != null) }
    var selectedContainerIds by remember(card.id) {
        mutableStateOf(
            card.enabledContainerIdsOverride ?: allContainers.filter { it.enabled }.map { it.id }
        )
    }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.88f
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_settings),
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Customize This Hub Widget",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Override sections & containers for this widget instance only",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.cancel),
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HubTriStateRow(
                    title = "Notifications section",
                    globalLabel = if (globalShowNotifications) "Global (On)" else "Global (Off)",
                    value = showNotifOv,
                    onChange = { showNotifOv = it }
                )

                HubTriStateRow(
                    title = "Weather & Calendar card",
                    globalLabel = if (globalShowWeatherCalendar) "Global (On)" else "Global (Off)",
                    value = showWcOv,
                    onChange = { showWcOv = it }
                )

                HubTriStateRow(
                    title = "Pin Weather & Calendar at top",
                    globalLabel = if (globalPinWeatherCalendar) "Global (On)" else "Global (Off)",
                    value = pinWcOv,
                    onChange = { pinWcOv = it }
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Floating Search button",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    val posOptions: List<Pair<NotificationCardSearchPosition?, String>> = listOf(
                        null to "Global (${globalSearchPosition.label})",
                        NotificationCardSearchPosition.OFF to "Off",
                        NotificationCardSearchPosition.BOTTOM_LEFT to "Left",
                        NotificationCardSearchPosition.BOTTOM_CENTER to "Center",
                        NotificationCardSearchPosition.BOTTOM_RIGHT to "Right"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        posOptions.forEach { (opt, lbl) ->
                            val sel = searchPosOv == opt
                            Box(
                                modifier = Modifier
                                    .weight(if (opt == null) 1.5f else 1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (sel) palette.primaryContainer else palette.cardSurfaceSubtle)
                                    .border(
                                        width = if (sel) 1.5.dp else 1.dp,
                                        color = if (sel) palette.primary else palette.borderSubtle,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { searchPosOv = opt }
                                    .padding(vertical = 7.dp, horizontal = 3.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (opt == null) "Global" else lbl,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (sel) palette.onPrimaryContainer else palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = palette.divider)

                SettingToggleRow(
                    title = "Custom Quick Item Containers",
                    subtitle = if (useCustomContainers) {
                        "Choose exactly which containers appear in this widget"
                    } else {
                        "Showing all globally enabled containers (${allContainers.count { it.enabled }})"
                    },
                    checked = useCustomContainers,
                    onCheckedChange = { useCustomContainers = it }
                )

                if (useCustomContainers) {
                    if (allContainers.isEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "No containers created yet",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                            TextButton(
                                onClick = {
                                    onDismiss()
                                    onManageGlobalContainers()
                                }
                            ) {
                                Text("Create containers", color = palette.primary)
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.cardSurfaceSubtle)
                                .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                                .padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            allContainers.forEach { container ->
                                val isSel = container.id in selectedContainerIds
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            selectedContainerIds = if (isSel) {
                                                selectedContainerIds - container.id
                                            } else {
                                                selectedContainerIds + container.id
                                            }
                                        }
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isSel,
                                        onCheckedChange = { checked ->
                                            selectedContainerIds = if (checked) {
                                                (selectedContainerIds + container.id).distinct()
                                            } else {
                                                selectedContainerIds - container.id
                                            }
                                        }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = container.title,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = palette.textPrimary
                                        )
                                        Text(
                                            text = container.sources.joinToString(" + ") { it.label } + " • " + container.style.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        showNotifOv = null
                        showWcOv = null
                        pinWcOv = null
                        searchPosOv = null
                        useCustomContainers = false
                        selectedContainerIds = allContainers.filter { it.enabled }.map { it.id }
                    }
                ) {
                    Text("Reset to global", color = palette.textSecondary)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.cancel))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    TextButton(
                        onClick = {
                            onSave(
                                showNotifOv,
                                showWcOv,
                                pinWcOv,
                                searchPosOv,
                                if (useCustomContainers) selectedContainerIds else null
                            )
                        }
                    ) {
                        Text(
                            text = stringResource(R.string.save),
                            fontWeight = FontWeight.SemiBold,
                            color = palette.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HubTriStateRow(
    title: String,
    globalLabel: String,
    value: Boolean?,
    onChange: (Boolean?) -> Unit
) {
    val palette = LocalLauncherPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val options: List<Pair<Boolean?, String>> = listOf(
                null to globalLabel,
                true to "Show",
                false to "Hide"
            )
            options.forEach { (opt, lbl) ->
                val sel = value == opt
                Box(
                    modifier = Modifier
                        .weight(if (opt == null) 1.4f else 1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (sel) palette.primaryContainer else palette.cardSurfaceSubtle)
                        .border(
                            width = if (sel) 1.5.dp else 1.dp,
                            color = if (sel) palette.primary else palette.borderSubtle,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { onChange(opt) }
                        .padding(vertical = 7.dp, horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = lbl,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (sel) palette.onPrimaryContainer else palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
