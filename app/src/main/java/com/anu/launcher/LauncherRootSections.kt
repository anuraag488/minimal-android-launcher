package com.anu.launcher

import android.appwidget.AppWidgetManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomePage
import com.anu.launcher.model.HoverTarget
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.UsageKeys
import com.anu.launcher.model.PinDestination
import com.anu.launcher.model.WidgetDestination
import com.anu.launcher.feature.home.HomePagesOverviewOverlay
import com.anu.launcher.feature.home.PopupWidgetDialog
import com.anu.launcher.feature.settings.LauncherSettingsSection
import com.anu.launcher.feature.drawer.AppDrawerOverlay
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherCornerRadiusDp
import com.anu.launcher.ui.theme.LocalLauncherTransitions
import com.anu.launcher.widget.LauncherAppWidgetHost
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.pager.PagerState
import androidx.compose.ui.graphics.ImageBitmap
import com.anu.launcher.model.LauncherState
import kotlinx.coroutines.CoroutineScope
import com.anu.launcher.data.addHomePage
import com.anu.launcher.data.addHomePageAtLeft
import com.anu.launcher.data.moveHomePage
import com.anu.launcher.data.recordContactInteraction
import com.anu.launcher.data.recordFolderOpen
import com.anu.launcher.data.removeHomePage
import com.anu.launcher.data.setPrimaryHomePage
import com.anu.launcher.data.updatePopupWidgetShortcutHeight
import com.anu.launcher.model.CachedContact
import com.anu.launcher.feature.drawer.AppDrawerOverlayActions
import com.anu.launcher.feature.drawer.AppDrawerOverlayData
import com.anu.launcher.feature.drawer.AppDrawerOverlayDragState
import com.anu.launcher.data.clearUsageHistory

internal fun openDrawerContactContextMenu(
    ui: LauncherUiState,
    state: LauncherState,
    contact: CachedContact
) {
    val inDrawer = state.isContactInDrawer(contact.lookupKey)
    ui.activeContextMenu = ContextMenuTarget.Contact(
        ContactMenuTarget(
            contact = contact,
            isInDrawer = inDrawer,
            isFrequentOnly = !inDrawer && state.hasActiveUsage(UsageKeys.forContact(contact.lookupKey))
        )
    )
}

@Composable
internal fun LauncherAppDrawerOverlayHost(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    appsByKey: Map<String, AppInfo>,
    hasContactsPermission: Boolean,
    resumeTick: Int,
    isDraggingOverHomeGlobal: Boolean,
    isDraggingDrawerAppInDrawerGlobal: Boolean,
    draggedDrawerAppKey: String?,
    draggedDrawerShortcutId: String?,
    draggedDrawerContactLookupKey: String?,
    hoverTarget: HoverTarget?,
    isEditLocked: Boolean,
    resolveDragThresholdPx: (DragPayload) -> Float,
    requestBackupLayout: () -> Unit,
    launchOrPreviewApp: (AppInfo) -> Unit,
    executePinnedShortcut: (PinnedShortcut) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onEndDragAction: (Boolean) -> Unit,
    callbacks: LauncherActivityCallbacks
) {
    val launcherState = stateHolder.state
    val context = LocalContext.current
    val latestAppsByKey by rememberUpdatedState(appsByKey)
    val latestIsEditLocked by rememberUpdatedState(isEditLocked)
    val latestResolveDragThresholdPx by rememberUpdatedState(resolveDragThresholdPx)
    val latestRequestBackupLayout by rememberUpdatedState(requestBackupLayout)
    val latestLaunchOrPreviewApp by rememberUpdatedState(launchOrPreviewApp)
    val latestExecutePinnedShortcut by rememberUpdatedState(executePinnedShortcut)
    val latestOnOpenContact by rememberUpdatedState(onOpenContact)
    val latestOnEndDragAction by rememberUpdatedState(onEndDragAction)

    val drawerActions = remember(ui, stateHolder, context, callbacks) {
        AppDrawerOverlayActions(
            onSelectFilterMode = { mode ->
                if (mode == DrawerFilterMode.HIDDEN && ui.drawerFilterMode != DrawerFilterMode.HIDDEN) {
                    stateHolder.runWithHiddenVaultUnlock(callbacks) {
                        ui.drawerAzFilterLetter = null
                        ui.drawerFilterMode = DrawerFilterMode.HIDDEN
                    }
                } else {
                    ui.drawerFilterMode = mode
                    if (mode != DrawerFilterMode.ALL) ui.drawerAzFilterLetter = null
                }
            },
            onSelectSortMode = { mode -> stateHolder.updateSettings { copy(drawerSortMode = mode) } },
            onSelectViewType = { viewType -> stateHolder.updateSettings { copy(drawerViewType = viewType) } },
            onSearchAutoFocusConsumed = { ui.drawerAutoFocusSearch = false },
            onRegisterBounds = { key, rect -> ui.layout.drawerTileBounds[key] = rect },
            onUnregisterBounds = { key -> ui.layout.drawerTileBounds.remove(key) },
            onRegisterTopY = { topY -> ui.layout.fullDrawerTopY = topY },
            onSearchQueryChange = { q ->
                ui.drawerSearchQuery = q
                if (q.isNotBlank()) ui.drawerAzFilterLetter = null
            },
            onSelectAzLetter = { ui.drawerAzFilterLetter = it },
            onClose = {
                ui.drawerSearchQuery = ""
                ui.drawerAutoFocusSearch = false
                ui.isDrawerOpen = false
            },
            onCreateFolder = { ui.openDialog(LauncherDialog.CreateFolder(FolderLocation.DRAWER)) },
            onReorderFavourites = { ui.openDialog(LauncherDialog.ReorderPinnedDrawer) },
            onAddShortcut = { ui.openDialog(LauncherDialog.ShortcutPicker(PinDestination.DrawerTarget)) },
            onAddContact = { ui.openDialog(LauncherDialog.ContactPicker(PinDestination.DrawerTarget)) },
            onCreateContact = { callbacks.onRequestCreateContact(null) },
            onOpenDrawerSections = { LauncherSettingsActivity.launch(context, initialSection = LauncherSettingsSection.APP_DRAWER) },
            onOpenSettings = { LauncherSettingsActivity.launch(context) },
            onBackupLayout = { latestRequestBackupLayout() },
            onRestoreLayout = callbacks.onRestoreLayout,
            onRequestContactsPermission = callbacks.onRequestContactsPermission,
            onLaunchApp = { app -> latestLaunchOrPreviewApp(app) },
            onLaunchPinnedShortcut = { sc ->
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                ui.drawerSearchQuery = ""
                latestExecutePinnedShortcut(sc)
            },
            onLaunchAvailableShortcut = { item ->
                launchAvailableShortcutRespectingLock(
                    context = context,
                    item = item,
                    stateHolder = stateHolder,
                    callbacks = callbacks,
                    beforeLaunch = {
                        ui.isDrawerOpen = false
                        ui.drawerAutoFocusSearch = false
                        ui.drawerSearchQuery = ""
                    }
                )
            },
            onPinAvailableShortcut = { item -> ui.openDialog(LauncherDialog.PinSearchShortcutConfirm(item)) },
            onOpenContact = { contact -> latestOnOpenContact(contact) },
            onDialContact = { contact ->
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                ui.drawerSearchQuery = ""
                stateHolder.recordContactInteraction(contact)
                val phone = contact.primaryPhone
                if (phone.isNullOrBlank()) callbacks.onOpenContact(contact) else callbacks.onDialContact(phone)
            },
            onMessageContact = { contact ->
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                ui.drawerSearchQuery = ""
                stateHolder.recordContactInteraction(contact)
                val phone = contact.primaryPhone
                if (phone.isNullOrBlank()) callbacks.onOpenContact(contact) else callbacks.onMessageContact(phone)
            },
            onLongPressContact = { contact ->
                openDrawerContactContextMenu(ui, stateHolder.state, contact)
            },
            onFolderClick = { folder ->
                stateHolder.recordFolderOpen(folder.id)
                val anchor = ui.layout.drawerTileBounds["folder:${folder.id}"] ?: ui.layout.drawerTileBounds["frequent_folder:${folder.id}"]
                ui.openFolderTarget = FolderContextTarget(
                    folderId = folder.id,
                    location = FolderLocation.DRAWER,
                    anchorRect = anchor,
                    touchPosition = ui.layout.lastTouchRootPos
                )
            },
            onClearUsageSuggestions = {
                stateHolder.clearUsageHistory()
                callbacks.onShowToast("Cleared Frequent history")
            },
            onStartDrag = { payload, startPos ->
                handleDrawerDragStart(
                    ui = ui,
                    stateHolder = stateHolder,
                    appsByKey = latestAppsByKey,
                    payload = payload,
                    startPos = startPos,
                    isEditLocked = latestIsEditLocked,
                    resolveDragThresholdPx = latestResolveDragThresholdPx
                )
            },
            onEndDrag = { wasShort -> latestOnEndDragAction(wasShort) },
            onRegisterScrollController = { isScrolled, scrollToTop ->
                ui.layout.fullDrawerScrollController = isScrolled to scrollToTop
            },
            onUnregisterScrollController = {
                ui.layout.fullDrawerScrollController = null
            },
            onRegisterSearchOverlayCloser = { isOpen, close ->
                ui.layout.fullDrawerSearchOverlayCloser = isOpen to close
            },
            onUnregisterSearchOverlayCloser = {
                ui.layout.fullDrawerSearchOverlayCloser = null
            }
        )
    }

    AppDrawerOverlay(
        state = launcherState,
        data = AppDrawerOverlayData(
            allApps = ui.allApps,
            appsByKey = appsByKey,
            shortcutIcons = ui.shortcutIcons,
            cachedContactPhotos = ui.cachedContactPhotos,
            appShortcutSearchResults = ui.appShortcutSearchResults,
            contactSearchResults = ui.contactSearchResults,
            hasContactsPermission = hasContactsPermission,
            searchQuery = ui.drawerSearchQuery,
            selectedAzLetter = ui.drawerAzFilterLetter,
            filterMode = ui.drawerFilterMode,
            autoFocusSearch = ui.drawerAutoFocusSearch,
            refreshKey = resumeTick
        ),
        drag = AppDrawerOverlayDragState(
            isDraggingOverHome = isDraggingOverHomeGlobal,
            isDraggingInOverlay = isDraggingDrawerAppInDrawerGlobal,
            draggedAppKey = draggedDrawerAppKey,
            draggedShortcutId = draggedDrawerShortcutId,
            draggedContactLookupKey = draggedDrawerContactLookupKey,
            hoverTarget = hoverTarget
        ),
        actions = drawerActions
    )
}

@Composable
internal fun BoxScope.LauncherSystemBarScrims(
    transparentStatusBar: Boolean,
    transparentNavigationBar: Boolean
) {
    if (transparentStatusBar && transparentNavigationBar) return
    val palette = LocalLauncherPalette.current
    val scrimColor = if (palette.isDark) Color.Black else palette.dialogSurface

    if (!transparentStatusBar) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .background(scrimColor)
        )
    }

    if (!transparentNavigationBar) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsBottomHeight(WindowInsets.navigationBars)
                .background(scrimColor)
        )
    }
}

@Composable
internal fun BoxScope.LauncherDragEdgeIndicator(
    dragEdgeDirection: Int,
    currentPageIndex: Int,
    pages: List<HomePage>
) {
    val palette = LocalLauncherPalette.current
    val canHopExisting = (dragEdgeDirection < 0 && currentPageIndex > 0) ||
        (dragEdgeDirection > 0 && currentPageIndex < pages.lastIndex)
    val currentPageHasItems = pages.getOrNull(currentPageIndex)?.items?.isNotEmpty() == true
    val canCreateNew = !canHopExisting && pages.size < HomeGridConfig.MAX_PAGES && currentPageHasItems
    if (canHopExisting || canCreateNew) {
        val edgeCornerDp = LocalLauncherCornerRadiusDp.current.coerceIn(0, 22).dp
        val edgeShape = remember(dragEdgeDirection, edgeCornerDp) {
            if (dragEdgeDirection < 0) {
                RoundedCornerShape(topEnd = edgeCornerDp, bottomEnd = edgeCornerDp)
            } else {
                RoundedCornerShape(topStart = edgeCornerDp, bottomStart = edgeCornerDp)
            }
        }
        Box(
            modifier = Modifier
                .align(if (dragEdgeDirection < 0) Alignment.CenterStart else Alignment.CenterEnd)
                .width(34.dp)
                .height(112.dp)
                .clip(edgeShape)
                .background(palette.primary.copy(alpha = 0.90f))
                .border(1.5.dp, palette.onPrimary.copy(alpha = 0.8f), edgeShape)
                .padding(horizontal = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            Text(
                text = when {
                    canCreateNew -> "+"
                    dragEdgeDirection < 0 -> if (isRtl) "P$currentPageIndex›" else "‹P$currentPageIndex"
                    else -> if (isRtl) "‹P${currentPageIndex + 2}" else "P${currentPageIndex + 2}›"
                },
                style = (if (canCreateNew) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelMedium).copy(
                    fontWeight = FontWeight.Bold
                ),
                color = palette.onPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun LauncherPagesOverviewHost(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    pagerState: PagerState,
    scope: CoroutineScope,
    currentPageIndex: Int,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    callbacks: LauncherActivityCallbacks
) {
        val launcherState = stateHolder.state
        val transitions = LocalLauncherTransitions.current
        HomePagesOverviewOverlay(
            state = launcherState,
            currentPageIndex = currentPageIndex,
            appsByKey = appsByKey,
            appIconByPackage = appIconByPackage,
            shortcutIcons = ui.shortcutIcons,
            cachedContactPhotos = ui.cachedContactPhotos,
            onSelectPage = { idx ->
                ui.isPagesOverviewOpen = false
                scope.launch {
                    if (transitions.enabled) {
                        pagerState.animateScrollToPage(idx)
                    } else {
                        pagerState.scrollToPage(idx)
                    }
                }
            },
            onSetPrimaryPage = { idx ->
                stateHolder.setPrimaryHomePage(idx)
                callbacks.onShowToast("Page ${idx + 1} set as main Home page")
            },
            onMovePage = { fromIdx, toIdx ->
                if (stateHolder.moveHomePage(fromIdx, toIdx)) {
                    scope.launch { pagerState.scrollToPage(toIdx) }
                }
            },
            onAddPageLeft = {
                if (stateHolder.addHomePageAtLeft()) {
                    scope.launch {
                        withFrameNanos { }
                        pagerState.scrollToPage(0)
                    }
                    callbacks.onShowToast("Added page on left")
                }
            },
            onAddPageRight = {
                val newIdx = stateHolder.addHomePage()
                scope.launch { pagerState.scrollToPage(newIdx) }
                callbacks.onShowToast("Added Grid Page ${newIdx + 1}")
            },
            onRemovePage = { targetIdx ->
                val targetPage = launcherState.pages.getOrNull(targetIdx)
                if (targetPage != null && launcherState.pages.size > 1) {
                    if (targetPage.items.isNotEmpty()) {
                        ui.openDialog(LauncherDialog.RemovePageConfirm(targetIdx))
                    } else if (stateHolder.removeHomePage(targetIdx)) {
                        scope.launch { pagerState.scrollToPage((targetIdx - 1).coerceAtLeast(0)) }
                    }
                }
            },
            onDismiss = { ui.isPagesOverviewOpen = false }
        )
}

@Composable
internal fun LauncherPopupWidgetDialogHost(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    appsByKey: Map<String, AppInfo>,
    callbacks: LauncherActivityCallbacks
) {
    ui.activePopupWidgetShortcutId?.let { scId ->
        val popupSc = stateHolder.pinnedShortcutsSlice[scId]
        if (popupSc == null || !LauncherBuiltinShortcuts.isPopupWidget(popupSc)) {
            androidx.compose.runtime.LaunchedEffect(scId) {
                ui.activePopupWidgetShortcutId = null
            }
        } else {
            val widgetPkg = remember(popupSc.popupWidgetId, popupSc.popupWidgetProvider) {
                val liveInfo = if (popupSc.popupWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    appWidgetManager.getAppWidgetInfo(popupSc.popupWidgetId)
                } else null
                liveInfo?.provider?.packageName
                    ?: popupSc.popupWidgetProvider?.substringBefore('/')?.takeIf { it.isNotBlank() }
            }
            val parentApp = remember(widgetPkg, appsByKey) {
                widgetPkg?.let { pkg -> appsByKey.values.firstOrNull { it.packageName == pkg } }
            }
            PopupWidgetDialog(
                shortcut = popupSc,
                appWidgetHost = appWidgetHost,
                appWidgetManager = appWidgetManager,
                openAppLabel = parentApp?.let { "Open ${it.label}" },
                onOpenApp = parentApp?.let { app ->
                    {
                        callbacks.onLaunchApp(app)
                    }
                },
                onWidgetSettings = { callbacks.onOpenWidgetSettings(popupSc.popupWidgetId) },
                onRestoreWidget = popupSc.popupWidgetProvider?.let { comp ->
                    {
                        callbacks.onRequestRebindWidget(
                            comp,
                            WidgetDestination.RebindPopupWidgetShortcut(popupSc.id)
                        )
                    }
                },
                onAdjustHeightDp = { nextH ->
                    stateHolder.updatePopupWidgetShortcutHeight(popupSc.id, nextH)
                },
                onDismiss = { ui.activePopupWidgetShortcutId = null }
            )
        }
    }
}


