package com.anu.launcher.shell

import android.content.Context
import android.content.pm.LauncherApps
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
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
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.UpcomingCalendarEvent
import com.anu.launcher.data.WeatherUiState
import com.anu.launcher.model.ActiveDrag
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AppShortcutItem
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.ContactInfo
import com.anu.launcher.model.CreateShortcutActivityItem
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.UsageKeys
import com.anu.launcher.model.ItemsWidgetConfig
import com.anu.launcher.model.PinDestination
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.WidgetDestination
import com.anu.launcher.model.WidgetProviderItem
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationActionItem
import com.anu.launcher.feature.notifications.RuleEditorSheetSeed
import com.anu.launcher.feature.drawer.ActiveAzPadOverlayState
import com.anu.launcher.model.ContactDynamicAction
import com.anu.launcher.model.DeviceProfileInfo
import com.anu.launcher.data.AtomicJsonFileStore
import kotlinx.coroutines.launch

internal data class FolderContextTarget(
    val folderId: String,
    val location: FolderLocation,
    val anchorRect: Rect? = null,
    val parentFolderId: String? = null,
    val touchPosition: Offset? = null,
    val homeItemId: String? = null
)

internal data class AppMenuTarget(
    val app: AppInfo,
    val homeItemId: String?,
    val folderId: String? = null,
    val isInDrawer: Boolean = false,
    val anchorRect: Rect? = null,
    val touchPosition: Offset? = null
)

internal data class PinnedShortcutMenuTarget(
    val shortcutId: String,
    val homeItemId: String?,
    val folderId: String? = null,
    val isInDrawer: Boolean = false,
    val isFrequentOnly: Boolean = false,
    val anchorRect: Rect? = null,
    val touchPosition: Offset? = null
)

internal data class ContactMenuTarget(
    val contact: CachedContact,
    val homeItemId: String? = null,
    val folderId: String? = null,
    val isInDrawer: Boolean = false,
    val isFrequentOnly: Boolean = false,
    val anchorRect: Rect? = null,
    val touchPosition: Offset? = null
)

internal sealed interface ContextMenuTarget {
    data class App(val target: AppMenuTarget) : ContextMenuTarget
    data class Folder(val target: FolderContextTarget) : ContextMenuTarget
    data class Shortcut(val target: PinnedShortcutMenuTarget) : ContextMenuTarget
    data class Contact(val target: ContactMenuTarget) : ContextMenuTarget
    data class HomeWidget(val itemId: String) : ContextMenuTarget
}

internal sealed interface LauncherDialog {
    data object HomeMenu : LauncherDialog
    data object HomeAddItemPicker : LauncherDialog
    data object BackupExportConfirm : LauncherDialog
    data object WeatherConfig : LauncherDialog
    data object WeatherForecast : LauncherDialog
    data object NotificationRules : LauncherDialog
    data class NotificationRuleEditor(val seed: RuleEditorSheetSeed) : LauncherDialog
    data object WeatherCalendarSectionSettings : LauncherDialog
    data object NotificationsSectionSettings : LauncherDialog
    data class ItemsWidgetEditor(
        val pageIndex: Int,
        val editingItemId: String? = null,
        val existing: ItemsWidgetConfig? = null
    ) : LauncherDialog
    data object DockEditor : LauncherDialog
    data object DrawerBarEditor : LauncherDialog
    data object SnoozedQueue : LauncherDialog
    data class AppNotifications(val app: AppInfo) : LauncherDialog
    data object AllNotifications : LauncherDialog
    data object NotificationHistory : LauncherDialog
    data object LogViewer : LauncherDialog
    data object ReorderPinnedDrawer : LauncherDialog
    data class RenameFolder(val folderId: String) : LauncherDialog
    data object ManageLockedApps : LauncherDialog
    data class ManageFolderApps(val folderId: String) : LauncherDialog
    data class FolderSettings(val folderId: String) : LauncherDialog
    data class CreateFolder(val location: FolderLocation) : LauncherDialog
    data class CreateSubfolder(val parentFolderId: String) : LauncherDialog
    data class MoveFolderToParent(val childFolderId: String) : LauncherDialog
    data class MoveWidgetToFolder(val widgetItemId: String) : LauncherDialog
    data class DeleteFolderConfirm(val folderId: String) : LauncherDialog
    data class DeleteShortcutConfirm(val shortcutId: String) : LauncherDialog
    data class UnavailableShortcut(
        val shortcutId: String,
        val title: String,
        val message: String,
        val canOpenParentApp: Boolean
    ) : LauncherDialog
    data class DeleteContactConfirm(val lookupKey: String) : LauncherDialog
    data class RemovePageConfirm(val pageIndex: Int) : LauncherDialog
    data class PinSearchShortcutConfirm(val item: AvailableAppShortcutItem) : LauncherDialog
    data class WidgetPicker(val destination: WidgetDestination) : LauncherDialog
    data class ShortcutPicker(val destination: PinDestination) : LauncherDialog
    data class ContactPicker(val destination: PinDestination) : LauncherDialog
    data class ContactActions(val contact: CachedContact) : LauncherDialog
    data class LauncherActionPicker(val destination: PinDestination) : LauncherDialog
}

@Immutable
internal class LauncherActivityCallbacks(
    // Widgets & shortcuts
    val onRequestAddWidget: (WidgetProviderItem, WidgetDestination) -> Unit,
    val onRequestCreateShortcutActivity: (CreateShortcutActivityItem, PinDestination) -> Unit,
    val onRequestRebindWidget: (String, WidgetDestination) -> Unit,
    val onOpenWidgetSettings: (Int) -> Unit,
    // System UI & backup
    val onUpdateSystemBarAppearance: (lightStatusBarIcons: Boolean, lightNavBarIcons: Boolean) -> Unit,
    val onUpdateWindowBackdropBlur: (blurRadiusPx: Int) -> Unit = {},
    val onBackupLayout: (includeApiKeys: Boolean) -> Unit,
    val onRestoreLayout: () -> Unit,
    val onExportDebugLogs: () -> Unit,
    // Apps & shortcuts
    val onLaunchApp: (AppInfo) -> Unit,
    val onLaunchShortcut: (AppShortcutItem) -> Unit,
    val onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    val onDismissSystemPinRequest: () -> Unit,
    val onAcceptSystemPinRequest: (LauncherApps.PinItemRequest, PinDestination) -> Unit,
    // Contacts, calendar & weather
    val onRequestLocationPermission: () -> Unit,
    val onRequestCalendarPermission: () -> Unit,
    val onRequestContactsPermission: () -> Unit,
    val onRequestCreateContact: (PinDestination?) -> Unit,
    val onOpenContact: (CachedContact) -> Unit,
    val onDialContact: (String) -> Unit,
    val onMessageContact: (String) -> Unit,
    val onLaunchContactDynamicAction: (ContactDynamicAction) -> Unit = {},
    // Notifications & accessibility
    val onOpenNotification: (ActiveNotificationItem) -> Unit,
    val onTriggerNotificationAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    val onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit,
    // Security, gestures & feedback
    val onLockScreen: () -> Unit,
    val onPullNotifications: () -> Unit = {},
    val onPullStatusBar: () -> Unit = {},
    val onOpenRecents: () -> Unit = {},
    val onAuthenticateUser: (title: String, subtitle: String, onSuccess: () -> Unit) -> Unit = { _, _, onSuccess -> onSuccess() },
    val onToggleProfileQuietMode: (serialNumber: Long, enableQuietMode: Boolean) -> Unit = { _, _ -> },
    val onOpenPrivateSpaceSettings: () -> Unit = {},
    val onShowToast: (String) -> Unit
)

@Stable
internal class LauncherUiState {
    val layout = LauncherLayoutRegistry()
    val catalog = LauncherAppCatalogState()
    val drawer = LauncherDrawerSessionState()
    val drag = LauncherGestureDragState()
    val overlays = LauncherOverlayNavigationState(layout)
    val feeds = LauncherLiveFeedsAndPickersState()

    var allApps: List<AppInfo>
        get() = catalog.allApps
        set(value) { catalog.allApps = value }
    var deviceProfiles: List<DeviceProfileInfo>
        get() = catalog.deviceProfiles
        set(value) { catalog.deviceProfiles = value }
    var profileRefreshTick: Int
        get() = catalog.profileRefreshTick
        set(value) { catalog.profileRefreshTick = value }
    var refreshTrigger: Int
        get() = catalog.refreshTrigger
        set(value) { catalog.refreshTrigger = value }
    var widgetPackageRefreshEpoch: Int
        get() = catalog.widgetPackageRefreshEpoch
        set(value) { catalog.widgetPackageRefreshEpoch = value }
    val widgetPackageEpochs get() = catalog.widgetPackageEpochs

    var isDrawerOpen: Boolean
        get() = drawer.isDrawerOpen
        set(value) { drawer.isDrawerOpen = value }
    var drawerAutoFocusSearch: Boolean
        get() = drawer.drawerAutoFocusSearch
        set(value) { drawer.drawerAutoFocusSearch = value }
    var drawerSearchQuery: String
        get() = drawer.drawerSearchQuery
        set(value) { drawer.drawerSearchQuery = value }
    var drawerAzFilterLetter: String?
        get() = drawer.drawerAzFilterLetter
        set(value) { drawer.drawerAzFilterLetter = value }
    var drawerFilterMode: DrawerFilterMode
        get() = drawer.drawerFilterMode
        set(value) { drawer.drawerFilterMode = value }
    var activeWidgetAzPadOverlay: ActiveAzPadOverlayState?
        get() = drawer.activeWidgetAzPadOverlay
        set(value) { drawer.activeWidgetAzPadOverlay = value }

    var resizingWidgetId: String?
        get() = drag.resizingWidgetId
        set(value) { drag.resizingWidgetId = value }
    var isResizeModeActive: Boolean
        get() = drag.isResizeModeActive
        set(value) { drag.isResizeModeActive = value }
    var activeDrag: ActiveDrag?
        get() = drag.activeDrag
        set(value) { drag.activeDrag = value }
    var rootSize: IntSize
        get() = drag.rootSize
        set(value) { drag.rootSize = value }

    var activeContextMenu: ContextMenuTarget?
        get() = overlays.activeContextMenu
        set(value) { overlays.activeContextMenu = value }
    val activeAppMenuTarget: AppMenuTarget?
        get() = overlays.activeAppMenuTarget
    var activeDialogs: List<LauncherDialog>
        get() = overlays.activeDialogs
        set(value) { overlays.activeDialogs = value }
    var isPagesOverviewOpen: Boolean
        get() = overlays.isPagesOverviewOpen
        set(value) { overlays.isPagesOverviewOpen = value }
    var activePopupWidgetShortcutId: String?
        get() = overlays.activePopupWidgetShortcutId
        set(value) { overlays.activePopupWidgetShortcutId = value }
    var pickerAutoSelectToken: Pair<Int, String>?
        get() = overlays.pickerAutoSelectToken
        set(value) { overlays.pickerAutoSelectToken = value }
    var openFolderStack: List<FolderContextTarget>
        get() = overlays.openFolderStack
        set(value) { overlays.openFolderStack = value }
    var openFolderTarget: FolderContextTarget?
        get() = overlays.openFolderTarget
        set(value) { overlays.openFolderTarget = value }
    var pendingReorderFolderId: String?
        get() = overlays.pendingReorderFolderId
        set(value) { overlays.pendingReorderFolderId = value }

    fun emitPickerAutoSelect(token: String) = overlays.emitPickerAutoSelect(token)
    fun openDialog(dialog: LauncherDialog) = overlays.openDialog(dialog)
    inline fun <reified T : LauncherDialog> closeDialog() = overlays.closeDialog<T>()
    inline fun <reified T : LauncherDialog> findDialog(): T? = overlays.findDialog<T>()
    inline fun <reified T : LauncherDialog> hasDialog(): Boolean = overlays.hasDialog<T>()
    fun openWeatherCalendarSectionSettings() = overlays.openDialog(LauncherDialog.WeatherCalendarSectionSettings)
    fun openNotificationsSectionSettings() = overlays.openDialog(LauncherDialog.NotificationsSectionSettings)
    fun pushNestedFolder(childFolderId: String) = overlays.pushNestedFolder(childFolderId)
    fun popFolder() = overlays.popFolder()

    var shortcutIcons: Map<String, ImageBitmap?>
        get() = catalog.shortcutIcons
        set(value) { catalog.shortcutIcons = value }
    var cachedContactPhotos: Map<String, ImageBitmap?>
        get() = catalog.cachedContactPhotos
        set(value) { catalog.cachedContactPhotos = value }
    var appShortcutSearchResults: List<AvailableAppShortcutItem>
        get() = drawer.appShortcutSearchResults
        set(value) { drawer.appShortcutSearchResults = value }
    var contactSearchResults: List<ContactInfo>
        get() = drawer.contactSearchResults
        set(value) { drawer.contactSearchResults = value }

    var weatherRefreshTick: Int
        get() = feeds.weatherRefreshTick
        set(value) { feeds.weatherRefreshTick = value }
    var lastHandledWeatherRefreshTick: Int
        get() = feeds.lastHandledWeatherRefreshTick
        set(value) { feeds.lastHandledWeatherRefreshTick = value }
    var weatherScheduleTick: Int
        get() = feeds.weatherScheduleTick
        set(value) { feeds.weatherScheduleTick = value }
    var weatherState: WeatherUiState
        get() = feeds.weatherState
        set(value) { feeds.weatherState = value }
    var lastWeatherFetchKey: String
        get() = feeds.lastWeatherFetchKey
        set(value) { feeds.lastWeatherFetchKey = value }
    var upcomingCalendarEvents: List<UpcomingCalendarEvent>
        get() = feeds.upcomingCalendarEvents
        set(value) { feeds.upcomingCalendarEvents = value }

    var appMenuShortcuts: List<AppShortcutItem>
        get() = feeds.appMenuShortcuts
        set(value) { feeds.appMenuShortcuts = value }
    var appMenuCreateShortcuts: List<CreateShortcutActivityItem>
        get() = feeds.appMenuCreateShortcuts
        set(value) { feeds.appMenuCreateShortcuts = value }
    var appMenuWidgets: List<WidgetProviderItem>
        get() = feeds.appMenuWidgets
        set(value) { feeds.appMenuWidgets = value }
    var hasShortcutPermission: Boolean
        get() = feeds.hasShortcutPermission
        set(value) { feeds.hasShortcutPermission = value }

    var availableWidgets: List<WidgetProviderItem>
        get() = feeds.availableWidgets
        set(value) { feeds.availableWidgets = value }
    var isLoadingWidgets: Boolean
        get() = feeds.isLoadingWidgets
        set(value) { feeds.isLoadingWidgets = value }

    var availableAppShortcuts: List<AvailableAppShortcutItem>
        get() = feeds.availableAppShortcuts
        set(value) { feeds.availableAppShortcuts = value }
    var availableCreateShortcuts: List<CreateShortcutActivityItem>
        get() = feeds.availableCreateShortcuts
        set(value) { feeds.availableCreateShortcuts = value }
    var isLoadingShortcuts: Boolean
        get() = feeds.isLoadingShortcuts
        set(value) { feeds.isLoadingShortcuts = value }
    var shortcutPickerHasHostPerm: Boolean
        get() = feeds.shortcutPickerHasHostPerm
        set(value) { feeds.shortcutPickerHasHostPerm = value }

    var availableContacts: List<ContactInfo>
        get() = feeds.availableContacts
        set(value) { feeds.availableContacts = value }
    var isLoadingContacts: Boolean
        get() = feeds.isLoadingContacts
        set(value) { feeds.isLoadingContacts = value }

    fun dismissImmediateOverlays() = overlays.dismissImmediateOverlays()

    val hasGlassBackdropOverlay: Boolean by derivedStateOf {
        drawer.isDrawerOpen ||
            overlays.openFolderTarget != null ||
            drawer.activeWidgetAzPadOverlay != null ||
            overlays.isPagesOverviewOpen ||
            overlays.activePopupWidgetShortcutId != null ||
            overlays.activeDialogs.isNotEmpty()
    }

    fun shouldBlurHomeBackdrop(blurBehindFolder: Boolean, blurBehindAppDrawer: Boolean): Boolean =
        (blurBehindAppDrawer && drawer.isDrawerOpen) ||
            (blurBehindFolder && overlays.openFolderTarget != null) ||
            overlays.isPagesOverviewOpen ||
            overlays.activePopupWidgetShortcutId != null ||
            overlays.activeDialogs.isNotEmpty()

    fun hasAnyModalOverlayOpen(): Boolean =
        hasGlassBackdropOverlay ||
            drag.activeDrag != null ||
            drag.resizingWidgetId != null ||
            drag.isResizeModeActive ||
            overlays.activeContextMenu != null ||
            overlays.pendingReorderFolderId != null

    fun dismissAllModalOverlays() {
        drag.clear()
        overlays.dismissAll()
        drawer.closeAndReset()
    }

    fun showImmediateLongPressOverlay(
        payload: DragPayload,
        stateHolder: LauncherStateHolder,
        appsByKey: Map<String, AppInfo>,
        touchPos: Offset? = null
    ) {
        val anchor = layout.resolveAnchorRect(payload, touchPos, stateHolder.state)
        val resolvedTouch = touchPos ?: layout.lastTouchRootPos
        when (payload) {
            is DragPayload.DrawerFolder -> {
                activeContextMenu = ContextMenuTarget.Folder(
                    FolderContextTarget(
                        folderId = payload.folderId,
                        location = FolderLocation.DRAWER,
                        anchorRect = anchor,
                        touchPosition = resolvedTouch
                    )
                )
            }
            is DragPayload.HomeFolder -> {
                activeContextMenu = ContextMenuTarget.Folder(
                    FolderContextTarget(
                        folderId = payload.folderId,
                        location = FolderLocation.HOME,
                        anchorRect = anchor,
                        touchPosition = resolvedTouch,
                        homeItemId = payload.itemId
                    )
                )
            }
            is DragPayload.SearchAppShortcut -> {
                openDialog(LauncherDialog.PinSearchShortcutConfirm(payload.shortcut))
            }
            is DragPayload.SearchContact -> {
                val cached = payload.contact.toCachedContact()
                val live = stateHolder.state
                val inDrawer = live.isContactInDrawer(cached.lookupKey)
                activeContextMenu = ContextMenuTarget.Contact(
                    ContactMenuTarget(
                        contact = cached,
                        isInDrawer = inDrawer,
                        anchorRect = anchor,
                        touchPosition = resolvedTouch
                    )
                )
            }
            is DragPayload.DrawerApp -> {
                appsByKey[payload.appKey]?.let { app ->
                    activeContextMenu = ContextMenuTarget.App(
                        AppMenuTarget(
                            app = app,
                            homeItemId = null,
                            isInDrawer = true,
                            anchorRect = anchor,
                            touchPosition = resolvedTouch
                        )
                    )
                }
            }
            is DragPayload.DrawerShortcut -> {
                val inDrawer = stateHolder.state.isShortcutInDrawer(payload.shortcutId)
                activeContextMenu = ContextMenuTarget.Shortcut(
                    PinnedShortcutMenuTarget(
                        shortcutId = payload.shortcutId,
                        homeItemId = null,
                        folderId = null,
                        isInDrawer = inDrawer,
                        isFrequentOnly = !inDrawer,
                        anchorRect = anchor,
                        touchPosition = resolvedTouch
                    )
                )
            }
            is DragPayload.HomeApp -> {
                appsByKey[payload.appKey]?.let { app ->
                    activeContextMenu = ContextMenuTarget.App(
                        AppMenuTarget(
                            app = app,
                            homeItemId = payload.itemId,
                            anchorRect = anchor,
                            touchPosition = resolvedTouch
                        )
                    )
                }
            }
            is DragPayload.HomePinnedShortcut -> {
                activeContextMenu = ContextMenuTarget.Shortcut(
                    PinnedShortcutMenuTarget(
                        shortcutId = payload.shortcutId,
                        homeItemId = payload.itemId,
                        folderId = null,
                        anchorRect = anchor,
                        touchPosition = resolvedTouch
                    )
                )
            }
            is DragPayload.DrawerContact -> {
                val live = stateHolder.state
                live.cachedContacts[payload.lookupKey]?.let { contact ->
                    val inDrawer = live.isContactInDrawer(payload.lookupKey)
                    activeContextMenu = ContextMenuTarget.Contact(
                        ContactMenuTarget(
                            contact = contact,
                            isInDrawer = inDrawer,
                            isFrequentOnly = !inDrawer && stateHolder.hasActiveUsage(UsageKeys.forContact(payload.lookupKey)),
                            anchorRect = anchor,
                            touchPosition = resolvedTouch
                        )
                    )
                }
            }
            is DragPayload.HomeContact -> {
                stateHolder.state.cachedContacts[payload.lookupKey]?.let { contact ->
                    activeContextMenu = ContextMenuTarget.Contact(
                        ContactMenuTarget(
                            contact = contact,
                            homeItemId = payload.itemId,
                            anchorRect = anchor,
                            touchPosition = resolvedTouch
                        )
                    )
                }
            }
            is DragPayload.FolderApp -> {
                appsByKey[payload.appKey]?.let { app ->
                    val userFolderId = payload.folderId.takeUnless { payload.isSmartFolder }
                    activeContextMenu = ContextMenuTarget.App(
                        AppMenuTarget(
                            app = app,
                            homeItemId = null,
                            folderId = userFolderId,
                            isInDrawer = userFolderId == null,
                            anchorRect = anchor,
                            touchPosition = resolvedTouch
                        )
                    )
                }
            }
            is DragPayload.FolderShortcut -> {
                val userFolderId = payload.folderId.takeUnless { payload.isSmartFolder }
                val inDrawer = stateHolder.state.isShortcutInDrawer(payload.shortcutId)
                activeContextMenu = ContextMenuTarget.Shortcut(
                    PinnedShortcutMenuTarget(
                        shortcutId = payload.shortcutId,
                        homeItemId = null,
                        folderId = userFolderId,
                        isInDrawer = userFolderId == null && inDrawer,
                        isFrequentOnly = userFolderId == null && !inDrawer,
                        anchorRect = anchor,
                        touchPosition = resolvedTouch
                    )
                )
            }
            is DragPayload.FolderContact -> {
                val live = stateHolder.state
                live.cachedContacts[payload.lookupKey]?.let { contact ->
                    val userFolderId = payload.folderId.takeUnless { payload.isSmartFolder }
                    val inDrawer = live.isContactInDrawer(payload.lookupKey)
                    activeContextMenu = ContextMenuTarget.Contact(
                        ContactMenuTarget(
                            contact = contact,
                            homeItemId = null,
                            folderId = userFolderId,
                            isInDrawer = userFolderId == null && inDrawer,
                            isFrequentOnly = userFolderId == null && !inDrawer && stateHolder.hasActiveUsage(UsageKeys.forContact(payload.lookupKey)),
                            anchorRect = anchor,
                            touchPosition = resolvedTouch
                        )
                    )
                }
            }
            is DragPayload.FolderSubfolder -> {
                activeContextMenu = ContextMenuTarget.Folder(
                    FolderContextTarget(
                        folderId = payload.childFolderId,
                        location = payload.fromLocation,
                        anchorRect = anchor,
                        parentFolderId = payload.parentFolderId,
                        touchPosition = resolvedTouch
                    )
                )
            }
            else -> Unit
        }
    }
}

internal fun syncPinnedShortcutsForPkg(
    context: Context,
    stateHolder: LauncherStateHolder,
    pkg: String,
    userSerialNumber: Long = -1L
) {
    if (pkg.isNotBlank() && pkg != LauncherBuiltinShortcuts.PACKAGE_NAME) {
        val appCtx = context.applicationContext
        val ids = stateHolder.referencedLauncherShortcutIdsForPackage(pkg, userSerialNumber)
        AtomicJsonFileStore.ioScope.launch {
            AppRepository.syncSystemPinnedShortcutsForPackage(appCtx, pkg, ids, userSerialNumber)
        }
    }
}

internal fun syncAllPinnedShortcuts(
    context: Context,
    stateHolder: LauncherStateHolder
) {
    val appCtx = context.applicationContext
    val grouped = stateHolder.state.pinnedShortcuts.values
        .filter {
            it.packageName.isNotBlank() &&
                it.packageName != LauncherBuiltinShortcuts.PACKAGE_NAME &&
                !it.shortcutId.isNullOrBlank()
        }
        .groupBy { it.packageName to it.userSerialNumber }
        .mapValues { (_, list) -> list.mapNotNull { it.shortcutId }.distinct() }
    if (grouped.isEmpty()) return
    AtomicJsonFileStore.ioScope.launch {
        grouped.forEach { (key, ids) ->
            AppRepository.syncSystemPinnedShortcutsForPackage(
                context = appCtx,
                packageName = key.first,
                shortcutIds = ids,
                userSerialNumber = key.second
            )
        }
    }
}


