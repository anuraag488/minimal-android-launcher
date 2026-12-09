package com.example.minimallauncher.ui.components

import android.appwidget.AppWidgetManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.minimallauncher.R
import com.example.minimallauncher.model.AppInfo
import com.example.minimallauncher.model.AppSearchMatcher
import com.example.minimallauncher.model.CachedContact
import com.example.minimallauncher.model.DragPayload
import com.example.minimallauncher.model.FolderLocation
import com.example.minimallauncher.model.FolderWidget
import com.example.minimallauncher.model.IconShapeOption
import com.example.minimallauncher.model.LauncherFolder
import com.example.minimallauncher.model.MostUsedEntry
import com.example.minimallauncher.model.PinnedShortcut
import com.example.minimallauncher.model.SmartFolders
import com.example.minimallauncher.ui.theme.LocalLauncherPalette
import com.example.minimallauncher.widget.LauncherAppWidgetHost

@Composable
fun PickFolderForWidgetDialog(
    folders: List<LauncherFolder>,
    currentPageIndex: Int = 0,
    onCreateFolder: ((name: String, location: FolderLocation) -> LauncherFolder)? = null,
    onDismiss: () -> Unit,
    onSelectFolder: (LauncherFolder) -> Unit
) {
    val palette = LocalLauncherPalette.current
    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.70f
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
            Text(
                text = stringResource(R.string.move_to_folder),
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))
            FolderPickerWithCreateSection(
                folders = folders,
                defaultLocation = FolderLocation.HOME,
                currentPageIndex = currentPageIndex,
                confirmActionLabel = "Create & Move",
                onSelectFolder = { folder ->
                    onSelectFolder(folder)
                    onDismiss()
                },
                onCreateFolder = onCreateFolder,
                listMaxHeight = 280.dp
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel))
                }
            }
        }
    }
}

/**
 * In-window Folder overlay displaying live hosted widgets (if any) and the folder's app grid.
 * Supports long-pressing any app icon inside the folder to open its contextual menu immediately.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FolderOpenOverlay(
    folder: LauncherFolder,
    isLinked: Boolean,
    location: FolderLocation,
    isDraggingOutOfFolder: Boolean,
    heldFolderTileKey: String? = null,
    anchorRect: Rect? = null,
    smartMostUsedEntries: List<MostUsedEntry> = emptyList(),
    showFolderSections: Boolean = false,
    showSmartFolderSections: Boolean = false,
    iconSizePercent: Int,
    iconShape: IconShapeOption,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?> = emptyMap(),
    pinnedShortcuts: Map<String, PinnedShortcut>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContacts: Map<String, CachedContact>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    onDismiss: () -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onStartFolderDrag: (DragPayload, Offset) -> Unit,
    onFolderDragDelta: (Offset) -> Unit,
    onEndFolderDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelFolderDrag: () -> Unit,
    onRenameClick: () -> Unit,
    onManageAppsClick: () -> Unit,
    onAddWidgetClick: () -> Unit,
    onAddShortcutClick: (() -> Unit)? = null,
    onAddContactClick: (() -> Unit)? = null,
    defaultRemoveWidgetPadding: Boolean = false,
    themeThirdPartyWidgets: Boolean = true,
    isAmoled: Boolean = false,
    onResizeFolderWidget: (folderWidgetId: String, deltaDp: Int) -> Unit,
    onOpenFolderWidgetSettings: (appWidgetId: Int) -> Unit,
    onToggleFolderWidgetPadding: (folderWidgetId: String) -> Unit,
    onMoveFolderWidgetToHome: (folderWidgetId: String) -> Unit,
    onRebindFolderWidget: (FolderWidget) -> Unit,
    onRemoveFolderWidget: (folderWidgetId: String) -> Unit,
    onLinkToggle: () -> Unit,
    onDeleteOrUnlinkClick: () -> Unit,
    onDeleteEverywhereClick: (() -> Unit)? = null,
    onResetMostUsedClick: (() -> Unit)? = null
) {
    val isSmart = SmartFolders.isSmartFolder(folder.id)
    val resolvedAppIconByPackage = remember(appIconByPackage, appsByKey) {
        appIconByPackage.ifEmpty { appsByKey.values.associate { it.packageName to it.icon } }
    }
    val folderApps = remember(folder.appKeys, appsByKey) {
        folder.appKeys.mapNotNull { appsByKey[it] }
    }
    val folderShortcuts = remember(folder.shortcutIds, pinnedShortcuts) {
        folder.shortcutIds.mapNotNull { pinnedShortcuts[it] }
    }
    val folderContacts = remember(folder.contactLookupKeys, cachedContacts) {
        folder.contactLookupKeys.mapNotNull { cachedContacts[it] }
    }
    val folderIconSize = (46.dp * (iconSizePercent / 100f)).coerceIn(32.dp, 76.dp)
    var editingWidgetId by remember(folder.id) { mutableStateOf<String?>(null) }
    var overflowMenuExpanded by remember(folder.id) { mutableStateOf(false) }

    val hasAnyContent = if (isSmart) {
        smartMostUsedEntries.isNotEmpty()
    } else {
        folder.widgets.isNotEmpty() || folderApps.isNotEmpty() || folderShortcuts.isNotEmpty() || folderContacts.isNotEmpty()
    }

    // Keep modifier node structure constant across drag states so active pointerInput is never cancelled
    val overlayPalette = LocalLauncherPalette.current
    val folderPopupShape = RoundedCornerShape(24.dp)
    AnchoredOverlayBox(
        anchorRect = anchorRect,
        isPointerStillDown = heldFolderTileKey != null,
        preferFolderZonePlacement = true,
        isHiddenForDrag = isDraggingOutOfFolder,
        maxPopupWidth = 396.dp,
        maxPopupHeightFraction = 0.74f,
        onDismiss = onDismiss
    ) { popupModifier ->
        Surface(
            modifier = popupModifier
                .fillMaxWidth()
                .heightIn(max = 600.dp),
            shape = folderPopupShape,
            color = Color.Transparent,
            shadowElevation = 16.dp
        ) {
            Column(
                modifier = Modifier
                    .clip(folderPopupShape)
                    .background(overlayPalette.dialogSurface)
                    .border(1.dp, overlayPalette.borderSubtle, folderPopupShape)
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = folder.name,
                            style = MaterialTheme.typography.headlineSmall,
                            color = LocalLauncherPalette.current.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (heldFolderTileKey != null && !isDraggingOutOfFolder) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Drag out to move • Release for options",
                                style = MaterialTheme.typography.labelSmall,
                                color = LocalLauncherPalette.current.primary,
                                fontWeight = FontWeight.Medium
                            )
                        } else if (isSmart) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(LocalLauncherPalette.current.warningContainer)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_star),
                                    contentDescription = null,
                                    tint = LocalLauncherPalette.current.tertiary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Recency-weighted • 7-day half-life",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LocalLauncherPalette.current.warning
                                )
                            }
                        } else if (isLinked) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(LocalLauncherPalette.current.primaryContainer)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_link),
                                    contentDescription = null,
                                    tint = LocalLauncherPalette.current.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Linked in Home & Drawer",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LocalLauncherPalette.current.primary
                                )
                            }
                        }
                    }

                    Box {
                        val palette = LocalLauncherPalette.current
                        IconButton(
                            onClick = { overflowMenuExpanded = true },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_more_vert),
                                contentDescription = stringResource(R.string.more_options),
                                tint = palette.textSecondary
                            )
                        }

                        DropdownMenu(
                            expanded = overflowMenuExpanded,
                            onDismissRequest = { overflowMenuExpanded = false }
                        ) {
                            if (!isSmart) {
                                DropdownMenuItem(
                                    text = { Text("Add / manage apps") },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_add),
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onManageAppsClick()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.add_widget_to_folder)) },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_widgets),
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onAddWidgetClick()
                                    }
                                )
                                if (onAddShortcutClick != null) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.add_shortcut)) },
                                        leadingIcon = {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_shortcut),
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        },
                                        onClick = {
                                            overflowMenuExpanded = false
                                            onAddShortcutClick()
                                        }
                                    )
                                }
                                if (onAddContactClick != null) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.add_contact)) },
                                        leadingIcon = {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_person),
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        },
                                        onClick = {
                                            overflowMenuExpanded = false
                                            onAddContactClick()
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Rename folder") },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_edit),
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onRenameClick()
                                    }
                                )
                                HorizontalDivider(color = palette.divider)
                            }

                            if (!isLinked) {
                                val linkLabel = if (location == FolderLocation.DRAWER) {
                                    if (isSmart) "Pin to Home" else "Link to Home"
                                } else {
                                    if (isSmart) "Show in Drawer" else "Link to Drawer"
                                }
                                val linkIcon = when {
                                    !isSmart -> R.drawable.ic_link
                                    location == FolderLocation.DRAWER -> R.drawable.ic_home
                                    else -> R.drawable.ic_apps
                                }
                                DropdownMenuItem(
                                    text = { Text(linkLabel) },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(linkIcon),
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onLinkToggle()
                                    }
                                )
                            }

                            if (isLinked || isSmart) {
                                val unlinkLabel = if (location == FolderLocation.HOME) {
                                    if (isSmart) "Remove from Home" else "Unlink from Home"
                                } else {
                                    if (isSmart) "Hide in Drawer" else "Unlink from Drawer"
                                }
                                DropdownMenuItem(
                                    text = { Text(unlinkLabel, color = palette.danger) },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_close),
                                            contentDescription = null,
                                            tint = palette.danger,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onDeleteOrUnlinkClick()
                                    }
                                )
                            }

                            if (isSmart && onResetMostUsedClick != null && hasAnyContent) {
                                DropdownMenuItem(
                                    text = { Text("Reset most-used history", color = palette.danger) },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_delete),
                                            contentDescription = null,
                                            tint = palette.danger,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onResetMostUsedClick()
                                    }
                                )
                            } else if (!isSmart) {
                                val deleteAction = if (!isLinked) onDeleteOrUnlinkClick else onDeleteEverywhereClick
                                if (deleteAction != null) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = if (isLinked) "Delete folder everywhere" else "Delete folder",
                                                color = palette.danger
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_delete),
                                                contentDescription = null,
                                                tint = palette.danger,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        },
                                        onClick = {
                                            overflowMenuExpanded = false
                                            deleteAction()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (!hasAnyContent) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSmart) {
                            Text(
                                text = "Launch apps, shortcuts, or contacts and your most-used ones will appear here automatically.",
                                style = MaterialTheme.typography.bodySmall,
                                color = LocalLauncherPalette.current.textMuted
                            )
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                TextButton(onClick = onManageAppsClick) {
                                    Text("Add apps to folder")
                                }
                                if (onAddContactClick != null) {
                                    TextButton(onClick = onAddContactClick) {
                                        Text("Add contact to folder")
                                    }
                                }
                                TextButton(onClick = onAddWidgetClick) {
                                    Text("Add widget to folder")
                                }
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(max = 500.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (isSmart) {
                            if (showSmartFolderSections) {
                                val smartApps = remember(smartMostUsedEntries) {
                                    smartMostUsedEntries.filterIsInstance<MostUsedEntry.App>()
                                }
                                val smartShortcuts = remember(smartMostUsedEntries) {
                                    smartMostUsedEntries.filterIsInstance<MostUsedEntry.Shortcut>()
                                }
                                val smartContacts = remember(smartMostUsedEntries) {
                                    smartMostUsedEntries.filterIsInstance<MostUsedEntry.Contact>()
                                }
                                val sections = buildList<Triple<String, Color, List<MostUsedEntry>>> {
                                    if (smartApps.isNotEmpty()) add(Triple("Apps", overlayPalette.primary, smartApps))
                                    if (smartShortcuts.isNotEmpty()) add(Triple("Shortcuts", overlayPalette.tertiary, smartShortcuts))
                                    if (smartContacts.isNotEmpty()) add(Triple("Contacts", overlayPalette.secondary, smartContacts))
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    sections.forEachIndexed { idx, (sectionTitle, accentColor, sectionEntries) ->
                                        if (idx > 0) {
                                            HorizontalDivider(color = overlayPalette.divider)
                                        }
                                        Text(
                                            text = sectionTitle,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = accentColor,
                                            modifier = Modifier.padding(start = 2.dp)
                                        )
                                        SmartFolderEntriesGrid(
                                            entries = sectionEntries,
                                            folderId = folder.id,
                                            location = location,
                                            heldFolderTileKey = heldFolderTileKey,
                                            folderIconSize = folderIconSize,
                                            iconShape = iconShape,
                                            appsByKey = appsByKey,
                                            appIconByPackage = resolvedAppIconByPackage,
                                            pinnedShortcuts = pinnedShortcuts,
                                            shortcutIcons = shortcutIcons,
                                            cachedContactPhotos = cachedContactPhotos,
                                            onDismiss = onDismiss,
                                            onLaunchApp = onLaunchApp,
                                            onLaunchPinnedShortcut = onLaunchPinnedShortcut,
                                            onOpenContact = onOpenContact,
                                            onStartFolderDrag = onStartFolderDrag,
                                            onFolderDragDelta = onFolderDragDelta,
                                            onEndFolderDrag = onEndFolderDrag,
                                            onCancelFolderDrag = onCancelFolderDrag
                                        )
                                    }
                                }
                            } else {
                                // Unified section-less ranked grid for Most Used (apps, shortcuts & contacts together)
                                SmartFolderEntriesGrid(
                                    entries = smartMostUsedEntries,
                                    folderId = folder.id,
                                    location = location,
                                    heldFolderTileKey = heldFolderTileKey,
                                    folderIconSize = folderIconSize,
                                    iconShape = iconShape,
                                    appsByKey = appsByKey,
                                    appIconByPackage = resolvedAppIconByPackage,
                                    pinnedShortcuts = pinnedShortcuts,
                                    shortcutIcons = shortcutIcons,
                                    cachedContactPhotos = cachedContactPhotos,
                                    onDismiss = onDismiss,
                                    onLaunchApp = onLaunchApp,
                                    onLaunchPinnedShortcut = onLaunchPinnedShortcut,
                                    onOpenContact = onOpenContact,
                                    onStartFolderDrag = onStartFolderDrag,
                                    onFolderDragDelta = onFolderDragDelta,
                                    onEndFolderDrag = onEndFolderDrag,
                                    onCancelFolderDrag = onCancelFolderDrag
                                )
                            }
                        } else {
                            // Live widgets inside this folder
                            if (folder.widgets.isNotEmpty()) {
                                if (showFolderSections) {
                                    Text(
                                        text = "Widgets",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = overlayPalette.primary,
                                        modifier = Modifier.padding(start = 2.dp)
                                    )
                                }
                                folder.widgets.forEach { fw ->
                                    key(fw.id) {
                                        FolderWidgetCard(
                                            folderWidget = fw,
                                            appWidgetHost = appWidgetHost,
                                            appWidgetManager = appWidgetManager,
                                            isEditing = editingWidgetId == fw.id,
                                            removePadding = fw.removePadding ?: defaultRemoveWidgetPadding,
                                            themeThirdPartyWidgets = themeThirdPartyWidgets,
                                            isAmoled = isAmoled,
                                            onLongPress = { editingWidgetId = fw.id },
                                            onFinishEdit = { editingWidgetId = null },
                                            onResizeDeltaDp = { delta ->
                                                onResizeFolderWidget(fw.id, delta)
                                            },
                                            onWidgetSettingsClick = {
                                                editingWidgetId = null
                                                onOpenFolderWidgetSettings(fw.appWidgetId)
                                            },
                                            onToggleRemovePadding = {
                                                onToggleFolderWidgetPadding(fw.id)
                                            },
                                            onMoveToHome = {
                                                editingWidgetId = null
                                                onMoveFolderWidgetToHome(fw.id)
                                            },
                                            onRebindWidgetClick = { onRebindFolderWidget(fw) },
                                            onRemove = {
                                                if (editingWidgetId == fw.id) editingWidgetId = null
                                                onRemoveFolderWidget(fw.id)
                                            }
                                        )
                                    }
                                }
                                Text(
                                    text = "Long-press a folder widget to resize, move to Home, or remove",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LocalLauncherPalette.current.textHint
                                )
                                if (showFolderSections && (folderApps.isNotEmpty() || folderShortcuts.isNotEmpty() || folderContacts.isNotEmpty())) {
                                    HorizontalDivider(color = overlayPalette.divider)
                                }
                            }

                            val hasAnyTiles = folderApps.isNotEmpty() || folderShortcuts.isNotEmpty() || folderContacts.isNotEmpty()
                            if (hasAnyTiles) {
                                if (showFolderSections) {
                                    val tileSections = buildList<Triple<String, Color, List<RegularFolderTile>>> {
                                        if (folderApps.isNotEmpty()) {
                                            add(Triple("Apps", overlayPalette.primary, folderApps.map { RegularFolderTile.AppTile(it) }))
                                        }
                                        if (folderShortcuts.isNotEmpty()) {
                                            add(Triple("Shortcuts", overlayPalette.tertiary, folderShortcuts.map { RegularFolderTile.ShortcutTile(it) }))
                                        }
                                        if (folderContacts.isNotEmpty()) {
                                            add(Triple("Contacts", overlayPalette.secondary, folderContacts.map { RegularFolderTile.ContactTile(it) }))
                                        }
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        tileSections.forEachIndexed { idx, (sectionTitle, accentColor, sectionTiles) ->
                                            if (idx > 0) {
                                                HorizontalDivider(color = overlayPalette.divider)
                                            }
                                            Text(
                                                text = sectionTitle,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = accentColor,
                                                modifier = Modifier.padding(start = 2.dp)
                                            )
                                            RegularFolderTilesGrid(
                                                tiles = sectionTiles,
                                                folderId = folder.id,
                                                location = location,
                                                heldFolderTileKey = heldFolderTileKey,
                                                folderIconSize = folderIconSize,
                                                iconShape = iconShape,
                                                appIconByPackage = resolvedAppIconByPackage,
                                                shortcutIcons = shortcutIcons,
                                                cachedContactPhotos = cachedContactPhotos,
                                                onDismiss = onDismiss,
                                                onLaunchApp = onLaunchApp,
                                                onLaunchPinnedShortcut = onLaunchPinnedShortcut,
                                                onOpenContact = onOpenContact,
                                                onStartFolderDrag = onStartFolderDrag,
                                                onFolderDragDelta = onFolderDragDelta,
                                                onEndFolderDrag = onEndFolderDrag,
                                                onCancelFolderDrag = onCancelFolderDrag
                                            )
                                        }
                                    }
                                } else {
                                    val unifiedFolderTiles = remember(folderApps, folderShortcuts, folderContacts) {
                                        buildList<RegularFolderTile> {
                                            folderApps.forEach { add(RegularFolderTile.AppTile(it)) }
                                            folderShortcuts.forEach { add(RegularFolderTile.ShortcutTile(it)) }
                                            folderContacts.forEach { add(RegularFolderTile.ContactTile(it)) }
                                        }
                                    }
                                    RegularFolderTilesGrid(
                                        tiles = unifiedFolderTiles,
                                        folderId = folder.id,
                                        location = location,
                                        heldFolderTileKey = heldFolderTileKey,
                                        folderIconSize = folderIconSize,
                                        iconShape = iconShape,
                                        appIconByPackage = resolvedAppIconByPackage,
                                        shortcutIcons = shortcutIcons,
                                        cachedContactPhotos = cachedContactPhotos,
                                        onDismiss = onDismiss,
                                        onLaunchApp = onLaunchApp,
                                        onLaunchPinnedShortcut = onLaunchPinnedShortcut,
                                        onOpenContact = onOpenContact,
                                        onStartFolderDrag = onStartFolderDrag,
                                        onFolderDragDelta = onFolderDragDelta,
                                        onEndFolderDrag = onEndFolderDrag,
                                        onCancelFolderDrag = onCancelFolderDrag
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private sealed interface RegularFolderTile {
    data class AppTile(val app: AppInfo) : RegularFolderTile
    data class ShortcutTile(val shortcut: PinnedShortcut) : RegularFolderTile
    data class ContactTile(val contact: CachedContact) : RegularFolderTile
}

@Composable
private fun RegularFolderTilesGrid(
    tiles: List<RegularFolderTile>,
    folderId: String,
    location: FolderLocation,
    heldFolderTileKey: String?,
    folderIconSize: Dp,
    iconShape: IconShapeOption,
    appIconByPackage: Map<String, ImageBitmap?>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    onDismiss: () -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onStartFolderDrag: (DragPayload, Offset) -> Unit,
    onFolderDragDelta: (Offset) -> Unit,
    onEndFolderDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelFolderDrag: () -> Unit
) {
    val rows = remember(tiles) { tiles.chunked(4) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { rowTiles ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowTiles.forEach { tile ->
                    when (tile) {
                        is RegularFolderTile.AppTile -> {
                            val app = tile.app
                            val tileKey = "folder_app:$folderId:${app.key}"
                            DraggableFolderTile(
                                tileKey = tileKey,
                                payload = DragPayload.FolderApp(
                                    folderId = folderId,
                                    appKey = app.key,
                                    fromLocation = location,
                                    isSmartFolder = false
                                ),
                                isHeld = heldFolderTileKey == tileKey,
                                onClick = {
                                    onDismiss()
                                    onLaunchApp(app)
                                },
                                onStartDrag = onStartFolderDrag,
                                onDragDelta = onFolderDragDelta,
                                onEndDrag = onEndFolderDrag,
                                onCancelDrag = onCancelFolderDrag,
                                modifier = Modifier.weight(1f)
                            ) {
                                AppIconImage(app = app, size = folderIconSize, iconShape = iconShape)
                                Spacer(modifier = Modifier.height(5.dp))
                                GridTileLabel(app.label)
                            }
                        }

                        is RegularFolderTile.ShortcutTile -> {
                            val sc = tile.shortcut
                            val parentIcon = appIconByPackage[sc.packageName]
                            val tileKey = "folder_sc:$folderId:${sc.id}"
                            DraggableFolderTile(
                                tileKey = tileKey,
                                payload = DragPayload.FolderShortcut(
                                    folderId = folderId,
                                    shortcutId = sc.id,
                                    fromLocation = location,
                                    isSmartFolder = false
                                ),
                                isHeld = heldFolderTileKey == tileKey,
                                onClick = {
                                    onDismiss()
                                    onLaunchPinnedShortcut(sc)
                                },
                                onStartDrag = onStartFolderDrag,
                                onDragDelta = onFolderDragDelta,
                                onEndDrag = onEndFolderDrag,
                                onCancelDrag = onCancelFolderDrag,
                                modifier = Modifier.weight(1f)
                            ) {
                                PinnedShortcutIcon(
                                    shortcut = sc,
                                    icon = shortcutIcons[sc.id],
                                    parentAppIcon = parentIcon,
                                    size = folderIconSize,
                                    iconShape = iconShape
                                )
                                Spacer(modifier = Modifier.height(5.dp))
                                GridTileLabel(sc.label)
                            }
                        }

                        is RegularFolderTile.ContactTile -> {
                            val contact = tile.contact
                            val tileKey = "folder_contact:$folderId:${contact.lookupKey}"
                            DraggableFolderTile(
                                tileKey = tileKey,
                                payload = DragPayload.FolderContact(
                                    folderId = folderId,
                                    lookupKey = contact.lookupKey,
                                    fromLocation = location,
                                    isSmartFolder = false
                                ),
                                isHeld = heldFolderTileKey == tileKey,
                                onClick = {
                                    onDismiss()
                                    onOpenContact(contact)
                                },
                                onStartDrag = onStartFolderDrag,
                                onDragDelta = onFolderDragDelta,
                                onEndDrag = onEndFolderDrag,
                                onCancelDrag = onCancelFolderDrag,
                                modifier = Modifier.weight(1f)
                            ) {
                                ContactAvatarIcon(
                                    displayName = contact.displayName,
                                    photo = cachedContactPhotos[contact.lookupKey],
                                    size = folderIconSize,
                                    iconShape = iconShape
                                )
                                Spacer(modifier = Modifier.height(5.dp))
                                GridTileLabel(contact.displayName)
                            }
                        }
                    }
                }
                repeat(4 - rowTiles.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SmartFolderEntriesGrid(
    entries: List<MostUsedEntry>,
    folderId: String,
    location: FolderLocation,
    heldFolderTileKey: String?,
    folderIconSize: Dp,
    iconShape: IconShapeOption,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?> = emptyMap(),
    pinnedShortcuts: Map<String, PinnedShortcut>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    onDismiss: () -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onStartFolderDrag: (DragPayload, Offset) -> Unit,
    onFolderDragDelta: (Offset) -> Unit,
    onEndFolderDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelFolderDrag: () -> Unit
) {
    val rankedRows = remember(entries) { entries.chunked(4) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rankedRows.forEach { rowEntries ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowEntries.forEach { entry ->
                    when (entry) {
                        is MostUsedEntry.App -> {
                            val app = appsByKey[entry.appKey]
                            if (app != null) {
                                val tileKey = "folder_app:$folderId:${app.key}"
                                DraggableFolderTile(
                                    tileKey = tileKey,
                                    payload = DragPayload.FolderApp(
                                        folderId = folderId,
                                        appKey = app.key,
                                        fromLocation = location,
                                        isSmartFolder = true
                                    ),
                                    isHeld = heldFolderTileKey == tileKey,
                                    onClick = {
                                        onDismiss()
                                        onLaunchApp(app)
                                    },
                                    onStartDrag = onStartFolderDrag,
                                    onDragDelta = onFolderDragDelta,
                                    onEndDrag = onEndFolderDrag,
                                    onCancelDrag = onCancelFolderDrag,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    AppIconImage(app = app, size = folderIconSize, iconShape = iconShape)
                                    Spacer(modifier = Modifier.height(5.dp))
                                    GridTileLabel(app.label)
                                }
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }

                        is MostUsedEntry.Shortcut -> {
                            val sc = pinnedShortcuts[entry.shortcutId]
                            if (sc != null) {
                                val parentIcon = appIconByPackage[sc.packageName]
                                val tileKey = "folder_sc:$folderId:${sc.id}"
                                DraggableFolderTile(
                                    tileKey = tileKey,
                                    payload = DragPayload.FolderShortcut(
                                        folderId = folderId,
                                        shortcutId = sc.id,
                                        fromLocation = location,
                                        isSmartFolder = true
                                    ),
                                    isHeld = heldFolderTileKey == tileKey,
                                    onClick = {
                                        onDismiss()
                                        onLaunchPinnedShortcut(sc)
                                    },
                                    onStartDrag = onStartFolderDrag,
                                    onDragDelta = onFolderDragDelta,
                                    onEndDrag = onEndFolderDrag,
                                    onCancelDrag = onCancelFolderDrag,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    PinnedShortcutIcon(
                                        shortcut = sc,
                                        icon = shortcutIcons[sc.id],
                                        parentAppIcon = parentIcon,
                                        size = folderIconSize,
                                        iconShape = iconShape
                                    )
                                    Spacer(modifier = Modifier.height(5.dp))
                                    GridTileLabel(sc.label)
                                }
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }

                        is MostUsedEntry.Contact -> {
                            val contact = entry.contact
                            val tileKey = "folder_contact:$folderId:${contact.lookupKey}"
                            DraggableFolderTile(
                                tileKey = tileKey,
                                payload = DragPayload.FolderContact(
                                    folderId = folderId,
                                    lookupKey = contact.lookupKey,
                                    fromLocation = location,
                                    isSmartFolder = true
                                ),
                                isHeld = heldFolderTileKey == tileKey,
                                onClick = {
                                    onDismiss()
                                    onOpenContact(contact)
                                },
                                onStartDrag = onStartFolderDrag,
                                onDragDelta = onFolderDragDelta,
                                onEndDrag = onEndFolderDrag,
                                onCancelDrag = onCancelFolderDrag,
                                modifier = Modifier.weight(1f)
                            ) {
                                ContactAvatarIcon(
                                    displayName = contact.displayName,
                                    photo = cachedContactPhotos[contact.lookupKey],
                                    size = folderIconSize,
                                    iconShape = iconShape
                                )
                                Spacer(modifier = Modifier.height(5.dp))
                                GridTileLabel(contact.displayName)
                            }
                        }
                    }
                }
                repeat(4 - rowEntries.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

private class FolderTilePositionHolder {
    var rootPosition: Offset = Offset.Zero
    var tileCoords: LayoutCoordinates? = null
}

@Composable
private fun DraggableFolderTile(
    tileKey: String,
    payload: DragPayload,
    isHeld: Boolean,
    onClick: () -> Unit,
    onStartDrag: (DragPayload, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: (wasShortLongPress: Boolean) -> Unit,
    onCancelDrag: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val palette = LocalLauncherPalette.current
    val dragSlopPx = with(LocalDensity.current) { 7.dp.toPx() }
    val posHolder = remember(tileKey) { FolderTilePositionHolder() }
    val latestPayload by rememberUpdatedState(payload)
    val latestStart by rememberUpdatedState(onStartDrag)
    val latestDelta by rememberUpdatedState(onDragDelta)
    val latestEnd by rememberUpdatedState(onEndDrag)
    val latestCancel by rememberUpdatedState(onCancelDrag)

    Column(
        modifier = modifier
            .onGloballyPositioned { coords ->
                posHolder.tileCoords = coords
                posHolder.rootPosition = coords.positionInRoot()
            }
            .clip(RoundedCornerShape(14.dp))
            .background(if (isHeld) palette.primaryContainer.copy(alpha = 0.7f) else Color.Transparent)
            .border(
                width = if (isHeld) 1.5.dp else 0.dp,
                color = if (isHeld) palette.primary else Color.Transparent,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .pointerInput(tileKey) {
                var movedDistance = 0f
                detectDragGesturesAfterLongPress(
                    onDragStart = { localOffset ->
                        movedDistance = 0f
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        val startRoot = posHolder.tileCoords
                            ?.takeIf { it.isAttached }
                            ?.localToRoot(localOffset)
                            ?: (posHolder.rootPosition + localOffset)
                        latestStart(latestPayload, startRoot)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        movedDistance += dragAmount.getDistance()
                        latestDelta(dragAmount)
                    },
                    onDragEnd = {
                        latestEnd(movedDistance < dragSlopPx)
                    },
                    onDragCancel = {
                        latestCancel()
                    }
                )
            }
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        content()
    }
}

@Composable
fun CreateOrEditFolderAppsDialog(
    title: String,
    initialName: String?,
    allApps: List<AppInfo>,
    initialSelectedKeys: Set<String>,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (folderName: String, selectedAppKeys: List<String>) -> Unit
) {
    var folderName by remember { mutableStateOf(initialName ?: "") }
    var search by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(initialSelectedKeys) }

    val filtered = remember(allApps, search) {
        val q = search.trim()
        if (q.isEmpty()) {
            allApps
        } else {
            allApps
                .mapNotNull { app ->
                    val rank = AppSearchMatcher.labelOrPackageMatchRank(app.label, app.packageName, q)
                    if (rank >= 0) rank to app else null
                }
                .sortedWith(compareBy<Pair<Int, AppInfo>> { it.first }.thenBy { it.second.label.lowercase() })
                .map { it.second }
        }
    }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.84f
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = LocalLauncherPalette.current.textPrimary
                )

                if (initialName != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = folderName,
                        onValueChange = { folderName = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Folder name") },
                        placeholder = { Text("e.g. Social, Work, Tools") }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Filter apps…") }
                )

                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(filtered, key = { it.key }) { app ->
                        val isChecked = app.key in selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    selected = if (isChecked) selected - app.key else selected + app.key
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    selected = if (checked) selected + app.key else selected - app.key
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            AppIconImage(app = app, size = 34.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = LocalLauncherPalette.current.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${selected.size} selected",
                        style = MaterialTheme.typography.labelMedium,
                        color = LocalLauncherPalette.current.textMuted
                    )
                    Row {
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.cancel))
                        }
                        TextButton(
                            onClick = {
                                val orderedKeys = allApps
                                    .filter { it.key in selected }
                                    .map { it.key }
                                onConfirm(folderName.trim().ifEmpty { "Folder" }, orderedKeys)
                            }
                        ) {
                            Text(confirmLabel)
                        }
                    }
                }
            }
    }
}

@Composable
fun RenameFolderDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf(currentName) }
    val palette = LocalLauncherPalette.current

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
        maxHeightFraction = 0.44f
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
            Text(
                text = "Rename folder",
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel))
                }
                TextButton(
                    onClick = {
                        val trimmed = name.trim()
                        if (trimmed.isNotEmpty()) onConfirm(trimmed)
                    }
                ) {
                    Text(stringResource(R.string.save))
                }
            }
        }
    }
}

@Composable
fun FolderOptionsOverlay(
    folder: LauncherFolder,
    location: FolderLocation,
    isLinked: Boolean,
    isPointerStillDown: Boolean,
    anchorRect: Rect? = null,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onAddWidget: () -> Unit,
    onAddShortcut: (() -> Unit)? = null,
    onAddContact: (() -> Unit)? = null,
    onRename: () -> Unit,
    onManageApps: () -> Unit,
    onLinkToOther: () -> Unit,
    onUnlinkCurrent: () -> Unit,
    onDeleteEverywhere: () -> Unit,
    onResetMostUsed: (() -> Unit)? = null,
    onRemoveFromRecentSearches: (() -> Unit)? = null
) {
    val isSmart = SmartFolders.isSmartFolder(folder.id)

    val palette = LocalLauncherPalette.current
    val popupShape = RoundedCornerShape(22.dp)
    AnchoredOverlayBox(
        anchorRect = anchorRect,
        isPointerStillDown = isPointerStillDown,
        maxPopupWidth = 304.dp,
        maxPopupHeightFraction = 0.66f,
        onDismiss = onDismiss
    ) { popupModifier ->
        Surface(
            modifier = popupModifier.fillMaxWidth(),
            shape = popupShape,
            color = Color.Transparent,
            shadowElevation = 16.dp
        ) {
            Column(
                modifier = Modifier
                    .clip(popupShape)
                    .background(palette.dialogSurface)
                    .border(1.dp, palette.borderSubtle, popupShape)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp)
            ) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitleText = when {
                    isPointerStillDown -> "Lift to select • Drag to move"
                    isSmart -> "Recency-weighted • 7-day half-life"
                    isLinked -> "Linked between Drawer & Home"
                    else -> null
                }
                if (subtitleText != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSmart && !isPointerStillDown) palette.warning else palette.primary
                    )
                }

                if (!isSmart) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.cardSurfaceSubtle)
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        QuickIconAction(
                            iconRes = R.drawable.ic_apps,
                            label = "Apps",
                            tint = palette.primary,
                            onClick = {
                                onDismiss()
                                onManageApps()
                            }
                        )
                        if (onAddShortcut != null) {
                            QuickIconAction(
                                iconRes = R.drawable.ic_shortcut,
                                label = "Shortcuts",
                                tint = palette.tertiary,
                                onClick = {
                                    onDismiss()
                                    onAddShortcut()
                                }
                            )
                        }
                        QuickIconAction(
                            iconRes = R.drawable.ic_widgets,
                            label = "Widgets",
                            tint = palette.secondary,
                            onClick = {
                                onDismiss()
                                onAddWidget()
                            }
                        )
                        if (onAddContact != null) {
                            QuickIconAction(
                                iconRes = R.drawable.ic_person,
                                label = "Contact",
                                onClick = {
                                    onDismiss()
                                    onAddContact()
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                ActionMenuRow(R.drawable.ic_folder, "Open folder") { onDismiss(); onOpen() }
                if (!isSmart) {
                    ActionMenuRow(R.drawable.ic_edit, "Rename folder") { onDismiss(); onRename() }
                }
                if (!isLinked) {
                    val linkLabel = if (location == FolderLocation.DRAWER) {
                        if (isSmart) "Pin to Home Screen" else "Link to Home Screen"
                    } else {
                        if (isSmart) "Show in App Drawer" else "Link to App Drawer"
                    }
                    val linkIcon = when {
                        !isSmart -> R.drawable.ic_link
                        location == FolderLocation.DRAWER -> R.drawable.ic_home
                        else -> R.drawable.ic_apps
                    }
                    ActionMenuRow(linkIcon, linkLabel) { onDismiss(); onLinkToOther() }
                } else {
                    val unlinkLabel = if (location == FolderLocation.HOME) {
                        if (isSmart) "Remove from Home" else "Unlink from Home (keep in Drawer)"
                    } else {
                        if (isSmart) "Hide in App Drawer" else "Unlink from Drawer (keep on Home)"
                    }
                    ActionMenuRow(R.drawable.ic_close, unlinkLabel) { onDismiss(); onUnlinkCurrent() }
                }
                if (isSmart && onResetMostUsed != null) {
                    ActionMenuRow(
                        iconRes = R.drawable.ic_delete,
                        label = "Reset most-used history",
                        tint = palette.danger
                    ) {
                        onDismiss()
                        onResetMostUsed()
                    }
                } else if (!isSmart) {
                    ActionMenuRow(
                        iconRes = R.drawable.ic_delete,
                        label = if (isLinked) "Delete folder everywhere" else "Delete folder",
                        tint = palette.danger
                    ) {
                        onDismiss()
                        onDeleteEverywhere()
                    }
                }
                if (onRemoveFromRecentSearches != null) {
                    HorizontalDivider(
                        color = palette.divider,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    ActionMenuRow(
                        iconRes = R.drawable.ic_close,
                        label = "Remove from recently searched",
                        tint = palette.warning
                    ) {
                        onDismiss()
                        onRemoveFromRecentSearches()
                    }
                }
            }
        }
    }
}
