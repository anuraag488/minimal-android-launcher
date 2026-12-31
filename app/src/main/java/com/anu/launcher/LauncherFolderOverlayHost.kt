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
import com.anu.launcher.feature.folder.FolderOpenOverlay
import com.anu.launcher.feature.home.LocalBuiltinWidgetBridge
import com.anu.launcher.feature.home.resolveDynamicFolderSnapshot
import com.anu.launcher.feature.folder.FolderOverlayDragCallbacks
import com.anu.launcher.feature.folder.FolderOverlayMenuCallbacks
import com.anu.launcher.feature.folder.FolderOverlayWidgetCallbacks
import com.anu.launcher.widget.LauncherAppWidgetHost
import com.anu.launcher.data.clearUsageHistory
import com.anu.launcher.data.linkFolderToDrawer
import com.anu.launcher.data.linkFolderToHome
import com.anu.launcher.data.moveFolderWidgetToHome
import com.anu.launcher.data.removeWidgetFromFolder
import com.anu.launcher.data.resizeFolderWidget
import com.anu.launcher.data.toggleFolderWidgetPadding
import com.anu.launcher.data.unlinkFolderFromDrawer
import com.anu.launcher.data.unlinkFolderFromHome
import com.anu.launcher.data.updateFolderCustomOrder
import com.anu.launcher.model.CachedContact
import androidx.compose.runtime.LaunchedEffect

@Composable
internal fun LauncherFolderOverlayHost(
    target: FolderContextTarget,
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    resolveDragThresholdPx: (DragPayload) -> Float,
    currentPageIndex: Int,
    notifiedAppKeys: List<String>,
    hasNotificationAccess: Boolean,
    resumeTick: Int,
    callbacks: LauncherActivityCallbacks,
    onLaunchOrPreviewApp: (AppInfo) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onEndDrag: (Boolean) -> Unit
) {
    val dispatch = LocalLauncherDispatch.current
    val launcherState = stateHolder.state
    target.let { target ->
        val effectiveKeys = if (target.folderId == SmartFolders.OTHER_APPS_ID) {
            SmartFolders.personalAndCloneAppKeys(appsByKey)
        } else {
            appsByKey.keys
        }
        val folder = launcherState.resolveFolder(
            folderId = target.folderId,
            availableAppKeys = effectiveKeys,
            notifiedAppKeys = notifiedAppKeys
        )
        if (folder == null) {
            LaunchedEffect(target.folderId) { ui.openFolderTarget = null }
        } else {
            val isLinked = launcherState.isFolderLinked(folder.id)
            val isSmart = SmartFolders.isSmartFolder(folder.id)
            val isFrequentSmart = SmartFolders.isFrequentFolder(folder.id)
            val isNotifSmart = SmartFolders.isNotificationsFolder(folder.id)
            val smartEntries = remember(
                isSmart,
                launcherState.usageStats,
                launcherState.pinnedShortcuts,
                launcherState.cachedContacts,
                launcherState.folders,
                launcherState.settings.frequentIncludeApps,
                launcherState.settings.frequentIncludeShortcuts,
                launcherState.settings.frequentIncludeContacts,
                launcherState.settings.frequentIncludeFolders,
                launcherState.settings.frequentFolderLimit,
                appsByKey,
                resumeTick
            ) {
                if (isFrequentSmart) {
                    launcherState.topFrequentEntries(
                        limit = launcherState.settings.frequentFolderLimit,
                        availableAppKeys = appsByKey.keys
                    )
                } else {
                    emptyList()
                }
            }
            val heldFolderTileKey = remember(ui) {
                androidx.compose.runtime.derivedStateOf {
                    when (val p = ui.activeDrag?.payload) {
                        is DragPayload.FolderApp -> "folder_app:${p.folderId}:${p.appKey}"
                        is DragPayload.FolderShortcut -> "folder_sc:${p.folderId}:${p.shortcutId}"
                        is DragPayload.FolderContact -> "folder_contact:${p.folderId}:${p.lookupKey}"
                        is DragPayload.FolderSubfolder -> "folder_sub:${p.parentFolderId}:${p.childFolderId}"
                        else -> null
                    }
                }
            }.value
            val isDraggingOutOfFolder = remember(ui) {
                androidx.compose.runtime.derivedStateOf {
                    ui.activeDrag?.isDraggingOutOfFolder == true
                }
            }.value
            val displayFolder = if (folder.isDynamic) {
                resolveDynamicFolderSnapshot(folder, LocalBuiltinWidgetBridge.current)
            } else {
                folder
            }
            val parentFolderName = target.parentFolderId?.let { launcherState.folders[it]?.name }
            FolderOpenOverlay(
                folder = displayFolder,
                launcherState = launcherState,
                isLinked = isLinked,
                location = target.location,
                parentFolderName = parentFolderName,
                onNavigateBackToParent = if (ui.openFolderStack.size > 1) ({ ui.popFolder() }) else null,
                isDraggingOutOfFolder = isDraggingOutOfFolder,
                heldFolderTileKey = heldFolderTileKey,
                anchorRect = target.anchorRect,
                touchPosition = target.touchPosition,
                smartFrequentEntries = smartEntries,
                appsByKey = appsByKey,
                appIconByPackage = appIconByPackage,
                shortcutIcons = ui.shortcutIcons,
                cachedContactPhotos = ui.cachedContactPhotos,
                appWidgetHost = appWidgetHost,
                appWidgetManager = appWidgetManager,
                initialReorderMode = ui.pendingReorderFolderId == folder.id,
                onReorderModeConsumed = {
                    if (ui.pendingReorderFolderId == folder.id) ui.pendingReorderFolderId = null
                },
                hasNotificationAccess = hasNotificationAccess,
                onDismiss = { ui.openFolderTarget = null },
                onLaunchApp = onLaunchOrPreviewApp,
                onLaunchPinnedShortcut = { sc ->
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    onLaunchPinnedShortcut(sc)
                },
                onOpenContact = onOpenContact,
                onOpenSubfolder = { sub -> ui.pushNestedFolder(sub.id) },
                dragCallbacks = FolderOverlayDragCallbacks(
                    onStartDrag = { payload, startPos ->
                        ui.dismissImmediateOverlays()
                        val rootStart = ui.layout.lastTouchRootPos ?: startPos
                        if (launcherState.settings.lockLayoutEditing) {
                            ui.showImmediateLongPressOverlay(payload, stateHolder, appsByKey, rootStart)
                        } else {
                            val threshold = resolveDragThresholdPx(payload)
                            val handoffDist = (rootStart - startPos).getDistance()
                            ui.activeDrag = ActiveDrag(
                                payload = payload,
                                currentPosition = rootStart,
                                startPosition = startPos,
                                totalDistancePx = handoffDist,
                                promotedToHome = handoffDist >= threshold,
                                dragThresholdPx = threshold
                            )
                        }
                    },
                    onEndDrag = onEndDrag
                ),
                widgetCallbacks = FolderOverlayWidgetCallbacks(
                    onAddWidget = { ui.openDialog(LauncherDialog.WidgetPicker(WidgetDestination.FolderTarget(folder.id))) },
                    onResizeWidget = { fwId, deltaDp -> stateHolder.resizeFolderWidget(folder.id, fwId, deltaDp) },
                    onOpenWidgetSettings = callbacks.onOpenWidgetSettings,
                    onToggleWidgetPadding = { fwId -> stateHolder.toggleFolderWidgetPadding(folder.id, fwId) },
                    onMoveWidgetToHome = { fwId ->
                        if (stateHolder.moveFolderWidgetToHome(folder.id, fwId, currentPageIndex)) {
                            ui.openFolderTarget = null
                            ui.isDrawerOpen = false
                            callbacks.onShowToast("Moved widget to Page ${currentPageIndex + 1}")
                        }
                    },
                    onRebindWidget = { fw ->
                        fw.providerComponent?.let { comp ->
                            callbacks.onRequestRebindWidget(comp, WidgetDestination.RebindFolderWidget(folder.id, fw.id))
                        }
                    },
                    onRemoveWidget = { fwId -> stateHolder.removeWidgetFromFolder(folder.id, fwId) }
                ),
                menuCallbacks = FolderOverlayMenuCallbacks(
                    onRename = { ui.openDialog(LauncherDialog.RenameFolder(folder.id)) },
                    onManageItems = { ui.openDialog(LauncherDialog.ManageFolderApps(folder.id)) },
                    onCreateSubfolder = if (!isSmart) ({ ui.openDialog(LauncherDialog.CreateSubfolder(folder.id)) }) else null,
                    onConfigureDynamicFolder = if (folder.isDynamic) {
                        {
                            ui.openFolderTarget = null
                            ui.openDialog(
                                LauncherDialog.ItemsWidgetEditor(
                                    pageIndex = currentPageIndex,
                                    editingFolderId = folder.id,
                                    isDynamicFolder = true,
                                    existing = folder.dynamicConfig
                                )
                            )
                        }
                    } else {
                        null
                    },
                    onFolderSettings = { ui.openDialog(LauncherDialog.FolderSettings(folder.id)) },
                    onUpdateCustomOrder = { tokens -> stateHolder.updateFolderCustomOrder(folder.id, tokens) },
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
                    onDeleteOrUnlink = {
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
                    onDeleteEverywhere = if (!isSmart) ({ ui.openDialog(LauncherDialog.DeleteFolderConfirm(folder.id)) }) else null,
                    onResetFrequent = if (isFrequentSmart) {
                        {
                            stateHolder.clearUsageHistory()
                            callbacks.onShowToast("Frequent history cleared")
                        }
                    } else null,
                    onPreviewAllNotifications = if (isNotifSmart) {
                        {
                            ui.openFolderTarget = null
                            ui.isDrawerOpen = false
                            ui.drawerAutoFocusSearch = false
                            ui.openDialog(LauncherDialog.AllNotifications)
                        }
                    } else null,
                    onClearAllNotifications = if (isNotifSmart) {
                        {
                            NotificationHub.clearAllClearable()
                            callbacks.onShowToast("Cleared notifications")
                        }
                    } else null,
                    onRequestNotificationAccess = if (isNotifSmart) ({ dispatch(LauncherCommand.RequestNotificationAccess) }) else null
                )
            )
        }
    }
}
