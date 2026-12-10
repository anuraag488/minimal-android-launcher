package com.anu.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.ContactInfo
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.RecentSearchItem
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.ui.screens.AppDrawerContent
import com.anu.launcher.ui.theme.LocalLauncherPalette
import kotlin.math.roundToInt

private class AppDrawerWidgetBarOffsetHolder {
    var rootPos: Offset = Offset.Zero
}

/**
 * Resizable built-in Home Screen App Drawer widget.
 * Uses the exact same [AppDrawerContent] layout, sections, search bar position,
 * A–Z fast-scroll rail, Folders, Notifications, Most Used, Recently Searched,
 * and unified grid as the full App Drawer.
 */
@Composable
fun BuiltInAppDrawerCard(
    item: HomeItem.AppDrawerWidget,
    pageIndex: Int,
    state: LauncherState,
    allApps: List<AppInfo>,
    appsByKey: Map<String, AppInfo>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    appShortcutSearchResults: List<AvailableAppShortcutItem> = emptyList(),
    contactSearchResults: List<ContactInfo> = emptyList(),
    hasContactsPermission: Boolean = false,
    notifications: List<ActiveNotificationItem>,
    refreshKey: Int = 0,
    isResizing: Boolean,
    cornerRadiusDp: Int = 20,
    removeOuterPadding: Boolean = false,
    draggedAppKey: String? = null,
    draggedShortcutId: String? = null,
    draggedContactLookupKey: String? = null,
    hoverTarget: HoverTarget? = null,
    maxSubColumns: Int,
    maxSubRows: Int,
    subCellWidthPx: Float,
    subCellHeightPx: Float,
    onSearchQueryChangedForLiveSearch: (String) -> Unit = {},
    onRegisterDrawerBounds: (key: String, rect: Rect) -> Unit = { _, _ -> },
    onUnregisterDrawerBounds: (key: String) -> Unit = {},
    onCreateDrawerFolder: () -> Unit = {},
    onAddDrawerShortcut: () -> Unit = {},
    onAddDrawerContact: () -> Unit = {},
    onCreateContact: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onBackupLayout: () -> Unit = {},
    onRestoreLayout: () -> Unit = {},
    onRequestContactsPermission: () -> Unit = {},
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit = {},
    onLaunchAvailableShortcut: (AvailableAppShortcutItem) -> Unit = {},
    onPinAvailableShortcut: (AvailableAppShortcutItem) -> Unit = {},
    onOpenContact: (CachedContact) -> Unit = {},
    onDialContact: (CachedContact) -> Unit = {},
    onMessageContact: (CachedContact) -> Unit = {},
    onLongPressContact: (CachedContact) -> Unit = {},
    onFolderClick: (LauncherFolder) -> Unit,
    onLongPressRecentSearchItem: (RecentSearchItem, Rect?) -> Unit = { _, _ -> },
    onClearRecentSearches: () -> Unit = {},
    onRecordRecentSearch: (RecentSearchItem) -> Unit = {},
    onRecordRecentContact: (CachedContact) -> Unit = {},
    onStartItemDrag: (DragPayload, Offset) -> Unit = { _, _ -> },
    onItemDragDelta: (Offset) -> Unit = {},
    onEndItemDrag: (wasShortLongPress: Boolean) -> Unit = {},
    onCancelItemDrag: () -> Unit = {},
    onLongPressCard: () -> Unit,
    onFinishResize: () -> Unit,
    onResizeSpan: (newColSpan: Int, newRowSpan: Int) -> Unit,
    onResizeRect: (GridRect) -> Boolean,
    onRemoveCard: () -> Unit,
    onStartDrag: (DragPayload.HomeAppDrawerWidget, Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onEndDrag: () -> Unit,
    onCancelDrag: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val barPosHolder = remember(item.id) { AppDrawerWidgetBarOffsetHolder() }
    val latestItem by rememberUpdatedState(item)
    val latestPage by rememberUpdatedState(pageIndex)
    val latestStartDrag by rememberUpdatedState(onStartDrag)
    val latestDragDelta by rememberUpdatedState(onDragDelta)
    val latestEndDrag by rememberUpdatedState(onEndDrag)
    val latestCancelDrag by rememberUpdatedState(onCancelDrag)

    var query by remember(item.id) { mutableStateOf("") }
    var selectedAzLetter by remember(item.id) { mutableStateOf<String?>(null) }

    val safeRadiusDp = cornerRadiusDp.coerceIn(0, 32)
    val outerShape = RoundedCornerShape(safeRadiusDp.dp)
    val headerBarRadius = (safeRadiusDp * 0.6f).roundToInt().coerceIn(0, safeRadiusDp).dp

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (isResizing) 9.dp else if (removeOuterPadding) 0.dp else 4.dp)
                .clip(outerShape)
                .background(if (isResizing) palette.dialogSurface else palette.drawerBackground)
                .border(
                    width = if (isResizing) 2.dp else 1.dp,
                    color = if (isResizing) palette.primary else palette.borderSubtle,
                    shape = outerShape
                )
        ) {
            if (isResizing) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, top = 11.dp)
                        .onGloballyPositioned { barPosHolder.rootPos = it.positionInRoot() }
                        .clip(RoundedCornerShape(headerBarRadius))
                        .background(palette.cardSurfaceElevated)
                        .pointerInput(item.id) {
                            detectDragGestures(
                                onDragStart = { localOffset ->
                                    val cur = latestItem
                                    latestStartDrag(
                                        DragPayload.HomeAppDrawerWidget(
                                            itemId = cur.id,
                                            colSpan = cur.colSpan,
                                            rowSpan = cur.rowSpan,
                                            sourcePageIndex = latestPage
                                        ),
                                        barPosHolder.rootPos + localOffset
                                    )
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    latestDragDelta(dragAmount)
                                },
                                onDragEnd = { latestEndDrag() },
                                onDragCancel = { latestCancelDrag() }
                            )
                        }
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(R.drawable.ic_drag_handle),
                            contentDescription = "Drag to move",
                            tint = palette.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${HomeGridConfig.formatSubSpan(item.colSpan)}×${HomeGridConfig.formatSubSpan(item.rowSpan)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SubGridNudgePill("W−") { onResizeSpan(item.colSpan - 1, item.rowSpan) }
                        SubGridNudgePill("W+") { onResizeSpan(item.colSpan + 1, item.rowSpan) }
                        SubGridNudgePill("H−") { onResizeSpan(item.colSpan, item.rowSpan - 1) }
                        SubGridNudgePill("H+") { onResizeSpan(item.colSpan, item.rowSpan + 1) }
                        IconButton(onClick = onRemoveCard, modifier = Modifier.size(26.dp)) {
                            Icon(
                                painter = painterResource(R.drawable.ic_delete),
                                contentDescription = "Remove App Drawer widget",
                                tint = palette.danger,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(onClick = onFinishResize, modifier = Modifier.size(28.dp)) {
                            Icon(
                                painter = painterResource(R.drawable.ic_check),
                                contentDescription = "Done",
                                tint = palette.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            AppDrawerContent(
                state = state,
                allApps = allApps,
                appsByKey = appsByKey,
                shortcutIcons = shortcutIcons,
                cachedContactPhotos = cachedContactPhotos,
                appShortcutSearchResults = appShortcutSearchResults,
                contactSearchResults = contactSearchResults,
                hasContactsPermission = hasContactsPermission,
                notifications = notifications,
                searchQuery = query,
                selectedAzLetter = selectedAzLetter,
                autoFocusSearch = false,
                refreshKey = refreshKey,
                embeddedInWidget = true,
                isDraggingOverHome = false,
                isDraggingDrawerAppInDrawer = false,
                draggedAppKey = draggedAppKey,
                draggedShortcutId = draggedShortcutId,
                draggedContactLookupKey = draggedContactLookupKey,
                hoverTarget = hoverTarget,
                onRegisterDrawerBounds = onRegisterDrawerBounds,
                onUnregisterDrawerBounds = onUnregisterDrawerBounds,
                onSearchQueryChange = { q ->
                    query = q
                    if (q.isNotBlank()) selectedAzLetter = null
                    onSearchQueryChangedForLiveSearch(q)
                },
                onSelectAzLetter = { selectedAzLetter = it },
                onCreateDrawerFolder = onCreateDrawerFolder,
                onAddDrawerShortcut = onAddDrawerShortcut,
                onAddDrawerContact = onAddDrawerContact,
                onCreateContact = onCreateContact,
                onOpenSettings = onOpenSettings,
                onBackupLayout = onBackupLayout,
                onRestoreLayout = onRestoreLayout,
                onRequestContactsPermission = onRequestContactsPermission,
                onLaunchApp = { app ->
                    if (query.isNotBlank()) {
                        onRecordRecentSearch(RecentSearchItem.App(app.key))
                    }
                    query = ""
                    onSearchQueryChangedForLiveSearch("")
                    onLaunchApp(app)
                },
                onLaunchPinnedShortcut = { sc ->
                    if (query.isNotBlank()) {
                        onRecordRecentSearch(RecentSearchItem.Shortcut(sc.id))
                    }
                    query = ""
                    onSearchQueryChangedForLiveSearch("")
                    onLaunchPinnedShortcut(sc)
                },
                onLaunchAvailableShortcut = { scItem ->
                    query = ""
                    onSearchQueryChangedForLiveSearch("")
                    onLaunchAvailableShortcut(scItem)
                },
                onPinAvailableShortcut = onPinAvailableShortcut,
                onOpenContact = { contact ->
                    if (query.isNotBlank()) {
                        onRecordRecentContact(contact)
                    }
                    query = ""
                    onSearchQueryChangedForLiveSearch("")
                    onOpenContact(contact)
                },
                onDialContact = { contact ->
                    if (query.isNotBlank()) {
                        onRecordRecentContact(contact)
                    }
                    query = ""
                    onSearchQueryChangedForLiveSearch("")
                    onDialContact(contact)
                },
                onMessageContact = { contact ->
                    if (query.isNotBlank()) {
                        onRecordRecentContact(contact)
                    }
                    query = ""
                    onSearchQueryChangedForLiveSearch("")
                    onMessageContact(contact)
                },
                onLongPressContact = onLongPressContact,
                onFolderClick = { folder ->
                    if (query.isNotBlank()) {
                        onRecordRecentSearch(RecentSearchItem.Folder(folder.id))
                    }
                    onFolderClick(folder)
                },
                onLongPressRecentSearchItem = onLongPressRecentSearchItem,
                onClearRecentSearches = onClearRecentSearches,
                onStartDrag = onStartItemDrag,
                onDragDelta = onItemDragDelta,
                onEndDrag = onEndItemDrag,
                onCancelDrag = onCancelItemDrag,
                onLongPressEmptyArea = onLongPressCard,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
        }

        if (isResizing) {
            WidgetResizeHandlesOverlay(
                itemId = item.id,
                currentRect = item.gridRect(),
                minColSpan = 3,
                minRowSpan = 2,
                maxSubColumns = maxSubColumns,
                maxSubRows = maxSubRows,
                subCellWidthPx = subCellWidthPx,
                subCellHeightPx = subCellHeightPx,
                onResizeRect = onResizeRect
            )
        }
    }
}
