package com.anu.launcher

import android.appwidget.AppWidgetManager
import android.content.pm.LauncherApps
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.util.Base64
import android.util.DisplayMetrics
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.toImageBitmap
import com.anu.launcher.data.toShapedIconBitmap
import com.anu.launcher.model.ActiveDrag
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.DrawerHiddenItemKeys
import com.anu.launcher.model.DrawerPinnedItemKeys
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.MostUsedKeys
import com.anu.launcher.model.PinDestination
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.WidgetDestination
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.ui.components.AppLongPressMenuOverlay
import com.anu.launcher.ui.components.AllNotificationsPreviewDialog
import com.anu.launcher.ui.components.AppNotificationsPreviewDialog
import com.anu.launcher.ui.components.ConfirmDeleteItemDialog
import com.anu.launcher.ui.components.ConfirmExternalPinDialog
import com.anu.launcher.ui.components.ContactAvatarIcon
import com.anu.launcher.ui.components.ContactOptionsOverlay
import com.anu.launcher.ui.components.ContactPickerDialog
import com.anu.launcher.ui.components.DrawerItemPickerDialog
import com.anu.launcher.ui.components.DragFloatingPreview
import com.anu.launcher.ui.components.FolderOpenOverlay
import com.anu.launcher.ui.components.FolderOptionsOverlay
import com.anu.launcher.ui.components.FolderPreviewIcon
import com.anu.launcher.ui.components.FolderSettingsDialog
import com.anu.launcher.ui.components.PickExistingFolderDialog
import com.anu.launcher.ui.components.HomeBackgroundMenuDialog
import com.anu.launcher.service.LegacyPinShortcutHub
import com.anu.launcher.service.LegacyShortcutRequest
import com.anu.launcher.ui.components.LauncherBuiltinShortcutOption
import com.anu.launcher.ui.components.LauncherBuiltinWidgetOption
import com.anu.launcher.ui.components.LauncherSettingsDialog
import com.anu.launcher.ui.components.NotificationUiRuntimeStore
import com.anu.launcher.ui.components.NotificationRuleEditorDialog
import com.anu.launcher.ui.components.NotificationRuleEditorSeed
import com.anu.launcher.ui.components.NotificationRulesDialog
import com.anu.launcher.ui.components.PinnedShortcutIcon
import com.anu.launcher.ui.components.PinnedShortcutOptionsOverlay
import com.anu.launcher.ui.components.PickFolderForWidgetDialog
import com.anu.launcher.ui.components.RenameFolderDialog
import com.anu.launcher.ui.components.ReorderPinnedDrawerItemsDialog
import com.anu.launcher.ui.components.ShortcutPickerDialog
import com.anu.launcher.ui.components.WeatherConfigDialog
import com.anu.launcher.ui.components.WidgetPickerDialog
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.widget.LauncherAppWidgetHost
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
internal fun BoxScope.LauncherDragChromeOverlay(
    ui: LauncherUiState,
    launcherState: LauncherState,
    currentPageIndex: Int,
    hoverTarget: HoverTarget?,
    appsByKey: Map<String, AppInfo>,
    notifiedAppKeys: List<String>,
    resumeTick: Int
) {
    val palette = LocalLauncherPalette.current
    val drag = ui.activeDrag ?: return

    val isDrawerToHomeDrag = drag.isOverHomeCanvas && (
        drag.payload is DragPayload.DrawerFolder ||
            drag.payload is DragPayload.DrawerApp ||
            drag.payload is DragPayload.DrawerShortcut ||
            drag.payload is DragPayload.DrawerContact
        )
    val isFolderToHomeDrag = drag.isDraggingOutOfFolder && drag.isOverHomeCanvas
    val isHomeItemDrag = drag.payload is DragPayload.HomeApp ||
        drag.payload is DragPayload.HomeFolder ||
        drag.payload is DragPayload.HomeWidget ||
        drag.payload is DragPayload.HomeNotificationCard ||
        drag.payload is DragPayload.HomeAppDrawerWidget ||
        drag.payload is DragPayload.HomePinnedShortcut ||
        drag.payload is DragPayload.HomeContact

    if (drag.hasEnteredDragMode && (isHomeItemDrag || isFolderToHomeDrag || isDrawerToHomeDrag)) {
        val pageCount = launcherState.pages.size
        val canAddLeft = pageCount < 8 && launcherState.pages.firstOrNull()?.items?.isNotEmpty() == true
        val canAddRight = pageCount < 8 && launcherState.pages.lastOrNull()?.items?.isNotEmpty() == true

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { coords ->
                        ui.topActionRowBottomY = coords.boundsInRoot().bottom
                    },
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
            ) {
                when {
                    isDrawerToHomeDrag -> {
                        val isCancelling = hoverTarget == HoverTarget.BottomCancelZone
                        TopDropZonePill(
                            iconRes = R.drawable.ic_close,
                            label = if (isCancelling) "Release to cancel" else "Cancel",
                            isActive = isCancelling,
                            activeColor = palette.dangerContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    isFolderToHomeDrag -> {
                        val isCancelling = hoverTarget == HoverTarget.BottomCancelZone
                        TopDropZonePill(
                            iconRes = R.drawable.ic_delete,
                            label = "Remove",
                            isActive = hoverTarget == HoverTarget.TopRemoveZone,
                            activeColor = Color(0xDDDC2626),
                            modifier = Modifier.weight(1f)
                        )
                        TopDropZonePill(
                            iconRes = R.drawable.ic_close,
                            label = if (isCancelling) "Release to cancel" else "Cancel",
                            isActive = isCancelling,
                            activeColor = palette.dangerContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    else -> {
                        TopDropZonePill(
                            iconRes = R.drawable.ic_close,
                            label = "Remove",
                            isActive = hoverTarget == HoverTarget.TopRemoveZone,
                            activeColor = Color(0xDDDC2626),
                            modifier = Modifier.weight(1f)
                        )
                        if (drag.payload is DragPayload.HomeApp) {
                            TopDropZonePill(
                                iconRes = R.drawable.ic_delete,
                                label = "Uninstall",
                                isActive = hoverTarget == HoverTarget.TopUninstallZone,
                                activeColor = Color(0xDDB91C1C),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Interactive Page Drop Bar: drop on a page pill to move directly, or hover 0.3s to flip pages
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.dialogSurface.copy(alpha = 0.94f))
                    .border(1.dp, palette.borderSubtle, RoundedCornerShape(999.dp))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DisposableEffect(canAddLeft, canAddRight, pageCount) {
                    if (!canAddLeft) ui.topPagePillBounds.remove("new_left")
                    if (!canAddRight) ui.topPagePillBounds.remove("new_right")
                    ui.topPagePillBounds.keys.toList().forEach { key ->
                        if (key.startsWith("page:")) {
                            val idx = key.removePrefix("page:").toIntOrNull()
                            if (idx == null || idx !in 0 until pageCount) {
                                ui.topPagePillBounds.remove(key)
                            }
                        }
                    }
                    onDispose {}
                }

                if (canAddLeft) {
                    val isHoveredLeft = hoverTarget == HoverTarget.TopNewPageDropZone(atLeft = true)
                    TopPageDropPill(
                        label = "+",
                        isCurrent = false,
                        isHovered = isHoveredLeft,
                        modifier = Modifier.onGloballyPositioned { coords ->
                            ui.topPagePillBounds["new_left"] = coords.boundsInRoot()
                        }
                    )
                }

                for (idx in 0 until pageCount) {
                    val isHoveredPage = hoverTarget == HoverTarget.TopPageDropZone(idx)
                    TopPageDropPill(
                        label = "P${idx + 1}",
                        isCurrent = idx == currentPageIndex,
                        isHovered = isHoveredPage,
                        modifier = Modifier.onGloballyPositioned { coords ->
                            ui.topPagePillBounds["page:$idx"] = coords.boundsInRoot()
                        }
                    )
                }

                if (canAddRight) {
                    val isHoveredRight = hoverTarget == HoverTarget.TopNewPageDropZone(atLeft = false)
                    TopPageDropPill(
                        label = "+",
                        isCurrent = false,
                        isHovered = isHoveredRight,
                        modifier = Modifier.onGloballyPositioned { coords ->
                            ui.topPagePillBounds["new_right"] = coords.boundsInRoot()
                        }
                    )
                }
            }
        }
    }

    if (drag.hasEnteredDragMode) {
        val foldersWithSmart = remember(launcherState.folders, launcherState.appUsageStats, appsByKey, notifiedAppKeys, resumeTick) {
            buildMap {
                putAll(launcherState.folders)
                launcherState.resolveFolder(SmartFolders.MOST_USED_ID, appsByKey.keys)?.let { put(it.id, it) }
                launcherState.resolveFolder(
                    SmartFolders.NOTIFICATIONS_ID,
                    appsByKey.keys,
                    notifiedAppKeys = notifiedAppKeys
                )?.let { put(it.id, it) }
            }
        }
        DragFloatingPreview(
            payload = drag.payload,
            hoverTarget = hoverTarget,
            folders = foldersWithSmart,
            appsByKey = appsByKey,
            pinnedShortcuts = launcherState.pinnedShortcuts,
            shortcutIcons = ui.shortcutIcons,
            cachedContacts = launcherState.cachedContacts,
            cachedContactPhotos = ui.cachedContactPhotos,
            iconShape = launcherState.settings.iconShape,
            modifier = Modifier.offset {
                IntOffset(
                    x = (drag.currentPosition.x - 170f).roundToInt().coerceAtLeast(16),
                    y = (drag.currentPosition.y - 125f).roundToInt().coerceAtLeast(16)
                )
            }
        )
    }
}

@Composable
internal fun LauncherInWindowOverlays(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    resolveDragThresholdPx: (DragPayload) -> Float,
    currentPageIndex: Int,
    getTopZoneHeightPx: () -> Float,
    notifiedAppKeys: List<String>,
    hasNotificationAccess: Boolean,
    hasLockAccessibility: Boolean,
    resumeTick: Int,
    callbacks: LauncherActivityCallbacks,
    onLaunchOrPreviewApp: (AppInfo) -> Unit,
    onEndDrag: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val launcherState = stateHolder.state
    val isLongPressHeld = ui.activeDrag != null && ui.activeDrag?.hasEnteredDragMode != true
    val createFolderForPicker: (String, FolderLocation) -> LauncherFolder = { name, location ->
        if (location == FolderLocation.DRAWER) {
            stateHolder.createDrawerFolder(name, emptyList())
        } else {
            stateHolder.createHomeFolder(name, emptyList(), currentPageIndex)
        }
    }

    // In-window Open Folder overlay
    ui.openFolderTarget?.let { target ->
        val folder = launcherState.resolveFolder(
            folderId = target.folderId,
            availableAppKeys = appsByKey.keys,
            notifiedAppKeys = notifiedAppKeys
        )
        if (folder == null) {
            ui.openFolderTarget = null
        } else {
            val isLinked = launcherState.isFolderLinked(folder.id)
            val isSmart = SmartFolders.isSmartFolder(folder.id)
            val isMostUsedSmart = SmartFolders.isMostUsedFolder(folder.id)
            val isNotifSmart = SmartFolders.isNotificationsFolder(folder.id)
            val smartEntries = remember(
                isSmart,
                launcherState.appUsageStats,
                launcherState.pinnedShortcuts,
                launcherState.cachedContacts,
                launcherState.settings.mostUsedIncludeApps,
                launcherState.settings.mostUsedIncludeShortcuts,
                launcherState.settings.mostUsedIncludeContacts,
                launcherState.settings.mostUsedFolderLimit,
                appsByKey,
                resumeTick
            ) {
                if (isMostUsedSmart) {
                    launcherState.topMostUsedEntries(
                        limit = launcherState.settings.mostUsedFolderLimit,
                        availableAppKeys = appsByKey.keys
                    )
                } else {
                    emptyList()
                }
            }
            val heldFolderTileKey = when (val p = ui.activeDrag?.payload) {
                is DragPayload.FolderApp -> "folder_app:${p.folderId}:${p.appKey}"
                is DragPayload.FolderShortcut -> "folder_sc:${p.folderId}:${p.shortcutId}"
                is DragPayload.FolderContact -> "folder_contact:${p.folderId}:${p.lookupKey}"
                is DragPayload.FolderSubfolder -> "folder_sub:${p.parentFolderId}:${p.childFolderId}"
                else -> null
            }
            val parentFolderName = target.parentFolderId?.let { launcherState.folders[it]?.name }
            FolderOpenOverlay(
                folder = folder,
                launcherState = launcherState,
                isLinked = isLinked,
                location = target.location,
                parentFolderName = parentFolderName,
                onNavigateBackToParent = if (ui.openFolderStack.size > 1) {
                    { ui.popFolder() }
                } else {
                    null
                },
                isDraggingOutOfFolder = ui.activeDrag?.isDraggingOutOfFolder == true,
                heldFolderTileKey = heldFolderTileKey,
                anchorRect = target.anchorRect,
                touchPosition = target.touchPosition,
                smartMostUsedEntries = smartEntries,
                showFolderSections = launcherState.settings.showFolderSections,
                showSmartFolderSections = launcherState.settings.showMostUsedFolderSections,
                defaultFolderColumns = launcherState.settings.folderColumns,
                defaultFolderRows = launcherState.settings.folderRows,
                defaultFolderSortMode = launcherState.settings.folderSortMode,
                iconSizePercent = launcherState.settings.iconSizePercent,
                iconShape = launcherState.settings.iconShape,
                appsByKey = appsByKey,
                appIconByPackage = appIconByPackage,
                pinnedShortcuts = launcherState.pinnedShortcuts,
                shortcutIcons = ui.shortcutIcons,
                cachedContacts = launcherState.cachedContacts,
                cachedContactPhotos = ui.cachedContactPhotos,
                appWidgetHost = appWidgetHost,
                appWidgetManager = appWidgetManager,
                initialReorderMode = ui.pendingReorderFolderId == folder.id,
                onReorderModeConsumed = {
                    if (ui.pendingReorderFolderId == folder.id) ui.pendingReorderFolderId = null
                },
                onDismiss = { ui.openFolderTarget = null },
                onLaunchApp = { app ->
                    onLaunchOrPreviewApp(app)
                },
                onLaunchPinnedShortcut = { sc ->
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    stateHolder.recordShortcutLaunch(sc.id)
                    when {
                        LauncherBuiltinShortcuts.isLockScreen(sc) -> callbacks.onLockScreen()
                        LauncherBuiltinShortcuts.isAllNotifications(sc) -> {
                            ui.openFolderTarget = null
                            ui.isAllNotificationsDialogOpen = true
                        }
                        else -> callbacks.onLaunchPinnedShortcut(sc)
                    }
                },
                onOpenContact = { contact ->
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    stateHolder.recordContactInteraction(contact)
                    callbacks.onOpenContact(contact)
                },
                onOpenSubfolder = { sub ->
                    ui.pushNestedFolder(sub.id)
                },
                onStartFolderDrag = { payload, startPos ->
                    ui.dismissImmediateOverlays()
                    if (launcherState.settings.lockLayoutEditing) {
                        ui.showImmediateLongPressOverlay(payload, stateHolder, appsByKey, startPos)
                    } else {
                        ui.activeDrag = ActiveDrag(payload = payload, currentPosition = startPos, dragThresholdPx = resolveDragThresholdPx(payload))
                    }
                },
                onFolderDragDelta = { delta ->
                    ui.activeDrag = ui.activeDrag?.let { current ->
                        val nextPos = current.currentPosition + delta
                        val nextDist = current.totalDistancePx + delta.getDistance()
                        val p = current.payload
                        val isDrawerFolderItem =
                            (p is DragPayload.FolderApp && p.fromLocation == FolderLocation.DRAWER) ||
                                (p is DragPayload.FolderShortcut && p.fromLocation == FolderLocation.DRAWER) ||
                                (p is DragPayload.FolderContact && p.fromLocation == FolderLocation.DRAWER) ||
                                (p is DragPayload.FolderSubfolder && p.fromLocation == FolderLocation.DRAWER)
                        val shouldPromote = current.promotedToHome ||
                            (isDrawerFolderItem && nextDist >= current.dragThresholdPx && nextPos.y < getTopZoneHeightPx())
                        current.copy(
                            currentPosition = nextPos,
                            totalDistancePx = nextDist,
                            promotedToHome = shouldPromote
                        )
                    }
                },
                onEndFolderDrag = onEndDrag,
                onCancelFolderDrag = { ui.activeDrag = null },
                onRenameClick = { ui.renameFolderId = folder.id },
                onManageAppsClick = { ui.manageAppsFolderId = folder.id },
                onCreateSubfolderClick = if (!isSmart) {
                    { ui.creatingSubfolderParentId = folder.id }
                } else {
                    null
                },
                onFolderSettingsClick = { ui.folderSettingsFolderId = folder.id },
                onUpdateCustomOrder = { tokens -> stateHolder.updateFolderCustomOrder(folder.id, tokens) },
                onAddWidgetClick = { ui.widgetPickerDestination = WidgetDestination.FolderTarget(folder.id) },
                defaultWidgetPaddingDp = launcherState.settings.widgetPaddingDp,
                onResizeFolderWidget = { fwId, deltaDp -> stateHolder.resizeFolderWidget(folder.id, fwId, deltaDp) },
                onOpenFolderWidgetSettings = { appWidgetId -> callbacks.onOpenWidgetSettings(appWidgetId) },
                onToggleFolderWidgetPadding = { fwId -> stateHolder.toggleFolderWidgetPadding(folder.id, fwId) },
                onMoveFolderWidgetToHome = { fwId ->
                    if (stateHolder.moveFolderWidgetToHome(folder.id, fwId, currentPageIndex)) {
                        ui.openFolderTarget = null
                        ui.isDrawerOpen = false
                        callbacks.onShowToast("Moved widget to Page ${currentPageIndex + 1}")
                    }
                },
                onRebindFolderWidget = { fw ->
                    fw.providerComponent?.let { comp ->
                        callbacks.onRequestRebindWidget(
                            comp,
                            WidgetDestination.RebindFolderWidget(folder.id, fw.id)
                        )
                    }
                },
                onRemoveFolderWidget = { fwId -> stateHolder.removeWidgetFromFolder(folder.id, fwId) },
                onLinkToggle = {
                    if (target.location == FolderLocation.DRAWER) {
                        if (stateHolder.linkFolderToHome(folder.id, currentPageIndex)) {
                            callbacks.onShowToast("Pinned '${folder.name}' to Home Screen")
                        }
                    } else {
                        if (stateHolder.linkFolderToDrawer(folder.id)) {
                            callbacks.onShowToast("Shown '${folder.name}' in App Drawer")
                        }
                    }
                },
                onDeleteOrUnlinkClick = {
                    if (isLinked || isSmart) {
                        ui.openFolderTarget = null
                        if (target.location == FolderLocation.HOME) {
                            stateHolder.unlinkFolderFromHome(folder.id)
                            callbacks.onShowToast("Removed '${folder.name}' from Home")
                        } else {
                            stateHolder.unlinkFolderFromDrawer(folder.id)
                            callbacks.onShowToast("Hidden '${folder.name}' from Drawer")
                        }
                    } else {
                        ui.pendingDeleteFolderId = folder.id
                    }
                },
                onDeleteEverywhereClick = if (!isSmart) {
                    {
                        ui.pendingDeleteFolderId = folder.id
                    }
                } else {
                    null
                },
                onResetMostUsedClick = if (isMostUsedSmart) {
                    {
                        stateHolder.clearAppLaunchCounts()
                        callbacks.onShowToast("Most-used history cleared")
                    }
                } else {
                    null
                },
                hasNotificationAccess = hasNotificationAccess,
                onPreviewAllNotificationsClick = if (isNotifSmart) {
                    {
                        ui.openFolderTarget = null
                        ui.isDrawerOpen = false
                        ui.drawerAutoFocusSearch = false
                        ui.isAllNotificationsDialogOpen = true
                    }
                } else {
                    null
                },
                onClearAllNotificationsClick = if (isNotifSmart) {
                    {
                        NotificationHub.clearAllClearable()
                        callbacks.onShowToast("Cleared notifications")
                    }
                } else {
                    null
                },
                onRequestNotificationAccessClick = if (isNotifSmart) {
                    callbacks.onOpenNotificationAccessSettings
                } else {
                    null
                }
            )
        }
    }

    // In-window App Long-Press overlay
    ui.appMenuTarget?.let { target ->
        val currentFolder = target.folderId?.let { launcherState.folders[it] }
        AppLongPressMenuOverlay(
            app = target.app,
            shortcuts = ui.appMenuShortcuts,
            createShortcuts = ui.appMenuCreateShortcuts,
            appWidgets = ui.appMenuWidgets,
            hasShortcutPermission = ui.hasShortcutPermission,
            isOnHomeContext = target.homeItemId != null,
            inUserFolderName = currentFolder?.name,
            isPointerStillDown = isLongPressHeld,
            anchorRect = target.anchorRect,
            folders = launcherState.folders.values.sortedBy { it.name.lowercase() },
            defaultFolderLocation = if (target.homeItemId != null) FolderLocation.HOME else if (ui.isDrawerOpen) FolderLocation.DRAWER else FolderLocation.HOME,
            onCreateFolder = createFolderForPicker,
            onDismiss = { ui.appMenuTarget = null },
            onLaunchShortcut = { shortcut ->
                val cachedShortcut = AppRepository.buildPinnedShortcutFromShortcutInfo(context, shortcut.shortcutInfo)
                stateHolder.recordAppShortcutLaunch(cachedShortcut)
                ui.openFolderTarget = null
                ui.isDrawerOpen = false
                callbacks.onLaunchShortcut(shortcut)
            },
            onPinShortcutToHome = { shortcut ->
                val pinned = AppRepository.buildPinnedShortcutFromShortcutInfo(context, shortcut.shortcutInfo)
                stateHolder.addPinnedShortcutToHome(pinned, currentPageIndex)
                syncPinnedShortcutsForPkg(context, stateHolder, pinned.packageName)
                callbacks.onShowToast("Pinned '${pinned.label}' to Page ${currentPageIndex + 1}")
            },
            onPinShortcutToDrawer = { shortcut ->
                val pinned = AppRepository.buildPinnedShortcutFromShortcutInfo(context, shortcut.shortcutInfo)
                val added = stateHolder.addPinnedShortcutToDrawer(pinned)
                syncPinnedShortcutsForPkg(context, stateHolder, pinned.packageName)
                callbacks.onShowToast(
                    if (added) "Added '${pinned.label}' to App Drawer"
                    else "'${pinned.label}' is already in App Drawer"
                )
            },
            onPinShortcutToFolder = { shortcut, folderId ->
                val pinned = AppRepository.buildPinnedShortcutFromShortcutInfo(context, shortcut.shortcutInfo)
                if (stateHolder.addPinnedShortcutToFolder(pinned, folderId)) {
                    syncPinnedShortcutsForPkg(context, stateHolder, pinned.packageName)
                    val fName = stateHolder.state.folders[folderId]?.name ?: "folder"
                    callbacks.onShowToast("Added '${pinned.label}' to $fName")
                }
            },
            onPinOrRemoveHome = {
                if (target.homeItemId != null) {
                    stateHolder.removeHomeItem(target.homeItemId)
                } else {
                    val added = stateHolder.addAppToHome(target.app.key, currentPageIndex)
                    callbacks.onShowToast(
                        if (added) "Pinned '${target.app.label}' to Page ${currentPageIndex + 1}"
                        else "'${target.app.label}' is already on this page"
                    )
                }
            },
            onRemoveFromCurrentFolder = if (currentFolder != null) {
                {
                    stateHolder.removeAppFromFolder(currentFolder.id, target.app.key)
                    callbacks.onShowToast("Removed from ${currentFolder.name}")
                }
            } else {
                null
            },
            onAddToFolder = { folderId ->
                stateHolder.addAppToFolder(folderId, target.app.key)
                val folderName = stateHolder.state.folders[folderId]?.name ?: "folder"
                callbacks.onShowToast("Added to $folderName")
            },
            onCreateShortcut = { item, destination ->
                if (destination is PinDestination.HomePageTarget) {
                    ui.openFolderTarget = null
                    ui.isDrawerOpen = false
                    ui.drawerSearchQuery = ""
                }
                callbacks.onRequestCreateShortcutActivity(item, destination)
            },
            onAddWidgetToHome = { widgetItem ->
                ui.openFolderTarget = null
                ui.isDrawerOpen = false
                ui.drawerSearchQuery = ""
                callbacks.onRequestAddWidget(widgetItem, WidgetDestination.HomePageTarget(currentPageIndex))
            },
            onAddWidgetToFolder = { widgetItem, folderId ->
                callbacks.onRequestAddWidget(widgetItem, WidgetDestination.FolderTarget(folderId))
            },
            currentPageIndex = currentPageIndex,
            onAppInfo = { callbacks.onOpenAppInfo(target.app) },
            onUninstall = { callbacks.onUninstallApp(target.app) },
            isPinnedInDrawer = launcherState.isAppPinnedInDrawer(target.app.key),
            onTogglePinInDrawer = if (target.isInDrawer) {
                {
                    val pinned = stateHolder.togglePinAppInDrawer(target.app.key)
                    callbacks.onShowToast(
                        if (pinned) "Pinned '${target.app.label}' in App Drawer"
                        else "Unpinned '${target.app.label}' from App Drawer"
                    )
                }
            } else {
                null
            },
            onReorderPinnedItems = if (target.isInDrawer && launcherState.orderedPinnedDrawerItemTokens().size >= 2) {
                { ui.isReorderPinnedDrawerOpen = true }
            } else {
                null
            },
            isHiddenInDrawer = launcherState.isAppHiddenInDrawer(target.app.key),
            onToggleHideInDrawer = if (target.isInDrawer) {
                {
                    val hidden = stateHolder.toggleHideDrawerItem(DrawerHiddenItemKeys.forApp(target.app.key))
                    callbacks.onShowToast(
                        if (hidden) "Hidden '${target.app.label}' from App Drawer"
                        else "Unhidden '${target.app.label}' in App Drawer"
                    )
                }
            } else {
                null
            },
            onRemoveFromRecentSearches = target.recentSearchItemId?.let { recentId ->
                {
                    stateHolder.removeRecentSearchItem(recentId)
                    callbacks.onShowToast("Removed from recent searches")
                }
            },
            isEditLocked = launcherState.settings.lockLayoutEditing
        )
    }

    // In-window Folder Long-Press overlay
    ui.folderOptionsTarget?.let { target ->
        val folder = launcherState.resolveFolder(
            folderId = target.folderId,
            availableAppKeys = appsByKey.keys,
            notifiedAppKeys = notifiedAppKeys
        )
        if (folder == null) {
            ui.folderOptionsTarget = null
        } else {
            val isSmart = SmartFolders.isSmartFolder(folder.id)
            val isMostUsedSmart = SmartFolders.isMostUsedFolder(folder.id)
            val isNotifSmart = SmartFolders.isNotificationsFolder(folder.id)
            val parentFolder = target.parentFolderId?.let { launcherState.folders[it] }
            FolderOptionsOverlay(
                folder = folder,
                location = target.location,
                isLinked = launcherState.isFolderLinked(folder.id),
                parentFolderName = parentFolder?.name,
                isPointerStillDown = isLongPressHeld,
                anchorRect = target.anchorRect,
                onDismiss = { ui.folderOptionsTarget = null },
                onOpen = {
                    if (target.parentFolderId != null && ui.openFolderTarget?.folderId == target.parentFolderId) {
                        ui.pushNestedFolder(folder.id)
                    } else {
                        ui.openFolderTarget = target
                    }
                },
                onFolderSettings = { ui.folderSettingsFolderId = folder.id },
                onCreateSubfolder = if (!isSmart) {
                    { ui.creatingSubfolderParentId = folder.id }
                } else {
                    null
                },
                onMoveToFolder = if (!isSmart) {
                    { ui.movingFolderToParentId = folder.id }
                } else {
                    null
                },
                onRemoveFromParentFolder = if (parentFolder != null) {
                    {
                        stateHolder.removeChildFolderFromParent(parentFolder.id, folder.id)
                        callbacks.onShowToast("Removed '${folder.name}' from ${parentFolder.name}")
                    }
                } else {
                    null
                },
                onAddWidget = { ui.widgetPickerDestination = WidgetDestination.FolderTarget(folder.id) },
                onRename = { ui.renameFolderId = folder.id },
                onManageApps = { ui.manageAppsFolderId = folder.id },
                onLinkToOther = {
                    if (target.location == FolderLocation.DRAWER) {
                        if (stateHolder.linkFolderToHome(folder.id, currentPageIndex)) {
                            callbacks.onShowToast("Linked '${folder.name}' to Home Screen")
                        }
                    } else {
                        if (stateHolder.linkFolderToDrawer(folder.id)) {
                            callbacks.onShowToast("Linked '${folder.name}' to App Drawer")
                        }
                    }
                },
                onUnlinkCurrent = {
                    if (target.location == FolderLocation.HOME) {
                        stateHolder.unlinkFolderFromHome(folder.id)
                        callbacks.onShowToast("Removed from Home")
                    } else {
                        stateHolder.unlinkFolderFromDrawer(folder.id)
                        callbacks.onShowToast("Hidden from Drawer")
                    }
                },
                onDeleteEverywhere = {
                    ui.pendingDeleteFolderId = folder.id
                },
                onResetMostUsed = if (isMostUsedSmart) {
                    {
                        stateHolder.clearAppLaunchCounts()
                        callbacks.onShowToast("Most-used history cleared")
                    }
                } else {
                    null
                },
                onPreviewAllNotifications = if (isNotifSmart) {
                    {
                        ui.openFolderTarget = null
                        ui.isDrawerOpen = false
                        ui.drawerAutoFocusSearch = false
                        ui.isAllNotificationsDialogOpen = true
                    }
                } else {
                    null
                },
                onClearAllNotifications = if (isNotifSmart && notifiedAppKeys.isNotEmpty()) {
                    {
                        NotificationHub.clearAllClearable()
                        callbacks.onShowToast("Cleared notifications")
                    }
                } else {
                    null
                },
                isHiddenInDrawer = launcherState.isFolderHiddenInDrawer(folder.id),
                onToggleHideInDrawer = if (
                    target.location == FolderLocation.DRAWER &&
                    parentFolder == null &&
                    !isSmart &&
                    folder.id in launcherState.drawerFolderIds
                ) {
                    {
                        val hidden = stateHolder.toggleHideDrawerItem(DrawerHiddenItemKeys.forFolder(folder.id))
                        callbacks.onShowToast(
                            if (hidden) "Hidden '${folder.name}' from App Drawer"
                            else "Unhidden '${folder.name}' in App Drawer"
                        )
                    }
                } else {
                    null
                },
                onRemoveFromRecentSearches = target.recentSearchItemId?.let { recentId ->
                    {
                        stateHolder.removeRecentSearchItem(recentId)
                        callbacks.onShowToast("Removed from recent searches")
                    }
                },
                isEditLocked = launcherState.settings.lockLayoutEditing
            )
        }
    }

    // In-window Pinned Shortcut Long-Press overlay
    ui.shortcutMenuTarget?.let { target ->
        val sc = launcherState.pinnedShortcuts[target.shortcutId]
        if (sc == null) {
            ui.shortcutMenuTarget = null
        } else {
            val parentApp = appsByKey.values.firstOrNull { it.packageName == sc.packageName }
            val parentIcon = appIconByPackage[sc.packageName]
            PinnedShortcutOptionsOverlay(
                shortcut = sc,
                icon = ui.shortcutIcons[sc.id],
                parentAppIcon = parentIcon,
                parentAppLabel = parentApp?.label,
                onOpenParentApp = parentApp?.let { app ->
                    {
                        ui.openFolderTarget = null
                        ui.isDrawerOpen = false
                        stateHolder.recordAppLaunch(app.key)
                        callbacks.onLaunchApp(app)
                    }
                },
                iconShape = launcherState.settings.iconShape,
                isOnHomeContext = target.homeItemId != null,
                isInDrawerContext = target.isInDrawer,
                isAlreadyInDrawer = launcherState.isShortcutInDrawer(sc.id),
                isMostUsedOnly = target.isMostUsedOnly,
                isPointerStillDown = isLongPressHeld,
                anchorRect = target.anchorRect,
                folders = launcherState.folders.values.sortedBy { it.name.lowercase() },
                currentPageIndex = currentPageIndex,
                defaultFolderLocation = if (target.homeItemId != null) FolderLocation.HOME else if (target.isInDrawer || ui.isDrawerOpen) FolderLocation.DRAWER else FolderLocation.HOME,
                onCreateFolder = createFolderForPicker,
                onDismiss = { ui.shortcutMenuTarget = null },
                onOpen = {
                    ui.openFolderTarget = null
                    ui.isDrawerOpen = false
                    stateHolder.recordShortcutLaunch(sc.id)
                    when {
                        LauncherBuiltinShortcuts.isLockScreen(sc) -> callbacks.onLockScreen()
                        LauncherBuiltinShortcuts.isAllNotifications(sc) -> ui.isAllNotificationsDialogOpen = true
                        else -> callbacks.onLaunchPinnedShortcut(sc)
                    }
                },
                onMoveToHome = when {
                    target.folderId != null -> {
                        {
                            if (stateHolder.moveFolderShortcutToHome(target.folderId, sc.id, currentPageIndex)) {
                                ui.openFolderTarget = null
                                ui.isDrawerOpen = false
                                callbacks.onShowToast("Moved '${sc.label}' to Page ${currentPageIndex + 1}")
                            }
                        }
                    }
                    target.isInDrawer || target.isMostUsedOnly -> {
                        {
                            val added = stateHolder.pinDrawerShortcutToHome(sc.id, currentPageIndex)
                            syncPinnedShortcutsForPkg(context, stateHolder, sc.packageName)
                            callbacks.onShowToast(
                                if (added) "Pinned '${sc.label}' to Page ${currentPageIndex + 1}"
                                else "'${sc.label}' is already on this page"
                            )
                        }
                    }
                    else -> null
                },
                onAddToDrawer = if (!target.isInDrawer) {
                    {
                        if (stateHolder.linkPinnedShortcutToDrawer(sc.id)) {
                            syncPinnedShortcutsForPkg(context, stateHolder, sc.packageName)
                            callbacks.onShowToast("Added '${sc.label}' to App Drawer")
                        } else {
                            callbacks.onShowToast("'${sc.label}' is already in App Drawer")
                        }
                    }
                } else {
                    null
                },
                onMoveToFolder = { folderId ->
                    if (stateHolder.dropPinnedShortcutIntoFolder(
                            folderId = folderId,
                            shortcutId = sc.id,
                            draggedHomeItemId = target.homeItemId,
                            removeFromDrawer = target.isInDrawer
                        )
                    ) {
                        syncPinnedShortcutsForPkg(context, stateHolder, sc.packageName)
                        val fName = stateHolder.state.folders[folderId]?.name ?: "folder"
                        callbacks.onShowToast("Moved '${sc.label}' into $fName")
                    }
                },
                onRemove = {
                    val pkg = sc.packageName
                    when {
                        target.homeItemId != null -> {
                            stateHolder.removeHomeItem(target.homeItemId)
                            callbacks.onShowToast("Removed '${sc.label}' from Home")
                        }
                        target.folderId != null -> {
                            stateHolder.removeShortcutFromFolder(target.folderId, sc.id)
                            callbacks.onShowToast("Removed '${sc.label}' from folder")
                        }
                        target.isMostUsedOnly -> {
                            stateHolder.removeFromMostUsed(MostUsedKeys.forShortcut(sc.id))
                            callbacks.onShowToast("Removed '${sc.label}' from Most Used")
                        }
                        target.isInDrawer -> {
                            ui.pendingDeleteShortcutId = sc.id
                        }
                    }
                    if (!target.isInDrawer) {
                        syncPinnedShortcutsForPkg(context, stateHolder, pkg)
                    }
                },
                onDeleteEverywhere = {
                    ui.pendingDeleteShortcutId = sc.id
                },
                isPinnedInDrawer = launcherState.isShortcutPinnedInDrawer(sc.id),
                onTogglePinInDrawer = if (target.isInDrawer) {
                    {
                        val pinned = stateHolder.togglePinShortcutInDrawer(sc.id)
                        callbacks.onShowToast(
                            if (pinned) "Pinned '${sc.label}' in App Drawer"
                            else "Unpinned '${sc.label}' from App Drawer"
                        )
                    }
                } else {
                    null
                },
                onReorderPinnedItems = if (target.isInDrawer && launcherState.orderedPinnedDrawerItemTokens().size >= 2) {
                    { ui.isReorderPinnedDrawerOpen = true }
                } else {
                    null
                },
                isHiddenInDrawer = launcherState.isShortcutHiddenInDrawer(sc.id),
                onToggleHideInDrawer = if (
                    target.isInDrawer &&
                    launcherState.isShortcutInDrawer(sc.id)
                ) {
                    {
                        val hidden = stateHolder.toggleHideDrawerItem(DrawerHiddenItemKeys.forShortcut(sc.id))
                        callbacks.onShowToast(
                            if (hidden) "Hidden '${sc.label}' from App Drawer"
                            else "Unhidden '${sc.label}' in App Drawer"
                        )
                    }
                } else {
                    null
                },
                onRemoveFromRecentSearches = target.recentSearchItemId?.let { recentId ->
                    {
                        stateHolder.removeRecentSearchItem(recentId)
                        callbacks.onShowToast("Removed from recent searches")
                    }
                },
                onOpenAccessibilitySettings = if (LauncherBuiltinShortcuts.isLockScreen(sc) && !hasLockAccessibility) {
                    callbacks.onOpenAccessibilitySettings
                } else {
                    null
                },
                onOpenNotificationAccessSettings = if (LauncherBuiltinShortcuts.isAllNotifications(sc) && !hasNotificationAccess) {
                    callbacks.onOpenNotificationAccessSettings
                } else {
                    null
                },
                isEditLocked = launcherState.settings.lockLayoutEditing
            )
        }
    }

    // In-window Contact Long-Press overlay
    ui.contactMenuTarget?.let { target ->
        val contact = target.contact
        val usageKey = MostUsedKeys.forContact(contact.lookupKey)
        val isInMostUsed = usageKey in launcherState.appUsageStats
        val photo = ui.cachedContactPhotos[contact.lookupKey]
            ?: ui.contactSearchResults.firstOrNull { it.lookupKey == contact.lookupKey }?.photo
        val canRemove = target.homeItemId != null ||
            target.folderId != null ||
            target.isInDrawer ||
            (target.isMostUsedOnly && isInMostUsed) ||
            (!target.isInDrawer && target.homeItemId == null && target.folderId == null && isInMostUsed)

        ContactOptionsOverlay(
            contact = contact,
            photo = photo,
            iconShape = launcherState.settings.iconShape,
            isOnHomeContext = target.homeItemId != null,
            isInDrawerContext = target.isInDrawer,
            isInFolderContext = target.folderId != null,
            isAlreadyInDrawer = launcherState.isContactInDrawer(contact.lookupKey),
            isInMostUsed = isInMostUsed,
            isPointerStillDown = isLongPressHeld,
            anchorRect = target.anchorRect,
            folders = launcherState.folders.values.sortedBy { it.name.lowercase() },
            currentPageIndex = currentPageIndex,
            defaultFolderLocation = if (target.homeItemId != null) FolderLocation.HOME else if (target.isInDrawer || ui.isDrawerOpen) FolderLocation.DRAWER else FolderLocation.HOME,
            onCreateFolder = createFolderForPicker,
            onDismiss = { ui.contactMenuTarget = null },
            onOpenContact = {
                ui.openFolderTarget = null
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                ui.drawerSearchQuery = ""
                stateHolder.recordContactInteraction(contact)
                callbacks.onOpenContact(contact)
            },
            onDial = if (!contact.primaryPhone.isNullOrBlank()) {
                {
                    ui.openFolderTarget = null
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    ui.drawerSearchQuery = ""
                    stateHolder.recordContactInteraction(contact)
                    callbacks.onDialContact(contact.primaryPhone)
                }
            } else {
                null
            },
            onMessage = if (!contact.primaryPhone.isNullOrBlank()) {
                {
                    ui.openFolderTarget = null
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    ui.drawerSearchQuery = ""
                    stateHolder.recordContactInteraction(contact)
                    callbacks.onMessageContact(contact.primaryPhone)
                }
            } else {
                null
            },
            onPinOrMoveToHome = if (target.homeItemId == null) {
                {
                    if (target.folderId != null) {
                        if (stateHolder.moveFolderContactToHome(target.folderId, contact.lookupKey, currentPageIndex)) {
                            ui.openFolderTarget = null
                            ui.isDrawerOpen = false
                            callbacks.onShowToast("Moved '${contact.displayName}' to Page ${currentPageIndex + 1}")
                        } else {
                            callbacks.onShowToast("'${contact.displayName}' is already on this page")
                        }
                    } else {
                        val added = stateHolder.addContactToHome(contact, currentPageIndex)
                        callbacks.onShowToast(
                            if (added) "Pinned '${contact.displayName}' to Page ${currentPageIndex + 1}"
                            else "'${contact.displayName}' is already on this page"
                        )
                    }
                }
            } else {
                null
            },
            onAddToDrawer = if (!target.isInDrawer && !launcherState.isContactInDrawer(contact.lookupKey)) {
                {
                    stateHolder.addContactToDrawer(contact)
                    callbacks.onShowToast("Added '${contact.displayName}' to App Drawer")
                }
            } else {
                null
            },
            onMoveToFolder = { folderId ->
                val moved = if (target.homeItemId != null || target.folderId != null || target.isInDrawer) {
                    stateHolder.dropContactIntoFolder(
                        folderId = folderId,
                        lookupKey = contact.lookupKey,
                        draggedHomeItemId = target.homeItemId,
                        sourceFolderId = target.folderId,
                        removeFromDrawer = target.isInDrawer
                    )
                } else {
                    stateHolder.addContactToFolder(contact, folderId)
                }
                if (moved) {
                    val fName = stateHolder.state.folders[folderId]?.name ?: "folder"
                    callbacks.onShowToast("Added '${contact.displayName}' to $fName")
                }
            },
            onRemove = if (canRemove) {
                {
                    when {
                        target.homeItemId != null -> {
                            stateHolder.removeHomeItem(target.homeItemId)
                            callbacks.onShowToast("Removed '${contact.displayName}' from Home")
                        }
                        target.folderId != null -> {
                            stateHolder.removeContactFromFolder(target.folderId, contact.lookupKey)
                            callbacks.onShowToast("Removed '${contact.displayName}' from folder")
                        }
                        target.isInDrawer -> {
                            ui.pendingDeleteContactLookupKey = contact.lookupKey
                        }
                        isInMostUsed -> {
                            stateHolder.removeFromMostUsed(usageKey)
                            callbacks.onShowToast("Removed '${contact.displayName}' from Most Used")
                        }
                    }
                }
            } else {
                null
            },
            onDeleteEverywhere = if (
                target.homeItemId != null ||
                target.folderId != null ||
                target.isInDrawer ||
                launcherState.isContactInDrawer(contact.lookupKey) ||
                contact.lookupKey in launcherState.cachedContacts
            ) {
                {
                    ui.pendingDeleteContactLookupKey = contact.lookupKey
                }
            } else {
                null
            },
            isHiddenInDrawer = launcherState.isContactHiddenInDrawer(contact.lookupKey),
            onToggleHideInDrawer = if (
                target.homeItemId == null &&
                target.folderId == null &&
                launcherState.isContactInDrawer(contact.lookupKey)
            ) {
                {
                    val hidden = stateHolder.toggleHideDrawerItem(DrawerHiddenItemKeys.forContact(contact.lookupKey))
                    callbacks.onShowToast(
                        if (hidden) "Hidden '${contact.displayName}' from App Drawer"
                        else "Unhidden '${contact.displayName}' in App Drawer"
                    )
                }
            } else {
                null
            },
            onRemoveFromRecentSearches = target.recentSearchItemId?.let { recentId ->
                {
                    stateHolder.removeRecentSearchItem(recentId)
                    callbacks.onShowToast("Removed from recent searches")
                }
            },
            isEditLocked = launcherState.settings.lockLayoutEditing
        )
    }
}

@Composable
internal fun LauncherDialogsHost(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    pagerState: PagerState,
    scope: CoroutineScope,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    currentPageIndex: Int,
    pendingSystemPinRequest: LauncherApps.PinItemRequest?,
    pendingLegacyPinRequest: LegacyShortcutRequest?,
    hasNotificationAccess: Boolean,
    hasLockAccessibility: Boolean,
    hasLocationPermission: Boolean,
    hasContactsPermission: Boolean,
    visibleNotifications: List<ActiveNotificationItem>,
    callbacks: LauncherActivityCallbacks
) {
    val createFolderForPicker: (String, FolderLocation) -> LauncherFolder = { name, location ->
        if (location == FolderLocation.DRAWER) {
            stateHolder.createDrawerFolder(name, emptyList())
        } else {
            stateHolder.createHomeFolder(name, emptyList(), currentPageIndex)
        }
    }

    LauncherPinConfirmDialogsHost(
        ui = ui,
        stateHolder = stateHolder,
        appsByKey = appsByKey,
        appIconByPackage = appIconByPackage,
        currentPageIndex = currentPageIndex,
        pendingSystemPinRequest = pendingSystemPinRequest,
        pendingLegacyPinRequest = pendingLegacyPinRequest,
        createFolderForPicker = createFolderForPicker,
        callbacks = callbacks
    )

    LauncherHomeAndSettingsDialogsHost(
        ui = ui,
        stateHolder = stateHolder,
        pagerState = pagerState,
        scope = scope,
        appsByKey = appsByKey,
        appIconByPackage = appIconByPackage,
        currentPageIndex = currentPageIndex,
        hasNotificationAccess = hasNotificationAccess,
        hasLockAccessibility = hasLockAccessibility,
        hasLocationPermission = hasLocationPermission,
        hasContactsPermission = hasContactsPermission,
        callbacks = callbacks
    )

    LauncherNotificationDialogsHost(
        ui = ui,
        stateHolder = stateHolder,
        hasNotificationAccess = hasNotificationAccess,
        visibleNotifications = visibleNotifications,
        callbacks = callbacks
    )

    LauncherFolderManagementDialogsHost(
        ui = ui,
        stateHolder = stateHolder,
        appsByKey = appsByKey,
        appIconByPackage = appIconByPackage,
        visibleNotifications = visibleNotifications,
        currentPageIndex = currentPageIndex,
        createFolderForPicker = createFolderForPicker,
        callbacks = callbacks
    )

    LauncherItemPickerDialogsHost(
        ui = ui,
        stateHolder = stateHolder,
        appIconByPackage = appIconByPackage,
        hasContactsPermission = hasContactsPermission,
        callbacks = callbacks
    )
}

@Composable
private fun LauncherPinConfirmDialogsHost(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    currentPageIndex: Int,
    pendingSystemPinRequest: LauncherApps.PinItemRequest?,
    pendingLegacyPinRequest: LegacyShortcutRequest?,
    createFolderForPicker: (String, FolderLocation) -> LauncherFolder,
    callbacks: LauncherActivityCallbacks
) {
    val context = LocalContext.current
    val launcherState = stateHolder.state

    ui.pendingDeleteFolderId?.let { folderId ->
        val folder = launcherState.folders[folderId]
        if (folder == null) {
            ui.pendingDeleteFolderId = null
        } else {
            val totalItems = folder.appKeys.size +
                folder.shortcutIds.size +
                folder.contactLookupKeys.size +
                folder.childFolderIds.size +
                folder.widgets.size
            val itemLabelText = "$totalItems item${if (totalItems == 1) "" else "s"}"
            ConfirmDeleteItemDialog(
                title = "Delete folder?",
                itemLabel = folder.name,
                itemSubtitle = "Folder • $itemLabelText",
                message = "Delete '${folder.name}' from App Drawer and Home? Apps inside will stay installed on your device.",
                confirmLabel = "Delete",
                previewIcon = {
                    FolderPreviewIcon(
                        folder = folder,
                        appsByKey = appsByKey,
                        isLinked = launcherState.isFolderLinked(folder.id),
                        size = 40.dp,
                        iconShape = launcherState.settings.iconShape,
                        pinnedShortcuts = launcherState.pinnedShortcuts,
                        shortcutIcons = ui.shortcutIcons,
                        cachedContacts = launcherState.cachedContacts,
                        cachedContactPhotos = ui.cachedContactPhotos,
                        allFolders = launcherState.folders
                    )
                },
                onDismiss = { ui.pendingDeleteFolderId = null },
                onConfirm = {
                    stateHolder.deleteFolderEverywhere(folder.id)
                    if (ui.openFolderStack.any { it.folderId == folder.id }) {
                        ui.openFolderTarget = null
                    }
                    callbacks.onShowToast("Deleted '${folder.name}'")
                }
            )
        }
    }

    ui.pendingDeleteShortcutId?.let { shortcutId ->
        val sc = launcherState.pinnedShortcuts[shortcutId]
        if (sc == null) {
            ui.pendingDeleteShortcutId = null
        } else {
            ConfirmDeleteItemDialog(
                title = "Delete shortcut?",
                itemLabel = sc.label,
                itemSubtitle = "Shortcut",
                message = "Remove '${sc.label}' from App Drawer, Home pages, and all folders?",
                confirmLabel = "Delete",
                previewIcon = {
                    PinnedShortcutIcon(
                        shortcut = sc,
                        icon = ui.shortcutIcons[sc.id],
                        parentAppIcon = appIconByPackage[sc.packageName],
                        size = 40.dp,
                        iconShape = launcherState.settings.iconShape
                    )
                },
                onDismiss = { ui.pendingDeleteShortcutId = null },
                onConfirm = {
                    val pkg = sc.packageName
                    stateHolder.deleteShortcutEverywhere(sc.id)
                    syncPinnedShortcutsForPkg(context, stateHolder, pkg)
                    callbacks.onShowToast("Deleted '${sc.label}'")
                }
            )
        }
    }

    ui.pendingDeleteContactLookupKey?.let { lookupKey ->
        val contact = launcherState.cachedContacts[lookupKey]
        if (contact == null) {
            ui.pendingDeleteContactLookupKey = null
        } else {
            ConfirmDeleteItemDialog(
                title = "Delete contact?",
                itemLabel = contact.displayName,
                itemSubtitle = contact.primaryPhone ?: "Contact",
                message = "Remove '${contact.displayName}' from App Drawer, Home pages, and all folders? Your device contact will not be deleted.",
                confirmLabel = "Delete",
                previewIcon = {
                    ContactAvatarIcon(
                        displayName = contact.displayName,
                        photo = ui.cachedContactPhotos[contact.lookupKey],
                        size = 40.dp,
                        iconShape = launcherState.settings.iconShape
                    )
                },
                onDismiss = { ui.pendingDeleteContactLookupKey = null },
                onConfirm = {
                    stateHolder.deleteContactEverywhere(contact.lookupKey)
                    callbacks.onShowToast("Deleted '${contact.displayName}'")
                }
            )
        }
    }

    // Pin an app shortcut directly from App Drawer search results
    ui.pendingPinSearchShortcut?.let { item ->
        ConfirmExternalPinDialog(
            isWidget = false,
            title = item.label,
            sourceAppName = item.appName,
            previewIcon = item.icon,
            currentPageIndex = currentPageIndex,
            folders = launcherState.folders.values.sortedBy { it.name.lowercase() },
            defaultFolderLocation = if (ui.isDrawerOpen) FolderLocation.DRAWER else FolderLocation.HOME,
            onCreateFolder = createFolderForPicker,
            onDismiss = { ui.pendingPinSearchShortcut = null },
            onConfirm = { dest ->
                ui.pendingPinSearchShortcut = null
                val pinned = AppRepository.buildPinnedShortcutFromShortcutInfo(context, item.shortcutInfo)
                when (dest) {
                    is PinDestination.HomePageTarget -> {
                        stateHolder.addPinnedShortcutToHome(pinned, dest.pageIndex)
                        callbacks.onShowToast("Shortcut '${pinned.label}' added to Page ${dest.pageIndex + 1}")
                    }
                    is PinDestination.FolderTarget -> {
                        stateHolder.addPinnedShortcutToFolder(pinned, dest.folderId)
                        val fName = stateHolder.state.folders[dest.folderId]?.name ?: "folder"
                        callbacks.onShowToast("Shortcut '${pinned.label}' added to $fName")
                    }
                    PinDestination.DrawerTarget -> {
                        val (scId, added) = stateHolder.addPinnedShortcutToDrawerReturningId(pinned)
                        ui.emitPickerAutoSelect("shortcut:$scId")
                        callbacks.onShowToast(
                            if (added) "Shortcut '${pinned.label}' added to App Drawer"
                            else "'${pinned.label}' is already in App Drawer"
                        )
                    }
                }
                syncPinnedShortcutsForPkg(context, stateHolder, pinned.packageName)
            }
        )
    }

    // External app Pin Shortcut / Pin Widget confirmation dialog (Android O+ PinItemRequest)
    pendingSystemPinRequest?.let { req ->
        val isWidget = req.requestType == LauncherApps.PinItemRequest.REQUEST_TYPE_APPWIDGET
        val pm = context.packageManager
        val previewInfo = remember(req, launcherState.settings.iconShape, launcherState.settings.reshapeLegacyIcons, launcherState.settings.normalizeIconSizes) {
            if (isWidget) {
                val info = req.getAppWidgetProviderInfo(context)
                val label = info?.loadLabel(pm)?.trim().orEmpty().ifEmpty { "Widget" }
                val pkg = info?.provider?.packageName.orEmpty()
                val appName = runCatching {
                    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                }.getOrDefault(pkg)
                val drawable = runCatching {
                    info?.loadPreviewImage(context, DisplayMetrics.DENSITY_MEDIUM)
                        ?: info?.loadIcon(context, DisplayMetrics.DENSITY_MEDIUM)
                }.getOrNull()
                Triple(label, appName, drawable?.toImageBitmap(128))
            } else {
                val info = req.shortcutInfo
                val label = (info?.shortLabel ?: info?.longLabel)?.toString()?.trim().orEmpty().ifEmpty { "Shortcut" }
                val pkg = info?.`package`.orEmpty()
                val appName = runCatching {
                    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                }.getOrDefault(pkg)
                val launcherApps = context.getSystemService(LauncherApps::class.java)
                val drawable = if (info != null && launcherApps != null) {
                    runCatching {
                        launcherApps.getShortcutIconDrawable(info, context.resources.displayMetrics.densityDpi)
                    }.getOrNull()
                } else {
                    null
                }
                val bmp = drawable?.toShapedIconBitmap(
                    sizePx = 128,
                    iconShape = launcherState.settings.iconShape,
                    reshapeLegacy = launcherState.settings.reshapeLegacyIcons,
                    normalizeSize = launcherState.settings.normalizeIconSizes
                )
                Triple(label, appName, bmp)
            }
        }

        ConfirmExternalPinDialog(
            isWidget = isWidget,
            title = previewInfo.first,
            sourceAppName = previewInfo.second,
            previewIcon = previewInfo.third,
            currentPageIndex = currentPageIndex,
            folders = launcherState.folders.values.sortedBy { it.name.lowercase() },
            defaultFolderLocation = FolderLocation.HOME,
            onCreateFolder = createFolderForPicker,
            onDismiss = callbacks.onDismissSystemPinRequest,
            onConfirm = { dest -> callbacks.onAcceptSystemPinRequest(req, dest) }
        )
    }

    // Legacy INSTALL_SHORTCUT confirmation dialog
    pendingLegacyPinRequest?.let { legacyReq ->
        val sc = legacyReq.shortcut
        val legacyPreview = remember(sc, launcherState.settings.iconShape, launcherState.settings.reshapeLegacyIcons, launcherState.settings.normalizeIconSizes) {
            sc.iconBase64?.let { b64 ->
                runCatching {
                    val bytes = Base64.decode(b64, Base64.DEFAULT)
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@runCatching null
                    BitmapDrawable(context.resources, bmp).toShapedIconBitmap(
                        sizePx = 128,
                        iconShape = launcherState.settings.iconShape,
                        reshapeLegacy = launcherState.settings.reshapeLegacyIcons,
                        normalizeSize = launcherState.settings.normalizeIconSizes
                    )
                }.getOrNull()
            }
        }
        val sourceApp = remember(sc.packageName) {
            if (sc.packageName.isBlank()) "" else runCatching {
                val pm = context.packageManager
                pm.getApplicationLabel(pm.getApplicationInfo(sc.packageName, 0)).toString()
            }.getOrDefault(sc.packageName)
        }
        ConfirmExternalPinDialog(
            isWidget = false,
            title = sc.label,
            sourceAppName = sourceApp,
            previewIcon = legacyPreview,
            currentPageIndex = currentPageIndex,
            folders = launcherState.folders.values.sortedBy { it.name.lowercase() },
            defaultFolderLocation = FolderLocation.HOME,
            onCreateFolder = createFolderForPicker,
            onDismiss = { LegacyPinShortcutHub.consume() },
            onConfirm = { dest ->
                LegacyPinShortcutHub.consume()
                when (dest) {
                    is PinDestination.HomePageTarget -> {
                        stateHolder.addPinnedShortcutToHome(sc, dest.pageIndex)
                        callbacks.onShowToast("Shortcut '${sc.label}' added to Home")
                    }
                    is PinDestination.FolderTarget -> {
                        stateHolder.addPinnedShortcutToFolder(sc, dest.folderId)
                        val fName = stateHolder.state.folders[dest.folderId]?.name ?: "folder"
                        callbacks.onShowToast("Shortcut '${sc.label}' added to $fName")
                    }
                    PinDestination.DrawerTarget -> {
                        val (scId, added) = stateHolder.addPinnedShortcutToDrawerReturningId(sc)
                        ui.emitPickerAutoSelect("shortcut:$scId")
                        callbacks.onShowToast(
                            if (added) "Shortcut '${sc.label}' added to App Drawer"
                            else "'${sc.label}' is already in App Drawer"
                        )
                    }
                }
            }
        )
    }
}

@Composable
private fun LauncherHomeAndSettingsDialogsHost(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    pagerState: PagerState,
    scope: CoroutineScope,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    currentPageIndex: Int,
    hasNotificationAccess: Boolean,
    hasLockAccessibility: Boolean,
    hasLocationPermission: Boolean,
    hasContactsPermission: Boolean,
    callbacks: LauncherActivityCallbacks
) {
    val launcherState = stateHolder.state

    if (ui.isHomeMenuOpen) {
        HomeBackgroundMenuDialog(
            currentPageIndex = currentPageIndex,
            pageCount = launcherState.pages.size,
            isPrimaryPage = currentPageIndex == launcherState.safePrimaryPageIndex,
            isVerticalScrollEnabled = launcherState.pages.getOrNull(currentPageIndex)?.verticalScrollEnabled == true,
            isEditLocked = launcherState.settings.lockLayoutEditing,
            onDismiss = { ui.isHomeMenuOpen = false },
            onAddItem = { ui.isHomeAddItemPickerOpen = true },
            onAddWidget = { ui.widgetPickerDestination = WidgetDestination.HomePageTarget(currentPageIndex) },
            onAddFolder = { ui.creatingFolderLocation = FolderLocation.HOME },
            onAddPageLeft = {
                stateHolder.addHomePageAtLeft()
                if (pagerState.currentPage != 0) {
                    scope.launch { pagerState.animateScrollToPage(0) }
                }
                callbacks.onShowToast("Added page on left")
            },
            onAddPageRight = {
                val newIdx = stateHolder.addHomePage()
                scope.launch { pagerState.animateScrollToPage(newIdx) }
            },
            onSetAsPrimaryPage = {
                stateHolder.setPrimaryHomePage(currentPageIndex)
                callbacks.onShowToast("Page ${currentPageIndex + 1} set as main Home page")
            },
            onToggleVerticalScroll = { enabled ->
                stateHolder.setPageVerticalScrollEnabled(currentPageIndex, enabled)
                callbacks.onShowToast(
                    if (enabled) "Vertical scroll enabled on Page ${currentPageIndex + 1}"
                    else "Vertical scroll disabled on Page ${currentPageIndex + 1}"
                )
            },
            onToggleLockLayoutEditing = { locked ->
                stateHolder.setLockLayoutEditing(locked)
                callbacks.onShowToast(
                    if (locked) "Layout editing locked"
                    else "Layout editing unlocked"
                )
            },
            onRemoveCurrentPage = {
                val targetPage = currentPageIndex
                if (stateHolder.removeHomePage(targetPage)) {
                    scope.launch { pagerState.scrollToPage((targetPage - 1).coerceAtLeast(0)) }
                }
            },
            onChangeWallpaper = callbacks.onChangeWallpaper,
            onOpenSettings = { ui.isSettingsOpen = true }
        )
    }

    if (ui.isSettingsOpen) {
        LauncherSettingsDialog(
            settings = launcherState.settings,
            notificationRuleCount = launcherState.notificationRules.count { it.enabled },
            hasNotificationAccess = hasNotificationAccess,
            hasLockAccessibility = hasLockAccessibility,
            hasContactsPermission = hasContactsPermission,
            onDismiss = { ui.isSettingsOpen = false },
            onTogglePageIndicator = { stateHolder.setShowPageIndicator(it) },
            onToggleAutoRemoveEmptyPages = { stateHolder.setAutoRemoveEmptyPages(it) },
            onHomeHorizontalMarginChange = { stateHolder.setHomeHorizontalMarginDp(it) },
            onHomeVerticalMarginChange = { stateHolder.setHomeVerticalMarginDp(it) },
            onIconTilePaddingChange = { stateHolder.setIconTilePaddingDp(it) },
            onWidgetPaddingChange = { stateHolder.setWidgetPaddingDp(it) },
            onResetLayoutSpacing = {
                stateHolder.resetLayoutSpacing()
                callbacks.onShowToast("Margins & padding reset to defaults")
            },
            onHideFolderAppsModeChange = { stateHolder.setHideFolderAppsMode(it) },
            onToggleHideHomeAppsInDrawer = { stateHolder.setHideHomeAppsInDrawer(it) },
            onToggleHideFolderAppsInDrawerHighlights = { stateHolder.setHideFolderAppsInDrawerHighlights(it) },
            onToggleShowFolderSections = { stateHolder.setShowFolderSections(it) },
            onFolderColumnsChange = { stateHolder.setFolderColumns(it) },
            onFolderRowsChange = { stateHolder.setFolderRows(it) },
            onFolderSortModeChange = { stateHolder.setFolderSortMode(it) },
            onToggleSubGridPositioning = { stateHolder.setSubGridPositioning(it) },
            onToggleLockLayoutEditing = { locked ->
                stateHolder.setLockLayoutEditing(locked)
                callbacks.onShowToast(
                    if (locked) "Layout editing locked"
                    else "Layout editing unlocked"
                )
            },
            onToggleShowMostUsedFolderInDrawer = { stateHolder.setShowMostUsedFolderInDrawer(it) },
            onToggleShowNotificationsFolderInDrawer = { stateHolder.setShowNotificationsFolderInDrawer(it) },
            onToggleShowDrawerSections = { stateHolder.setShowDrawerSections(it) },
            onMoveDrawerSection = { section, delta -> stateHolder.moveDrawerSection(section, delta) },
            onToggleDrawerSectionVisibility = { section -> stateHolder.toggleDrawerSectionVisibility(section) },
            onResetDrawerSectionOrder = {
                stateHolder.resetDrawerSectionOrder()
                callbacks.onShowToast("Drawer sections reset to default")
            },
            onToggleShowMostUsedFolderSections = { stateHolder.setShowMostUsedFolderSections(it) },
            onToggleMostUsedIncludeApps = { stateHolder.setMostUsedIncludeApps(it) },
            onToggleMostUsedIncludeShortcuts = { stateHolder.setMostUsedIncludeShortcuts(it) },
            onToggleMostUsedIncludeContacts = { stateHolder.setMostUsedIncludeContacts(it) },
            onMostUsedFolderLimitChange = { stateHolder.setMostUsedFolderLimit(it) },
            onToggleRecentSearchIncludeApps = { stateHolder.setRecentSearchIncludeApps(it) },
            onToggleRecentSearchIncludeShortcuts = { stateHolder.setRecentSearchIncludeShortcuts(it) },
            onToggleRecentSearchIncludeContacts = { stateHolder.setRecentSearchIncludeContacts(it) },
            onToggleRecentSearchIncludeFolders = { stateHolder.setRecentSearchIncludeFolders(it) },
            onRecentSearchLimitChange = { stateHolder.setRecentSearchLimit(it) },
            onRecentSearchStyleChange = { stateHolder.setRecentSearchStyle(it) },
            onRecentSearchCornerRadiusChange = { stateHolder.setRecentSearchCornerRadiusDp(it) },
            onClearRecentSearches = {
                stateHolder.clearRecentSearchItems()
                callbacks.onShowToast("Recent searches cleared")
            },
            onResetMostUsedHistory = {
                stateHolder.clearAppLaunchCounts()
                callbacks.onShowToast("Most-used history cleared")
            },
            onIconSizePercentChange = { stateHolder.setIconSizePercent(it) },
            onIconShapeChange = { stateHolder.setIconShape(it) },
            onToggleNormalizeIconSizes = { stateHolder.setNormalizeIconSizes(it) },
            onToggleReshapeLegacyIcons = { stateHolder.setReshapeLegacyIcons(it) },
            onToggleTransparentStatusBar = { stateHolder.setTransparentStatusBar(it) },
            onToggleTransparentNavigationBar = { stateHolder.setTransparentNavigationBar(it) },
            onThemeModeChange = { stateHolder.setThemeMode(it) },
            onWallpaperThemeVariantChange = { stateHolder.setWallpaperThemeVariant(it) },
            onWallpaperColorSourceChange = { stateHolder.setWallpaperColorSource(it) },
            onThemeAccentChange = { stateHolder.setThemeAccent(it) },
            onSurfaceOpacityChange = { stateHolder.setSurfaceOpacityPercent(it) },
            onGlassBlurRadiusChange = { stateHolder.setGlassBlurRadiusDp(it) },
            onToggleShowWidgetBorders = { stateHolder.setShowWidgetBorders(it) },
            onToggleShowNotificationsInCard = { stateHolder.setShowNotificationsInNotificationCard(it) },
            onTogglePinWeatherCalendarInCard = { stateHolder.setPinWeatherCalendarInNotificationCard(it) },
            onToggleShowNotificationBadges = { stateHolder.setShowNotificationBadges(it) },
            onToggleOpenNotificationDialogOnAppTap = { stateHolder.setOpenNotificationDialogOnAppTap(it) },
            onToggleHideOngoingNotifications = { stateHolder.setHideOngoingNotifications(it) },
            onToggleNotificationDynamicHeight = { stateHolder.setNotificationDynamicHeight(it) },
            onNotificationMaxHeightChange = { stateHolder.setNotificationMaxHeightDp(it) },
            onNotificationSwipeLeftActionChange = { stateHolder.setNotificationSwipeLeftAction(it) },
            onNotificationSwipeRightActionChange = { stateHolder.setNotificationSwipeRightAction(it) },
            onNotificationSnoozeMinutesChange = { stateHolder.setNotificationSnoozeMinutes(it) },
            onSetNotificationCloseButtonMode = { show, onLeft ->
                stateHolder.setNotificationCloseButtonMode(show, onLeft)
            },
            onNotificationCornerRadiusChange = { stateHolder.setNotificationCornerRadiusDp(it) },
            onOpenNotificationRules = { ui.isNotificationRulesOpen = true },
            onToggleShowWeatherInNotificationCard = { stateHolder.setShowWeatherInNotificationCard(it) },
            onConfigureWeatherClick = { ui.isWeatherConfigOpen = true },
            onToggleShowCalendarInNotificationCard = { stateHolder.setShowCalendarInNotificationCard(it) },
            onCalendarEventCountChange = { stateHolder.setCalendarEventCount(it) },
            homePages = launcherState.pages,
            primaryPageIndex = launcherState.safePrimaryPageIndex,
            onTogglePageVerticalScroll = { idx, enabled -> stateHolder.setPageVerticalScrollEnabled(idx, enabled) },
            onHomeGridSizeChange = { cols, rows -> stateHolder.setHomeGridSize(cols, rows) },
            onDrawerColumnsChange = { cols -> stateHolder.setDrawerColumns(cols) },
            onDrawerHeightPercentChange = { pct -> stateHolder.setDrawerHeightPercent(pct) },
            onDrawerSearchBarPositionChange = { pos -> stateHolder.setDrawerSearchBarPosition(pos) },
            onDrawerAzRailPositionChange = { pos -> stateHolder.setDrawerAzRailPosition(pos) },
            onDrawerAzPadPositionChange = { pos -> stateHolder.setDrawerAzPadPosition(pos) },
            onDrawerAzPadWidthPercentChange = { pct -> stateHolder.setDrawerAzPadWidthPercent(pct) },
            onToggleDrawerAzPadDimBackground = { dim -> stateHolder.setDrawerAzPadDimBackground(dim) },
            onDrawerScrollTopPositionChange = { pos -> stateHolder.setDrawerScrollTopPosition(pos) },
            pinnedDrawerItemCount = launcherState.orderedPinnedDrawerItemTokens().size,
            onOpenReorderPinnedItems = { ui.isReorderPinnedDrawerOpen = true },
            onDoubleTapHomeActionChange = { action -> stateHolder.setDoubleTapHomeAction(action) },
            onSwipeUpHomeActionChange = { action -> stateHolder.setSwipeUpHomeAction(action) },
            onSwipeDownHomeActionChange = { action -> stateHolder.setSwipeDownHomeAction(action) },
            onToggleDrawerSwipeDownToClose = { enabled -> stateHolder.setDrawerSwipeDownToClose(enabled) },
            onResetGestures = {
                stateHolder.resetGesturesToDefaults()
                callbacks.onShowToast("Gestures reset to defaults")
            },
            onOpenNotificationAccessSettings = callbacks.onOpenNotificationAccessSettings,
            onOpenAccessibilitySettings = callbacks.onOpenAccessibilitySettings,
            onRequestContactsPermission = callbacks.onRequestContactsPermission,
            onBackupLayout = callbacks.onBackupLayout,
            onRestoreLayout = callbacks.onRestoreLayout,
            onExportDebugLogs = callbacks.onExportDebugLogs,
            onExportErrorLogs = callbacks.onExportErrorLogs,
            onClearCrashLog = callbacks.onClearCrashLog,
            onOpenDefaultHomeSettings = callbacks.onOpenDefaultHomeSettings,
            onRestartLauncher = callbacks.onRestartLauncher
        )
    }

    if (ui.isReorderPinnedDrawerOpen) {
        ReorderPinnedDrawerItemsDialog(
            orderedTokens = launcherState.orderedPinnedDrawerItemTokens(),
            appsByKey = appsByKey,
            appIconByPackage = appIconByPackage,
            pinnedShortcuts = launcherState.pinnedShortcuts,
            shortcutIcons = ui.shortcutIcons,
            iconShape = launcherState.settings.iconShape,
            onMoveItem = { token, delta -> stateHolder.movePinnedDrawerItem(token, delta) },
            onUnpinToken = { token ->
                val appKey = DrawerPinnedItemKeys.appKeyFrom(token)
                val scId = DrawerPinnedItemKeys.shortcutIdFrom(token)
                when {
                    appKey != null -> stateHolder.togglePinAppInDrawer(appKey)
                    scId != null -> stateHolder.togglePinShortcutInDrawer(scId)
                }
            },
            onDismiss = { ui.isReorderPinnedDrawerOpen = false }
        )
    }

    if (ui.isWeatherConfigOpen) {
        WeatherConfigDialog(
            currentApiKey = launcherState.settings.weatherApiKey,
            currentManualLocation = launcherState.settings.weatherManualLocation,
            currentUseFahrenheit = launcherState.settings.weatherUseFahrenheit,
            currentUpdateIntervalMinutes = launcherState.settings.weatherUpdateIntervalMinutes,
            currentShowFeelsLike = launcherState.settings.weatherShowFeelsLike,
            currentShowHighLow = launcherState.settings.weatherShowHighLow,
            currentShowHumidity = launcherState.settings.weatherShowHumidity,
            currentShowPrecipitation = launcherState.settings.weatherShowPrecipitation,
            currentShowWind = launcherState.settings.weatherShowWind,
            currentShowSunrise = launcherState.settings.weatherShowSunrise,
            currentShowSunset = launcherState.settings.weatherShowSunset,
            hasLocationPermission = hasLocationPermission,
            onDismiss = { ui.isWeatherConfigOpen = false },
            onRequestLocationPermission = callbacks.onRequestLocationPermission,
            onSave = { key, location, fahrenheit, intervalMinutes, showFeelsLike, showHighLow, showHumidity, showPrecipitation, showWind, showSunrise, showSunset ->
                stateHolder.setWeatherConfig(
                    apiKey = key,
                    manualLocation = location,
                    useFahrenheit = fahrenheit,
                    updateIntervalMinutes = intervalMinutes,
                    showFeelsLike = showFeelsLike,
                    showHighLow = showHighLow,
                    showHumidity = showHumidity,
                    showPrecipitation = showPrecipitation,
                    showWind = showWind,
                    showSunrise = showSunrise,
                    showSunset = showSunset
                )
                ui.weatherRefreshTick++
            }
        )
    }
}

@Composable
private fun LauncherNotificationDialogsHost(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    hasNotificationAccess: Boolean,
    visibleNotifications: List<ActiveNotificationItem>,
    callbacks: LauncherActivityCallbacks
) {
    val launcherState = stateHolder.state

    ui.appNotificationDialogTarget?.let { targetApp ->
        val appNotifications = remember(visibleNotifications, targetApp.packageName) {
            visibleNotifications.filter { it.packageName == targetApp.packageName }
        }
        AppNotificationsPreviewDialog(
            app = targetApp,
            notifications = appNotifications,
            iconShape = launcherState.settings.iconShape,
            swipeLeftAction = launcherState.settings.notificationSwipeLeftAction,
            swipeRightAction = launcherState.settings.notificationSwipeRightAction,
            defaultSnoozeMinutes = launcherState.settings.notificationSnoozeMinutes,
            showCloseButton = launcherState.settings.showNotificationCloseButton,
            closeButtonOnLeft = launcherState.settings.notificationCloseButtonOnLeft,
            cornerRadiusDp = launcherState.settings.notificationCornerRadiusDp,
            onDismiss = {
                NotificationUiRuntimeStore.markNotificationsSeen(appNotifications)
                ui.appNotificationDialogTarget = null
            },
            onLaunchApp = {
                ui.appNotificationDialogTarget = null
                ui.openFolderTarget = null
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                ui.drawerSearchQuery = ""
                stateHolder.recordAppLaunch(targetApp.key)
                callbacks.onLaunchApp(targetApp)
            },
            onOpenNotification = { notif ->
                ui.appNotificationDialogTarget = null
                ui.openFolderTarget = null
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                callbacks.onOpenNotification(notif)
            },
            onTriggerAction = callbacks.onTriggerNotificationAction,
            onSendDirectReply = callbacks.onSendDirectReply,
            onDismissNotification = { key -> NotificationHub.dismiss(key) },
            onSnoozeNotification = { key, mins ->
                val ok = NotificationHub.snooze(key, mins.toLong() * 60_000L)
                if (ok) {
                    callbacks.onShowToast("Snoozed for ${NotificationWidgetConfig.formatSnoozeLabel(mins)}")
                } else {
                    callbacks.onShowToast("Unable to snooze notification")
                }
            },
            onClearAllForApp = {
                appNotifications
                    .filter { it.isClearable && !it.isMedia && !it.isOngoing }
                    .forEach { NotificationHub.dismiss(it.key) }
            },
            onCreateRuleFromNotification = { notif ->
                ui.appNotificationDialogTarget = null
                ui.notificationRuleEditorSeed = NotificationRuleEditorSeed(fromNotification = notif)
            }
        )
    }

    if (ui.isAllNotificationsDialogOpen) {
        AllNotificationsPreviewDialog(
            notifications = visibleNotifications,
            hasNotificationAccess = hasNotificationAccess,
            swipeLeftAction = launcherState.settings.notificationSwipeLeftAction,
            swipeRightAction = launcherState.settings.notificationSwipeRightAction,
            defaultSnoozeMinutes = launcherState.settings.notificationSnoozeMinutes,
            showCloseButton = launcherState.settings.showNotificationCloseButton,
            closeButtonOnLeft = launcherState.settings.notificationCloseButtonOnLeft,
            cornerRadiusDp = launcherState.settings.notificationCornerRadiusDp,
            onDismiss = {
                NotificationUiRuntimeStore.markNotificationsSeen(visibleNotifications)
                ui.isAllNotificationsDialogOpen = false
            },
            onRequestNotificationAccess = {
                ui.isAllNotificationsDialogOpen = false
                callbacks.onOpenNotificationAccessSettings()
            },
            onOpenNotification = { notif ->
                ui.isAllNotificationsDialogOpen = false
                ui.openFolderTarget = null
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                callbacks.onOpenNotification(notif)
            },
            onTriggerAction = callbacks.onTriggerNotificationAction,
            onSendDirectReply = callbacks.onSendDirectReply,
            onDismissNotification = { key -> NotificationHub.dismiss(key) },
            onSnoozeNotification = { key, mins ->
                val ok = NotificationHub.snooze(key, mins.toLong() * 60_000L)
                if (ok) {
                    callbacks.onShowToast("Snoozed for ${NotificationWidgetConfig.formatSnoozeLabel(mins)}")
                } else {
                    callbacks.onShowToast("Unable to snooze notification")
                }
            },
            onClearAllClearable = { NotificationHub.clearAllClearable() },
            onCreateRuleFromNotification = { notif ->
                ui.isAllNotificationsDialogOpen = false
                ui.notificationRuleEditorSeed = NotificationRuleEditorSeed(fromNotification = notif)
            },
            onOpenNotificationRules = {
                ui.isAllNotificationsDialogOpen = false
                ui.isNotificationRulesOpen = true
            }
        )
    }

    if (ui.isNotificationRulesOpen) {
        NotificationRulesDialog(
            rules = launcherState.notificationRules,
            onDismiss = { ui.isNotificationRulesOpen = false },
            onCreateRule = {
                ui.notificationRuleEditorSeed = NotificationRuleEditorSeed()
            },
            onEditRule = { rule ->
                ui.notificationRuleEditorSeed = NotificationRuleEditorSeed(existingRule = rule)
            },
            onToggleRule = { ruleId, enabled ->
                stateHolder.toggleNotificationRuleEnabled(ruleId, enabled)
            },
            onDeleteRule = { ruleId ->
                stateHolder.deleteNotificationRule(ruleId)
                callbacks.onShowToast("Rule deleted")
            }
        )
    }

    ui.notificationRuleEditorSeed?.let { seed ->
        NotificationRuleEditorDialog(
            seed = seed,
            allApps = ui.allApps,
            onDismiss = { ui.notificationRuleEditorSeed = null },
            onSave = { savedRule ->
                stateHolder.addOrUpdateNotificationRule(savedRule)
                ui.notificationRuleEditorSeed = null
                callbacks.onShowToast("Saved rule '${savedRule.name}'")
            }
        )
    }
}

@Composable
private fun LauncherFolderManagementDialogsHost(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    visibleNotifications: List<ActiveNotificationItem>,
    currentPageIndex: Int,
    createFolderForPicker: (String, FolderLocation) -> LauncherFolder,
    callbacks: LauncherActivityCallbacks
) {
    val launcherState = stateHolder.state
    val notifiedAppKeys = remember(visibleNotifications, ui.allApps) {
        if (visibleNotifications.isEmpty()) {
            emptyList()
        } else {
            val latestByPkg = HashMap<String, Long>()
            visibleNotifications.forEach { n ->
                val prev = latestByPkg[n.packageName] ?: 0L
                if (n.postTime > prev) latestByPkg[n.packageName] = n.postTime
            }
            ui.allApps
                .filter { it.packageName in latestByPkg }
                .distinctBy { it.packageName }
                .sortedWith(
                    compareByDescending<AppInfo> { latestByPkg[it.packageName] ?: 0L }
                        .thenBy { it.label.lowercase() }
                )
                .map { it.key }
        }
    }

    if (ui.isHomeAddItemPickerOpen) {
        val currentPageItems = launcherState.pages.getOrNull(currentPageIndex)?.items.orEmpty()
        val pageAppKeys = remember(currentPageItems) {
            currentPageItems.filterIsInstance<HomeItem.AppShortcut>().mapTo(HashSet()) { it.appKey }
        }
        val pageShortcutIds = remember(currentPageItems) {
            currentPageItems.filterIsInstance<HomeItem.PinnedShortcutRef>().mapTo(HashSet()) { it.shortcutId }
        }
        val pageContactKeys = remember(currentPageItems) {
            currentPageItems.filterIsInstance<HomeItem.ContactRef>().mapTo(HashSet()) { it.lookupKey }
        }
        val homeFolderIds = remember(launcherState.pages) {
            launcherState.pages
                .asSequence()
                .flatMap { it.items.asSequence() }
                .filterIsInstance<HomeItem.FolderRef>()
                .mapTo(HashSet()) { it.folderId }
        }
        DrawerItemPickerDialog(
            title = "Add to Page ${currentPageIndex + 1}",
            launcherState = launcherState,
            allApps = ui.allApps,
            appsByKey = appsByKey,
            appIconByPackage = appIconByPackage,
            shortcutIcons = ui.shortcutIcons,
            cachedContactPhotos = ui.cachedContactPhotos,
            notifiedAppKeys = notifiedAppKeys,
            initialName = null,
            editingFolderId = null,
            allowSmartFolders = true,
            alreadyPlacedAppKeys = pageAppKeys,
            alreadyPlacedShortcutIds = pageShortcutIds,
            alreadyPlacedContactKeys = pageContactKeys,
            alreadyPlacedFolderIds = homeFolderIds,
            alreadyPlacedBadgeText = "On page",
            requireNonEmptySelection = true,
            confirmLabel = "Add",
            autoSelectTokenEvent = ui.pickerAutoSelectToken,
            onCreateShortcutClick = { ui.shortcutPickerDestination = PinDestination.DrawerTarget },
            onCreateContactClick = { ui.contactPickerDestination = PinDestination.DrawerTarget },
            onDismiss = { ui.isHomeAddItemPickerOpen = false },
            onConfirm = { _, selection ->
                ui.isHomeAddItemPickerOpen = false
                val added = stateHolder.addItemsToHomePage(
                    pageIndex = currentPageIndex,
                    appKeys = selection.appKeys,
                    shortcutIds = selection.shortcutIds,
                    contactLookupKeys = selection.contactLookupKeys,
                    folderIds = selection.folderIds
                )
                if (added > 0) {
                    callbacks.onShowToast("Added $added item${if (added == 1) "" else "s"} to Page ${currentPageIndex + 1}")
                }
            }
        )
    }

    ui.movingWidgetToFolderId?.let { widgetItemId ->
        PickFolderForWidgetDialog(
            folders = launcherState.folders.values.sortedBy { it.name.lowercase() },
            currentPageIndex = currentPageIndex,
            onCreateFolder = createFolderForPicker,
            onDismiss = { ui.movingWidgetToFolderId = null },
            onSelectFolder = { folder ->
                if (ui.resizingWidgetId == widgetItemId) ui.resizingWidgetId = null
                if (stateHolder.moveHomeWidgetToFolder(widgetItemId, folder.id)) {
                    callbacks.onShowToast("Moved widget into ${folder.name}")
                }
            }
        )
    }

    ui.creatingFolderLocation?.let { location ->
        DrawerItemPickerDialog(
            title = if (location == FolderLocation.DRAWER) "New Folder" else "New Home Folder",
            launcherState = launcherState,
            allApps = ui.allApps,
            appsByKey = appsByKey,
            appIconByPackage = appIconByPackage,
            shortcutIcons = ui.shortcutIcons,
            cachedContactPhotos = ui.cachedContactPhotos,
            initialName = "",
            confirmLabel = "Create",
            autoSelectTokenEvent = ui.pickerAutoSelectToken,
            onCreateShortcutClick = { ui.shortcutPickerDestination = PinDestination.DrawerTarget },
            onCreateContactClick = { ui.contactPickerDestination = PinDestination.DrawerTarget },
            onDismiss = { ui.creatingFolderLocation = null },
            onConfirm = { name, selection ->
                if (location == FolderLocation.DRAWER) {
                    stateHolder.createDrawerFolder(
                        name = name,
                        appKeys = selection.appKeys,
                        shortcutIds = selection.shortcutIds,
                        contactLookupKeys = selection.contactLookupKeys,
                        childFolderIds = selection.folderIds
                    )
                } else {
                    stateHolder.createHomeFolder(
                        name = name,
                        appKeys = selection.appKeys,
                        pageIndex = currentPageIndex,
                        shortcutIds = selection.shortcutIds,
                        contactLookupKeys = selection.contactLookupKeys,
                        childFolderIds = selection.folderIds
                    )
                }
                ui.creatingFolderLocation = null
            }
        )
    }

    ui.manageAppsFolderId?.let { folderId ->
        val folder = launcherState.folders[folderId]
        if (folder == null) {
            ui.manageAppsFolderId = null
        } else {
            DrawerItemPickerDialog(
                title = "Items in ${folder.name}",
                launcherState = launcherState,
                allApps = ui.allApps,
                appsByKey = appsByKey,
                appIconByPackage = appIconByPackage,
                shortcutIcons = ui.shortcutIcons,
                cachedContactPhotos = ui.cachedContactPhotos,
                initialName = null,
                editingFolderId = folder.id,
                initialSelectedAppKeys = folder.appKeys.toSet(),
                initialSelectedShortcutIds = folder.shortcutIds.toSet(),
                initialSelectedContactKeys = folder.contactLookupKeys.toSet(),
                initialSelectedFolderIds = folder.childFolderIds.toSet(),
                confirmLabel = "Save",
                autoSelectTokenEvent = ui.pickerAutoSelectToken,
                onCreateShortcutClick = { ui.shortcutPickerDestination = PinDestination.DrawerTarget },
                onCreateContactClick = { ui.contactPickerDestination = PinDestination.DrawerTarget },
                onDismiss = { ui.manageAppsFolderId = null },
                onConfirm = { _, selection ->
                    stateHolder.updateFolderContents(
                        folderId = folderId,
                        appKeys = selection.appKeys,
                        shortcutIds = selection.shortcutIds,
                        contactLookupKeys = selection.contactLookupKeys,
                        childFolderIds = selection.folderIds
                    )
                    ui.manageAppsFolderId = null
                }
            )
        }
    }

    ui.creatingSubfolderParentId?.let { parentId ->
        val parent = launcherState.folders[parentId]
        if (parent == null) {
            ui.creatingSubfolderParentId = null
        } else {
            DrawerItemPickerDialog(
                title = "New Subfolder in ${parent.name}",
                launcherState = launcherState,
                allApps = ui.allApps,
                appsByKey = appsByKey,
                appIconByPackage = appIconByPackage,
                shortcutIcons = ui.shortcutIcons,
                cachedContactPhotos = ui.cachedContactPhotos,
                initialName = "",
                editingFolderId = parentId,
                confirmLabel = "Create",
                autoSelectTokenEvent = ui.pickerAutoSelectToken,
                onCreateShortcutClick = { ui.shortcutPickerDestination = PinDestination.DrawerTarget },
                onCreateContactClick = { ui.contactPickerDestination = PinDestination.DrawerTarget },
                onDismiss = { ui.creatingSubfolderParentId = null },
                onConfirm = { name, selection ->
                    val created = stateHolder.createNestedFolder(
                        parentFolderId = parentId,
                        name = name,
                        appKeys = selection.appKeys,
                        shortcutIds = selection.shortcutIds,
                        contactLookupKeys = selection.contactLookupKeys,
                        childFolderIds = selection.folderIds
                    )
                    ui.creatingSubfolderParentId = null
                    if (created != null) {
                        callbacks.onShowToast("Created '${created.name}' inside ${parent.name}")
                    }
                }
            )
        }
    }

    ui.movingFolderToParentId?.let { childId ->
        val child = launcherState.folders[childId]
        if (child == null) {
            ui.movingFolderToParentId = null
        } else {
            val prevParent = launcherState.parentFolderIdOf(childId)
            val eligibleParents = launcherState.folders.values
                .filter { candidate ->
                    candidate.id != childId &&
                        candidate.id != prevParent &&
                        !SmartFolders.isSmartFolder(candidate.id) &&
                        !launcherState.isDescendantFolder(childId, candidate.id)
                }
                .sortedBy { it.name.lowercase() }
            PickExistingFolderDialog(
                title = "Nest '${child.name}' Inside…",
                subtitle = "Choose a parent folder",
                folders = eligibleParents,
                emptyMessage = "No other eligible parent folders found.",
                onDismiss = { ui.movingFolderToParentId = null },
                onSelectFolder = { targetParent ->
                    val homeItemId = launcherState.pages
                        .asSequence()
                        .flatMap { it.items.asSequence() }
                        .firstOrNull { it is com.anu.launcher.model.HomeItem.FolderRef && it.folderId == childId }
                        ?.id
                    if (stateHolder.addExistingFolderToFolder(
                            parentFolderId = targetParent.id,
                            childFolderId = childId,
                            sourceParentFolderId = prevParent,
                            removeFromDrawer = true,
                            draggedHomeItemId = homeItemId
                        )
                    ) {
                        if (ui.openFolderTarget?.folderId == childId) {
                            ui.openFolderTarget = null
                        }
                        callbacks.onShowToast("Moved '${child.name}' into ${targetParent.name}")
                    }
                }
            )
        }
    }

    ui.folderSettingsFolderId?.let { folderId ->
        val installedKeys = remember(ui.allApps) { ui.allApps.mapTo(HashSet()) { it.key } }
        val folder = launcherState.resolveFolder(folderId, installedKeys)
        if (folder == null) {
            ui.folderSettingsFolderId = null
        } else {
            val isSmart = SmartFolders.isSmartFolder(folder.id)
            val uninstalledPairs = remember(folder.appKeys, installedKeys, launcherState.rememberedAppLabels) {
                if (isSmart) emptyList()
                else folder.appKeys
                    .filter { it !in installedKeys }
                    .map { key -> key to (launcherState.rememberedAppLabels[key] ?: key.substringBefore('/')) }
            }
            FolderSettingsDialog(
                folder = folder,
                isSmart = isSmart,
                defaultFolderColumns = launcherState.settings.folderColumns,
                defaultFolderRows = launcherState.settings.folderRows,
                defaultFolderSortMode = launcherState.settings.folderSortMode,
                defaultShowFolderSections = launcherState.settings.showFolderSections,
                uninstalledRememberedApps = uninstalledPairs,
                onDismiss = { ui.folderSettingsFolderId = null },
                onUpdateFolderSettings = { cols, rows, sort, sections ->
                    stateHolder.updateFolderSettings(folder.id, cols, rows, sort, sections)
                },
                onStartReorder = if (!isSmart) {
                    {
                        ui.pendingReorderFolderId = folder.id
                        if (ui.openFolderTarget?.folderId != folder.id) {
                            ui.openFolderTarget = FolderContextTarget(
                                folderId = folder.id,
                                location = if (launcherState.isFolderOnHome(folder.id)) FolderLocation.HOME else FolderLocation.DRAWER
                            )
                        }
                    }
                } else {
                    null
                },
                onForgetUninstalledApp = { appKey ->
                    stateHolder.forgetUninstalledAppInFolder(folder.id, appKey)
                },
                onOpenGlobalSettings = {
                    ui.openFolderTarget = null
                    ui.isSettingsOpen = true
                }
            )
        }
    }

    ui.renameFolderId?.let { folderId ->
        val folder = launcherState.folders[folderId]
        if (folder == null) {
            ui.renameFolderId = null
        } else {
            RenameFolderDialog(
                currentName = folder.name,
                onDismiss = { ui.renameFolderId = null },
                onConfirm = { newName ->
                    stateHolder.renameFolder(folderId, newName)
                    ui.renameFolderId = null
                }
            )
        }
    }
}

@Composable
private fun LauncherItemPickerDialogsHost(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    appIconByPackage: Map<String, ImageBitmap?>,
    hasContactsPermission: Boolean,
    callbacks: LauncherActivityCallbacks
) {
    val context = LocalContext.current
    val launcherState = stateHolder.state

    ui.widgetPickerDestination?.let { dest ->
        val pickerTitle = when (dest) {
            is WidgetDestination.HomePageTarget -> "Add Widget to Page ${dest.pageIndex + 1}"
            is WidgetDestination.FolderTarget -> "Add Widget to ${launcherState.folders[dest.folderId]?.name ?: "Folder"}"
            is WidgetDestination.RebindHomeWidget -> "Restore Widget"
            is WidgetDestination.RebindFolderWidget -> "Restore Folder Widget"
        }
        val builtInWidgets = if (dest is WidgetDestination.HomePageTarget) {
            listOf(
                LauncherBuiltinWidgetOption(
                    id = "launcher_notification_card",
                    label = "Notifications, Weather & Calendar",
                    subtitle = "4×2 cells • Live notifications, weather & calendar",
                    iconRes = R.drawable.ic_notifications,
                    searchKeywords = "notification notifications weather calendar media card",
                    onSelect = {
                        ui.widgetPickerDestination = null
                        stateHolder.addNotificationCardToHome(dest.pageIndex)
                        callbacks.onShowToast("Notification widget added")
                    }
                ),
                LauncherBuiltinWidgetOption(
                    id = "launcher_app_drawer_widget",
                    label = "App Drawer",
                    subtitle = "4×3 cells • Searchable apps, folders & A–Z rail",
                    iconRes = R.drawable.ic_apps,
                    searchKeywords = "app drawer search folders apps grid",
                    onSelect = {
                        ui.widgetPickerDestination = null
                        stateHolder.addAppDrawerWidgetToHome(dest.pageIndex)
                        callbacks.onShowToast("App Drawer widget added")
                    }
                )
            )
        } else {
            emptyList()
        }
        WidgetPickerDialog(
            title = pickerTitle,
            builtInWidgets = builtInWidgets,
            widgets = ui.availableWidgets,
            appIconsByPackage = appIconByPackage,
            isLoading = ui.isLoadingWidgets,
            onDismiss = { ui.widgetPickerDestination = null },
            onSelectWidget = { item ->
                ui.widgetPickerDestination = null
                callbacks.onRequestAddWidget(item, dest)
            }
        )
    }

    ui.shortcutPickerDestination?.let { dest ->
        val pickerTitle = when (dest) {
            is PinDestination.HomePageTarget -> "Add Shortcut to Page ${dest.pageIndex + 1}"
            is PinDestination.FolderTarget -> "Add Shortcut to ${launcherState.folders[dest.folderId]?.name ?: "Folder"}"
            PinDestination.DrawerTarget -> "Add Shortcut to App Drawer"
        }
        val builtInShortcuts = listOf(
            LauncherBuiltinShortcutOption(
                id = "launcher_all_notifications",
                label = "All Notifications",
                subtitle = "Show all active notifications in preview dialog",
                iconRes = R.drawable.ic_notifications,
                searchKeywords = "notification notifications all preview inbox alerts unread",
                onSelect = {
                    ui.shortcutPickerDestination = null
                    val notifSc = LauncherBuiltinShortcuts.allNotificationsShortcut()
                    when (dest) {
                        is PinDestination.HomePageTarget -> {
                            stateHolder.addPinnedShortcutToHome(notifSc, dest.pageIndex)
                            callbacks.onShowToast("Notifications shortcut added to Page ${dest.pageIndex + 1}")
                        }
                        is PinDestination.FolderTarget -> {
                            stateHolder.addPinnedShortcutToFolder(notifSc, dest.folderId)
                            val fName = launcherState.folders[dest.folderId]?.name ?: "folder"
                            callbacks.onShowToast("Notifications shortcut added to $fName")
                        }
                        PinDestination.DrawerTarget -> {
                            val (scId, added) = stateHolder.addPinnedShortcutToDrawerReturningId(notifSc)
                            ui.emitPickerAutoSelect("shortcut:$scId")
                            callbacks.onShowToast(
                                if (added) "Notifications shortcut added to App Drawer"
                                else "Notifications shortcut is already in App Drawer"
                            )
                        }
                    }
                }
            ),
            LauncherBuiltinShortcutOption(
                id = "launcher_lock_screen",
                label = "Lock Screen",
                subtitle = "Lock device screen with one tap",
                iconRes = R.drawable.ic_lock,
                searchKeywords = "lock screen sleep power",
                onSelect = {
                    ui.shortcutPickerDestination = null
                    val lockSc = LauncherBuiltinShortcuts.lockScreenShortcut()
                    when (dest) {
                        is PinDestination.HomePageTarget -> {
                            stateHolder.addPinnedShortcutToHome(lockSc, dest.pageIndex)
                            callbacks.onShowToast("Lock Screen shortcut added to Page ${dest.pageIndex + 1}")
                        }
                        is PinDestination.FolderTarget -> {
                            stateHolder.addPinnedShortcutToFolder(lockSc, dest.folderId)
                            val fName = launcherState.folders[dest.folderId]?.name ?: "folder"
                            callbacks.onShowToast("Lock Screen shortcut added to $fName")
                        }
                        PinDestination.DrawerTarget -> {
                            val (scId, added) = stateHolder.addPinnedShortcutToDrawerReturningId(lockSc)
                            ui.emitPickerAutoSelect("shortcut:$scId")
                            callbacks.onShowToast(
                                if (added) "Lock Screen shortcut added to App Drawer"
                                else "Lock Screen shortcut is already in App Drawer"
                            )
                        }
                    }
                }
            )
        )
        ShortcutPickerDialog(
            title = pickerTitle,
            builtInShortcuts = builtInShortcuts,
            appShortcuts = ui.availableAppShortcuts,
            createActivities = ui.availableCreateShortcuts,
            appIconsByPackage = appIconByPackage,
            hasShortcutPermission = ui.shortcutPickerHasHostPerm,
            isLoading = ui.isLoadingShortcuts,
            onDismiss = { ui.shortcutPickerDestination = null },
            onSelectAppShortcut = { item ->
                ui.shortcutPickerDestination = null
                val pinned = AppRepository.buildPinnedShortcutFromShortcutInfo(context, item.shortcutInfo)
                when (dest) {
                    is PinDestination.HomePageTarget -> {
                        stateHolder.addPinnedShortcutToHome(pinned, dest.pageIndex)
                        callbacks.onShowToast("Shortcut '${pinned.label}' added to Page ${dest.pageIndex + 1}")
                    }
                    is PinDestination.FolderTarget -> {
                        stateHolder.addPinnedShortcutToFolder(pinned, dest.folderId)
                        val fName = launcherState.folders[dest.folderId]?.name ?: "folder"
                        callbacks.onShowToast("Shortcut '${pinned.label}' added to $fName")
                    }
                    PinDestination.DrawerTarget -> {
                        val (scId, added) = stateHolder.addPinnedShortcutToDrawerReturningId(pinned)
                        ui.emitPickerAutoSelect("shortcut:$scId")
                        callbacks.onShowToast(
                            if (added) "Shortcut '${pinned.label}' added to App Drawer"
                            else "'${pinned.label}' is already in App Drawer"
                        )
                    }
                }
                syncPinnedShortcutsForPkg(context, stateHolder, pinned.packageName)
            },
            onSelectCreateActivity = { item ->
                ui.shortcutPickerDestination = null
                callbacks.onRequestCreateShortcutActivity(item, dest)
            }
        )
    }

    ui.contactPickerDestination?.let { dest ->
        val pickerTitle = when (dest) {
            is PinDestination.HomePageTarget -> "Add Contact to Page ${dest.pageIndex + 1}"
            is PinDestination.FolderTarget -> "Add Contact to ${launcherState.folders[dest.folderId]?.name ?: "Folder"}"
            PinDestination.DrawerTarget -> "Add Contact to App Drawer"
        }
        ContactPickerDialog(
            title = pickerTitle,
            contacts = ui.availableContacts,
            hasContactsPermission = hasContactsPermission,
            isLoading = ui.isLoadingContacts,
            iconShape = launcherState.settings.iconShape,
            onDismiss = { ui.contactPickerDestination = null },
            onRequestPermission = callbacks.onRequestContactsPermission,
            onCreateNewContact = {
                ui.contactPickerDestination = null
                callbacks.onRequestCreateContact(dest)
            },
            onSelectContact = { contact ->
                ui.contactPickerDestination = null
                val cached = contact.toCachedContact()
                when (dest) {
                    is PinDestination.HomePageTarget -> {
                        val added = stateHolder.addContactToHome(cached, dest.pageIndex)
                        callbacks.onShowToast(
                            if (added) "Contact '${cached.displayName}' added to Page ${dest.pageIndex + 1}"
                            else "'${cached.displayName}' is already on this page"
                        )
                    }
                    is PinDestination.FolderTarget -> {
                        stateHolder.addContactToFolder(cached, dest.folderId)
                        val fName = launcherState.folders[dest.folderId]?.name ?: "folder"
                        callbacks.onShowToast("Contact '${cached.displayName}' added to $fName")
                    }
                    PinDestination.DrawerTarget -> {
                        val (lk, added) = stateHolder.addContactToDrawerReturningKey(cached)
                        if (lk.isNotBlank()) ui.emitPickerAutoSelect("contact:$lk")
                        callbacks.onShowToast(
                            if (added) "Contact '${cached.displayName}' added to App Drawer"
                            else "'${cached.displayName}' is already in App Drawer"
                        )
                    }
                }
            }
        )
    }
}

@Composable
private fun TopDropZonePill(
    iconRes: Int,
    label: String,
    isActive: Boolean,
    activeColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val fg = if (isActive) Color.White else palette.textPrimary
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (isActive) activeColor else palette.dialogSurface)
            .border(
                width = 1.5.dp,
                color = if (isActive) Color.White else palette.borderStrong,
                shape = RoundedCornerShape(999.dp)
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = label,
            tint = fg,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = fg
        )
    }
}

@Composable
private fun TopPageDropPill(
    label: String,
    isCurrent: Boolean,
    isHovered: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val bg = when {
        isHovered -> palette.primary
        isCurrent -> palette.primaryContainer
        else -> palette.cardSurfaceSubtle
    }
    val borderColor = when {
        isHovered -> palette.onPrimary
        isCurrent -> palette.primary
        else -> palette.borderSubtle
    }
    val fg = when {
        isHovered -> palette.onPrimary
        isCurrent -> palette.onPrimaryContainer
        else -> palette.textPrimary
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(if (isHovered || isCurrent) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(999.dp))
            .padding(horizontal = 13.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isHovered || isCurrent) FontWeight.Bold else FontWeight.Medium,
            color = fg
        )
    }
}
