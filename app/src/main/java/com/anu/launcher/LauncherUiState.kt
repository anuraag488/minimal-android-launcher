package com.anu.launcher

import android.content.Context
import android.content.pm.LauncherApps
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntSize
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.UpcomingCalendarEvent
import com.anu.launcher.data.WeatherUiState
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.ActiveDrag
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AppShortcutItem
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.ContactInfo
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.CreateShortcutActivityItem
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.PinDestination
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.RecentSearchItem
import com.anu.launcher.model.WidgetDestination
import com.anu.launcher.model.WidgetProviderItem
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationActionItem
import com.anu.launcher.ui.components.LauncherSettingsSection
import com.anu.launcher.model.NotificationCardItemContainer
import com.anu.launcher.ui.components.RuleEditorSheetSeed
import com.anu.launcher.ui.screens.ActiveAzPadOverlayState


internal data class FolderContextTarget(
    val folderId: String,
    val location: FolderLocation,
    val anchorRect: Rect? = null,
    val recentSearchItemId: String? = null,
    val parentFolderId: String? = null,
    val touchPosition: Offset? = null,
    val canvasContainerId: String? = null,
    val canvasIconId: String? = null
)

internal data class AppMenuTarget(
    val app: AppInfo,
    val homeItemId: String?,
    val folderId: String? = null,
    val isInDrawer: Boolean = false,
    val anchorRect: Rect? = null,
    val recentSearchItemId: String? = null,
    val canvasContainerId: String? = null,
    val canvasIconId: String? = null,
    val touchPosition: Offset? = null
)

internal data class PinnedShortcutMenuTarget(
    val shortcutId: String,
    val homeItemId: String?,
    val folderId: String? = null,
    val isInDrawer: Boolean = false,
    val isMostUsedOnly: Boolean = false,
    val anchorRect: Rect? = null,
    val recentSearchItemId: String? = null,
    val canvasContainerId: String? = null,
    val canvasIconId: String? = null,
    val touchPosition: Offset? = null
)

internal data class ContactMenuTarget(
    val contact: CachedContact,
    val homeItemId: String? = null,
    val folderId: String? = null,
    val isInDrawer: Boolean = false,
    val isMostUsedOnly: Boolean = false,
    val anchorRect: Rect? = null,
    val recentSearchItemId: String? = null,
    val canvasContainerId: String? = null,
    val canvasIconId: String? = null,
    val touchPosition: Offset? = null
)

internal data class CanvasWidgetMenuTarget(
    val containerId: String,
    val slotId: String,
    val anchorRect: Rect? = null,
    val touchPosition: Offset? = null
)

internal class LauncherActivityCallbacks(
    val onRequestAddWidget: (WidgetProviderItem, WidgetDestination) -> Unit,
    val onRequestCreateShortcutActivity: (CreateShortcutActivityItem, PinDestination) -> Unit,
    val onRequestRebindWidget: (String, WidgetDestination) -> Unit,
    val onOpenWidgetSettings: (Int) -> Unit,
    val onUpdateSystemBarAppearance: (lightStatusBarIcons: Boolean, lightNavBarIcons: Boolean) -> Unit,
    val onUpdateWindowBackdropBlur: (blurRadiusPx: Int) -> Unit = {},
    val onLaunchApp: (AppInfo) -> Unit,
    val onLaunchShortcut: (AppShortcutItem) -> Unit,
    val onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    val onDismissSystemPinRequest: () -> Unit,
    val onAcceptSystemPinRequest: (LauncherApps.PinItemRequest, PinDestination) -> Unit,
    val onOpenAppInfo: (AppInfo) -> Unit,
    val onUninstallApp: (AppInfo) -> Unit,
    val onChangeWallpaper: () -> Unit,
    val onOpenDefaultHomeSettings: () -> Unit,
    val onRestartLauncher: () -> Unit,
    val onBackupLayout: (includeApiKeys: Boolean) -> Unit,
    val onRestoreLayout: () -> Unit,
    val onExportDebugLogs: () -> Unit,
    val onExportErrorLogs: () -> Unit,
    val onClearCrashLog: () -> Unit,
    val onRequestLocationPermission: () -> Unit,
    val onRequestCalendarPermission: () -> Unit,
    val onRequestContactsPermission: () -> Unit,
    val onRequestCreateContact: (PinDestination?) -> Unit,
    val onOpenContact: (CachedContact) -> Unit,
    val onDialContact: (String) -> Unit,
    val onMessageContact: (String) -> Unit,
    val onOpenCalendarEvent: (UpcomingCalendarEvent) -> Unit,
    val onOpenCalendarApp: () -> Unit,
    val onOpenWeatherDetails: (String?) -> Unit,
    val onOpenNotificationAccessSettings: () -> Unit,
    val onOpenAccessibilitySettings: () -> Unit,
    val onRequestWallpaperBlurPermission: () -> Unit = {},
    val onOpenNotification: (ActiveNotificationItem) -> Unit,
    val onTriggerNotificationAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    val onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit,
    val onLockScreen: () -> Unit,
    val onPullNotifications: () -> Unit = {},
    val onPullStatusBar: () -> Unit = {},
    val onOpenRecents: () -> Unit = {},
    val onShowToast: (String) -> Unit
)

internal class LauncherUiState {
    var allApps by mutableStateOf<List<AppInfo>>(emptyList())
    var refreshTrigger by mutableIntStateOf(0)

    var isDrawerOpen by mutableStateOf(false)
    var drawerAutoFocusSearch by mutableStateOf(false)
    var drawerSearchQuery by mutableStateOf("")
    var drawerAzFilterLetter by mutableStateOf<String?>(null)
    var drawerFilterMode by mutableStateOf(DrawerFilterMode.ALL)
    val widgetSearchQueries = mutableStateMapOf<String, String>()
    val widgetAzFilterLetters = mutableStateMapOf<String, String>()
    val widgetFilterModes = mutableStateMapOf<String, DrawerFilterMode>()
    var focusedDrawerWidgetId by mutableStateOf<String?>(null)
    var activeWidgetAzPadOverlay by mutableStateOf<ActiveAzPadOverlayState?>(null)
    var resizingWidgetId by mutableStateOf<String?>(null)
    var editingSmartHubWidgetId by mutableStateOf<String?>(null)
    var pickingCanvasIconsContainerId by mutableStateOf<String?>(null)
    var widgetMenuTargetId by mutableStateOf<String?>(null)
    var widgetMenuSmartHubContainerToken by mutableStateOf<String?>(null)
    var canvasWidgetMenuTarget by mutableStateOf<CanvasWidgetMenuTarget?>(null)

    var activeDrag by mutableStateOf<ActiveDrag?>(null)
    var rootSize by mutableStateOf(IntSize.Zero)
    // Plain maps/floats (not Compose snapshot state) so scroll-time onGloballyPositioned
    // updates NEVER trigger LauncherRoot/HomeScreen/AppDrawerOverlay recompositions.
    val pageGridBounds = HashMap<Int, Rect>()
    val pageScrollOffsetsPx = HashMap<Int, Float>()
    val pageScrollControllers = HashMap<String, Pair<() -> Boolean, () -> Unit>>()
    val drawerWidgetScrollControllers = HashMap<String, Pair<() -> Boolean, () -> Unit>>()
    val drawerWidgetSearchOverlayClosers = HashMap<String, Pair<() -> Boolean, () -> Unit>>()
    val notifCardScrollControllers = HashMap<String, Pair<() -> Boolean, () -> Unit>>()
    var fullDrawerScrollController: Pair<() -> Boolean, () -> Unit>? = null
    var fullDrawerSearchOverlayCloser: Pair<() -> Boolean, () -> Unit>? = null
    val homeTileBounds = HashMap<String, Rect>()
    val drawerTileBounds = HashMap<String, Rect>()
    val topPagePillBounds = HashMap<String, Rect>()
    var topActionRowBottomY: Float = 0f
    var fullDrawerTopY: Float = 0f
    var embeddedDrawerTopY: Float = 0f
    var lastTouchRootPos: Offset? = null

    var isHomeMenuOpen by mutableStateOf(false)
    var isPagesOverviewOpen by mutableStateOf(false)
    var activePopupWidgetShortcutId by mutableStateOf<String?>(null)
    var launcherActionPickerDestination by mutableStateOf<PinDestination?>(null)
    var isBackupExportConfirmOpen by mutableStateOf(false)
    var isHomeAddItemPickerOpen by mutableStateOf(false)
    var pickerAutoSelectToken by mutableStateOf<Pair<Int, String>?>(null)

    fun emitPickerAutoSelect(token: String) {
        val nextTick = (pickerAutoSelectToken?.first ?: 0) + 1
        pickerAutoSelectToken = nextTick to token
    }
    var isSettingsOpen by mutableStateOf(false)
    var initialSettingsSection by mutableStateOf<LauncherSettingsSection?>(null)

    fun openSettings(section: LauncherSettingsSection? = null) {
        initialSettingsSection = section
        isSettingsOpen = true
    }
    var isWeatherConfigOpen by mutableStateOf(false)
    var isNotificationRulesOpen by mutableStateOf(false)
    var notificationRuleEditorSeed by mutableStateOf<RuleEditorSheetSeed?>(null)
    var isNotificationContainersOpen by mutableStateOf(false)
    var notificationContainersTargetCardId by mutableStateOf<String?>(null)

    fun openNotificationContainers(cardId: String? = null) {
        notificationContainersTargetCardId = cardId
        isNotificationContainersOpen = true
    }

    var sectionSettingsTargetCardId by mutableStateOf<String?>(null)
    var isEditingWeatherCalendarContainer by mutableStateOf(false)
    var isEditingNotificationsContainer by mutableStateOf(false)
    var isEditingAppDrawerContainer by mutableStateOf(false)

    fun openWeatherCalendarSectionSettings(cardId: String? = null) {
        sectionSettingsTargetCardId = cardId
        isEditingWeatherCalendarContainer = true
    }

    fun openNotificationsSectionSettings(cardId: String? = null) {
        sectionSettingsTargetCardId = cardId
        isEditingNotificationsContainer = true
    }

    fun openAppDrawerSectionSettings(cardId: String? = null) {
        sectionSettingsTargetCardId = cardId
        isEditingAppDrawerContainer = true
    }

    var editingNotificationContainer by mutableStateOf<NotificationCardItemContainer?>(null)
    var isCreatingNotificationContainer by mutableStateOf(false)
    var configuringNotificationCardId by mutableStateOf<String?>(null)
    var configuringNotificationsWidgetId by mutableStateOf<String?>(null)
    var configuringAppDrawerWidgetId by mutableStateOf<String?>(null)
    var isSnoozedQueueOpen by mutableStateOf(false)
    var appNotificationDialogTarget by mutableStateOf<AppInfo?>(null)
    var isAllNotificationsDialogOpen by mutableStateOf(false)
    var isNotificationHistoryOpen by mutableStateOf(false)
    var isLogViewerOpen by mutableStateOf(false)
    var isReorderPinnedDrawerOpen by mutableStateOf(false)
    var openFolderStack by mutableStateOf<List<FolderContextTarget>>(emptyList())
    var openFolderTarget: FolderContextTarget?
        get() = openFolderStack.lastOrNull()
        set(value) {
            openFolderStack = if (value == null) emptyList() else listOf(value)
        }
    var folderOptionsTarget by mutableStateOf<FolderContextTarget?>(null)
    var renameFolderId by mutableStateOf<String?>(null)
    var manageAppsFolderId by mutableStateOf<String?>(null)
    var folderSettingsFolderId by mutableStateOf<String?>(null)
    var folderIconPickerFolderId by mutableStateOf<String?>(null)
    var pendingReorderFolderId by mutableStateOf<String?>(null)
    var creatingFolderLocation by mutableStateOf<FolderLocation?>(null)
    var creatingSubfolderParentId by mutableStateOf<String?>(null)
    var movingFolderToParentId by mutableStateOf<String?>(null)

    fun pushNestedFolder(childFolderId: String) {
        val current = openFolderStack.lastOrNull() ?: return
        if (openFolderStack.any { it.folderId == childFolderId }) return
        openFolderStack = openFolderStack + FolderContextTarget(
            folderId = childFolderId,
            location = current.location,
            anchorRect = current.anchorRect,
            parentFolderId = current.folderId,
            touchPosition = lastTouchRootPos ?: current.touchPosition
        )
    }

    fun popFolder() {
        if (openFolderStack.isNotEmpty()) {
            openFolderStack = openFolderStack.dropLast(1)
        }
    }
    var movingWidgetToFolderId by mutableStateOf<String?>(null)
    var shortcutMenuTarget by mutableStateOf<PinnedShortcutMenuTarget?>(null)
    var contactMenuTarget by mutableStateOf<ContactMenuTarget?>(null)
    var pendingDeleteFolderId by mutableStateOf<String?>(null)
    var pendingDeleteShortcutId by mutableStateOf<String?>(null)
    var pendingDeleteContactLookupKey by mutableStateOf<String?>(null)
    var pendingRemovePageIndex by mutableStateOf<Int?>(null)
    var shortcutIcons by mutableStateOf<Map<String, ImageBitmap?>>(emptyMap())
    var cachedContactPhotos by mutableStateOf<Map<String, ImageBitmap?>>(emptyMap())
    var appShortcutSearchResults by mutableStateOf<List<AvailableAppShortcutItem>>(emptyList())
    var pendingPinSearchShortcut by mutableStateOf<AvailableAppShortcutItem?>(null)
    var contactSearchResults by mutableStateOf<List<ContactInfo>>(emptyList())

    var weatherRefreshTick by mutableIntStateOf(0)
    var lastHandledWeatherRefreshTick by mutableIntStateOf(0)
    var weatherScheduleTick by mutableIntStateOf(0)
    var weatherState by mutableStateOf<WeatherUiState>(WeatherUiState.Loading())
    var lastWeatherFetchKey by mutableStateOf("")
    var upcomingCalendarEvents by mutableStateOf<List<UpcomingCalendarEvent>>(emptyList())

    var appMenuTarget by mutableStateOf<AppMenuTarget?>(null)
    var appMenuShortcuts by mutableStateOf<List<AppShortcutItem>>(emptyList())
    var appMenuCreateShortcuts by mutableStateOf<List<CreateShortcutActivityItem>>(emptyList())
    var appMenuWidgets by mutableStateOf<List<WidgetProviderItem>>(emptyList())
    var hasShortcutPermission by mutableStateOf(false)

    var widgetPickerDestination by mutableStateOf<WidgetDestination?>(null)
    var availableWidgets by mutableStateOf<List<WidgetProviderItem>>(emptyList())
    var isLoadingWidgets by mutableStateOf(false)

    var shortcutPickerDestination by mutableStateOf<PinDestination?>(null)
    var availableAppShortcuts by mutableStateOf<List<AvailableAppShortcutItem>>(emptyList())
    var availableCreateShortcuts by mutableStateOf<List<CreateShortcutActivityItem>>(emptyList())
    var isLoadingShortcuts by mutableStateOf(false)
    var shortcutPickerHasHostPerm by mutableStateOf(false)

    var contactPickerDestination by mutableStateOf<PinDestination?>(null)
    var availableContacts by mutableStateOf<List<ContactInfo>>(emptyList())
    var isLoadingContacts by mutableStateOf(false)

    fun dismissImmediateOverlays() {
        appMenuTarget = null
        folderOptionsTarget = null
        shortcutMenuTarget = null
        contactMenuTarget = null
        widgetMenuTargetId = null
        widgetMenuSmartHubContainerToken = null
        canvasWidgetMenuTarget = null
    }

    fun hasAnyModalOverlayOpen(): Boolean =
        activeDrag != null ||
            isDrawerOpen ||
            openFolderTarget != null ||
            isPagesOverviewOpen ||
            activePopupWidgetShortcutId != null ||
            resizingWidgetId != null ||
            editingSmartHubWidgetId != null ||
            activeWidgetAzPadOverlay != null ||
            appMenuTarget != null ||
            folderOptionsTarget != null ||
            shortcutMenuTarget != null ||
            contactMenuTarget != null ||
            widgetMenuTargetId != null ||
            canvasWidgetMenuTarget != null ||
            isHomeMenuOpen ||
            isSettingsOpen ||
            isWeatherConfigOpen ||
            isNotificationRulesOpen ||
            notificationRuleEditorSeed != null ||
            isNotificationContainersOpen ||
            isEditingWeatherCalendarContainer ||
            isEditingNotificationsContainer ||
            isEditingAppDrawerContainer ||
            editingNotificationContainer != null ||
            isCreatingNotificationContainer ||
            configuringNotificationCardId != null ||
            configuringNotificationsWidgetId != null ||
            configuringAppDrawerWidgetId != null ||
            pickingCanvasIconsContainerId != null ||
            isSnoozedQueueOpen ||
            appNotificationDialogTarget != null ||
            isAllNotificationsDialogOpen ||
            isNotificationHistoryOpen ||
            isLogViewerOpen ||
            isReorderPinnedDrawerOpen ||
            isHomeAddItemPickerOpen ||
            isBackupExportConfirmOpen ||
            launcherActionPickerDestination != null ||
            renameFolderId != null ||
            manageAppsFolderId != null ||
            folderSettingsFolderId != null ||
            folderIconPickerFolderId != null ||
            pendingReorderFolderId != null ||
            creatingFolderLocation != null ||
            creatingSubfolderParentId != null ||
            movingFolderToParentId != null ||
            movingWidgetToFolderId != null ||
            pendingDeleteFolderId != null ||
            pendingDeleteShortcutId != null ||
            pendingDeleteContactLookupKey != null ||
            pendingRemovePageIndex != null ||
            pendingPinSearchShortcut != null ||
            widgetPickerDestination != null ||
            shortcutPickerDestination != null ||
            contactPickerDestination != null

    fun dismissAllModalOverlays() {
        activeDrag = null
        dismissImmediateOverlays()
        openFolderTarget = null
        isPagesOverviewOpen = false
        activePopupWidgetShortcutId = null
        resizingWidgetId = null
        editingSmartHubWidgetId = null
        activeWidgetAzPadOverlay = null
        isHomeMenuOpen = false
        isSettingsOpen = false
        initialSettingsSection = null
        isWeatherConfigOpen = false
        isNotificationRulesOpen = false
        notificationRuleEditorSeed = null
        isNotificationContainersOpen = false
        notificationContainersTargetCardId = null
        sectionSettingsTargetCardId = null
        isEditingWeatherCalendarContainer = false
        isEditingNotificationsContainer = false
        isEditingAppDrawerContainer = false
        editingNotificationContainer = null
        isCreatingNotificationContainer = false
        configuringNotificationCardId = null
        configuringNotificationsWidgetId = null
        configuringAppDrawerWidgetId = null
        pickingCanvasIconsContainerId = null
        isSnoozedQueueOpen = false
        appNotificationDialogTarget = null
        isAllNotificationsDialogOpen = false
        isNotificationHistoryOpen = false
        isLogViewerOpen = false
        isReorderPinnedDrawerOpen = false
        isHomeAddItemPickerOpen = false
        isBackupExportConfirmOpen = false
        launcherActionPickerDestination = null
        renameFolderId = null
        manageAppsFolderId = null
        folderSettingsFolderId = null
        folderIconPickerFolderId = null
        pendingReorderFolderId = null
        creatingFolderLocation = null
        creatingSubfolderParentId = null
        movingFolderToParentId = null
        movingWidgetToFolderId = null
        pendingDeleteFolderId = null
        pendingDeleteShortcutId = null
        pendingDeleteContactLookupKey = null
        pendingRemovePageIndex = null
        pendingPinSearchShortcut = null
        widgetPickerDestination = null
        shortcutPickerDestination = null
        contactPickerDestination = null
        if (isDrawerOpen) {
            isDrawerOpen = false
            drawerAutoFocusSearch = false
            drawerSearchQuery = ""
            drawerAzFilterLetter = null
            drawerFilterMode = DrawerFilterMode.ALL
        }
    }

    private fun closestDrawerRect(candidates: List<Rect?>, touchPos: Offset?): Rect? {
        val valid = candidates.filterNotNull()
        if (valid.isEmpty()) return touchPos?.let { Rect(it.x - 42f, it.y - 42f, it.x + 42f, it.y + 42f) }
        if (touchPos == null || valid.size == 1) return valid.first()
        return valid.minByOrNull { r ->
            val dx = r.center.x - touchPos.x
            val dy = r.center.y - touchPos.y
            dx * dx + dy * dy
        }
    }

    fun resolveAnchorRect(payload: DragPayload, touchPos: Offset? = null): Rect? {
        val touchFallback = touchPos?.let { Rect(it.x - 42f, it.y - 42f, it.x + 42f, it.y + 42f) }
        return when (payload) {
            is DragPayload.HomeApp -> homeTileBounds["${payload.sourcePageIndex}:${payload.itemId}"] ?: touchFallback
            is DragPayload.HomeFolder -> homeTileBounds["${payload.sourcePageIndex}:${payload.itemId}"] ?: touchFallback
            is DragPayload.HomePinnedShortcut -> homeTileBounds["${payload.sourcePageIndex}:${payload.itemId}"] ?: touchFallback
            is DragPayload.HomeContact -> homeTileBounds["${payload.sourcePageIndex}:${payload.itemId}"] ?: touchFallback
            is DragPayload.DrawerFolder -> closestDrawerRect(
                listOf(
                    drawerTileBounds["hidden_folder:${payload.folderId}"],
                    drawerTileBounds["folder:${payload.folderId}"],
                    drawerTileBounds["recent_folder:${payload.folderId}"]
                ),
                touchPos
            )
            is DragPayload.DrawerApp -> closestDrawerRect(
                listOf(
                    drawerTileBounds["pinned_app:${payload.appKey}"],
                    drawerTileBounds["notified_app:${payload.appKey}"],
                    drawerTileBounds["most_used_app:${payload.appKey}"],
                    drawerTileBounds["recent_app:${payload.appKey}"],
                    drawerTileBounds["app:${payload.appKey}"]
                ),
                touchPos
            )
            is DragPayload.DrawerShortcut -> closestDrawerRect(
                listOf(
                    drawerTileBounds["pinned_sc:${payload.shortcutId}"],
                    drawerTileBounds["most_used_sc:${payload.shortcutId}"],
                    drawerTileBounds["recent_sc:${payload.shortcutId}"],
                    drawerTileBounds["shortcut:${payload.shortcutId}"]
                ),
                touchPos
            )
            is DragPayload.DrawerContact -> closestDrawerRect(
                listOf(
                    drawerTileBounds["most_used_contact:${payload.lookupKey}"],
                    drawerTileBounds["recent_contact:${payload.lookupKey}"],
                    drawerTileBounds["contact:${payload.lookupKey}"]
                ),
                touchPos
            )
            is DragPayload.FolderApp,
            is DragPayload.FolderShortcut,
            is DragPayload.FolderContact,
            is DragPayload.FolderSubfolder -> touchFallback
            is DragPayload.HomeWidget,
            is DragPayload.HomeNotificationCard,
            is DragPayload.HomeWeatherCalendarWidget,
            is DragPayload.HomeNotificationsWidget,
            is DragPayload.HomeAppDrawerWidget -> touchFallback
        }
    }

    fun resolveHomeFolderRect(state: LauncherState, pageIndex: Int, folderId: String): Rect? {
        val ref = state.pages.getOrNull(pageIndex)?.items
            ?.firstOrNull { it is HomeItem.FolderRef && it.folderId == folderId }
            ?: return null
        return homeTileBounds["$pageIndex:${ref.id}"]
    }

    fun showImmediateLongPressOverlay(
        payload: DragPayload,
        stateHolder: LauncherStateHolder,
        appsByKey: Map<String, AppInfo>,
        touchPos: Offset? = null
    ) {
        val anchor = resolveAnchorRect(payload, touchPos)
        val resolvedTouch = touchPos ?: lastTouchRootPos
        val recentIds = stateHolder.state.recentSearchItems
        when (payload) {
            is DragPayload.DrawerFolder -> {
                val recentId = recentIds.firstOrNull { it is RecentSearchItem.Folder && it.folderId == payload.folderId }?.id
                folderOptionsTarget = FolderContextTarget(
                    folderId = payload.folderId,
                    location = FolderLocation.DRAWER,
                    anchorRect = anchor,
                    recentSearchItemId = recentId,
                    touchPosition = resolvedTouch
                )
            }
            is DragPayload.HomeFolder -> {
                folderOptionsTarget = FolderContextTarget(
                    folderId = payload.folderId,
                    location = FolderLocation.HOME,
                    anchorRect = anchor,
                    touchPosition = resolvedTouch
                )
            }
            is DragPayload.DrawerApp -> {
                val recentId = recentIds.firstOrNull { it is RecentSearchItem.App && it.appKey == payload.appKey }?.id
                appsByKey[payload.appKey]?.let { app ->
                    appMenuTarget = AppMenuTarget(
                        app = app,
                        homeItemId = null,
                        isInDrawer = true,
                        anchorRect = anchor,
                        recentSearchItemId = recentId,
                        touchPosition = resolvedTouch
                    )
                }
            }
            is DragPayload.DrawerShortcut -> {
                val inDrawer = stateHolder.state.isShortcutInDrawer(payload.shortcutId)
                val recentId = recentIds.firstOrNull { it is RecentSearchItem.Shortcut && it.shortcutId == payload.shortcutId }?.id
                shortcutMenuTarget = PinnedShortcutMenuTarget(
                    shortcutId = payload.shortcutId,
                    homeItemId = null,
                    folderId = null,
                    isInDrawer = inDrawer,
                    isMostUsedOnly = !inDrawer,
                    anchorRect = anchor,
                    recentSearchItemId = recentId,
                    touchPosition = resolvedTouch
                )
            }
            is DragPayload.HomeApp -> {
                appsByKey[payload.appKey]?.let { app ->
                    appMenuTarget = AppMenuTarget(
                        app = app,
                        homeItemId = payload.itemId,
                        anchorRect = anchor,
                        touchPosition = resolvedTouch
                    )
                }
            }
            is DragPayload.HomePinnedShortcut -> {
                shortcutMenuTarget = PinnedShortcutMenuTarget(
                    shortcutId = payload.shortcutId,
                    homeItemId = payload.itemId,
                    folderId = null,
                    anchorRect = anchor,
                    touchPosition = resolvedTouch
                )
            }
            is DragPayload.DrawerContact -> {
                val live = stateHolder.state
                val recentId = recentIds.firstOrNull { it is RecentSearchItem.Contact && it.lookupKey == payload.lookupKey }?.id
                live.cachedContacts[payload.lookupKey]?.let { c ->
                    val inDrawer = live.isContactInDrawer(payload.lookupKey)
                    contactMenuTarget = ContactMenuTarget(
                        contact = c,
                        homeItemId = null,
                        folderId = null,
                        isInDrawer = inDrawer,
                        isMostUsedOnly = !inDrawer,
                        anchorRect = anchor,
                        recentSearchItemId = recentId,
                        touchPosition = resolvedTouch
                    )
                }
            }
            is DragPayload.HomeContact -> {
                stateHolder.state.cachedContacts[payload.lookupKey]?.let { c ->
                    contactMenuTarget = ContactMenuTarget(
                        contact = c,
                        homeItemId = payload.itemId,
                        folderId = null,
                        isInDrawer = false,
                        isMostUsedOnly = false,
                        anchorRect = anchor,
                        touchPosition = resolvedTouch
                    )
                }
            }
            is DragPayload.FolderApp -> {
                appsByKey[payload.appKey]?.let { app ->
                    appMenuTarget = AppMenuTarget(
                        app = app,
                        homeItemId = null,
                        folderId = if (payload.isSmartFolder) null else payload.folderId,
                        anchorRect = anchor,
                        touchPosition = resolvedTouch
                    )
                }
            }
            is DragPayload.FolderShortcut -> {
                shortcutMenuTarget = PinnedShortcutMenuTarget(
                    shortcutId = payload.shortcutId,
                    homeItemId = null,
                    folderId = if (payload.isSmartFolder) null else payload.folderId,
                    isInDrawer = false,
                    isMostUsedOnly = payload.isSmartFolder,
                    anchorRect = anchor,
                    touchPosition = resolvedTouch
                )
            }
            is DragPayload.FolderContact -> {
                stateHolder.state.cachedContacts[payload.lookupKey]?.let { c ->
                    contactMenuTarget = ContactMenuTarget(
                        contact = c,
                        homeItemId = null,
                        folderId = if (payload.isSmartFolder) null else payload.folderId,
                        isInDrawer = false,
                        isMostUsedOnly = payload.isSmartFolder,
                        anchorRect = anchor,
                        touchPosition = resolvedTouch
                    )
                }
            }
            is DragPayload.FolderSubfolder -> {
                folderOptionsTarget = FolderContextTarget(
                    folderId = payload.childFolderId,
                    location = payload.fromLocation,
                    anchorRect = anchor,
                    parentFolderId = payload.parentFolderId,
                    touchPosition = resolvedTouch
                )
            }
            is DragPayload.HomeWidget,
            is DragPayload.HomeNotificationCard,
            is DragPayload.HomeWeatherCalendarWidget,
            is DragPayload.HomeNotificationsWidget,
            is DragPayload.HomeAppDrawerWidget -> Unit
        }
    }
}

internal fun syncPinnedShortcutsForPkg(
    context: Context,
    stateHolder: LauncherStateHolder,
    pkg: String
) {
    if (pkg.isNotBlank() && pkg != LauncherBuiltinShortcuts.PACKAGE_NAME) {
        AppRepository.syncSystemPinnedShortcutsForPackage(
            context,
            pkg,
            stateHolder.referencedLauncherShortcutIdsForPackage(pkg)
        )
    }
}
