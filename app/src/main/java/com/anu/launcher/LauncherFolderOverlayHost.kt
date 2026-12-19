package com.anu.launcher

import android.appwidget.AppWidgetManager
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.ActiveDrag
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.WidgetDestination
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.ui.components.FolderOpenOverlay
import com.anu.launcher.widget.LauncherAppWidgetHost
import com.anu.launcher.data.clearAppLaunchCounts
import com.anu.launcher.data.linkFolderToDrawer
import com.anu.launcher.data.linkFolderToHome
import com.anu.launcher.data.moveFolderWidgetToHome
import com.anu.launcher.data.recordContactInteraction
import com.anu.launcher.data.removeWidgetFromFolder
import com.anu.launcher.data.resizeFolderWidget
import com.anu.launcher.data.toggleFolderWidgetPadding
import com.anu.launcher.data.unlinkFolderFromDrawer
import com.anu.launcher.data.unlinkFolderFromHome
import com.anu.launcher.data.updateFolderCustomOrder

@Composable
internal fun LauncherFolderOverlayHost(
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
    resumeTick: Int,
    callbacks: LauncherActivityCallbacks,
    onLaunchOrPreviewApp: (AppInfo) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    onEndDrag: (Boolean) -> Unit
) {
    if (ui.openFolderTarget == null) return
    val launcherState = stateHolder.state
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
                    onLaunchPinnedShortcut(sc)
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
                onRenameClick = { ui.openDialog(LauncherDialog.RenameFolder(folder.id)) },
                onManageAppsClick = { ui.openDialog(LauncherDialog.ManageFolderApps(folder.id)) },
                onCreateSubfolderClick = if (!isSmart) {
                    { ui.openDialog(LauncherDialog.CreateSubfolder(folder.id)) }
                } else {
                    null
                },
                onFolderSettingsClick = { ui.openDialog(LauncherDialog.FolderSettings(folder.id)) },
                onChangeFolderIconClick = if (!isSmart) { { ui.openDialog(LauncherDialog.FolderIconPicker(folder.id)) } } else null,
                onUpdateCustomOrder = { tokens -> stateHolder.updateFolderCustomOrder(folder.id, tokens) },
                onAddWidgetClick = { ui.openDialog(LauncherDialog.WidgetPicker(WidgetDestination.FolderTarget(folder.id))) },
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
                        ui.openDialog(LauncherDialog.DeleteFolderConfirm(folder.id))
                    }
                },
                onDeleteEverywhereClick = if (!isSmart) {
                    {
                        ui.openDialog(LauncherDialog.DeleteFolderConfirm(folder.id))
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
                        ui.openDialog(LauncherDialog.AllNotifications)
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
}
