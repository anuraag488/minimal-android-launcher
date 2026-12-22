package com.anu.launcher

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
import com.anu.launcher.model.MostUsedKeys
import com.anu.launcher.model.SmartHubItemContainer
import com.anu.launcher.model.PinDestination
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.RecentlyUsedItem
import com.anu.launcher.model.WidgetDestination
import com.anu.launcher.model.WidgetProviderItem
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationActionItem
import com.anu.launcher.ui.components.LauncherSettingsSection
import com.anu.launcher.ui.components.RuleEditorSheetSeed
import com.anu.launcher.ui.screens.ActiveAzPadOverlayState
import com.anu.launcher.model.ContactDynamicAction
import com.anu.launcher.model.DeviceProfileInfo
import com.anu.launcher.data.AtomicJsonFileStore
import kotlinx.coroutines.launch

internal data class FolderContextTarget(
    val folderId: String,
    val location: FolderLocation,
    val anchorRect: Rect? = null,
    val recentlyUsedItemId: String? = null,
    val parentFolderId: String? = null,
    val touchPosition: Offset? = null,
    val canvasContainerId: String? = null,
    val canvasIconId: String? = null,
    val homeItemId: String? = null
)

internal data class AppMenuTarget(
    val app: AppInfo,
    val homeItemId: String?,
    val folderId: String? = null,
    val isInDrawer: Boolean = false,
    val anchorRect: Rect? = null,
    val recentlyUsedItemId: String? = null,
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
    val recentlyUsedItemId: String? = null,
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
    val recentlyUsedItemId: String? = null,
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

internal sealed interface ContextMenuTarget {
    data class App(val target: AppMenuTarget) : ContextMenuTarget
    data class Folder(val target: FolderContextTarget) : ContextMenuTarget
    data class Shortcut(val target: PinnedShortcutMenuTarget) : ContextMenuTarget
    data class Contact(val target: ContactMenuTarget) : ContextMenuTarget
    data class HomeWidget(
        val itemId: String,
        val smartHubContainerToken: String? = null
    ) : ContextMenuTarget
    data class CanvasWidget(val target: CanvasWidgetMenuTarget) : ContextMenuTarget
}

internal sealed interface LauncherDialog {
    data object HomeMenu : LauncherDialog
    data object HomeAddItemPicker : LauncherDialog
    data object BackupExportConfirm : LauncherDialog
    data class Settings(val initialSection: LauncherSettingsSection? = null) : LauncherDialog
    data object WeatherConfig : LauncherDialog
    data object NotificationRules : LauncherDialog
    data class NotificationRuleEditor(val seed: RuleEditorSheetSeed) : LauncherDialog
    data class SmartHubContainers(val targetHubId: String? = null) : LauncherDialog
    data class WeatherCalendarSectionSettings(val targetHubId: String? = null) : LauncherDialog
    data class NotificationsSectionSettings(val targetHubId: String? = null) : LauncherDialog
    data class AppDrawerSectionSettings(val targetHubId: String? = null) : LauncherDialog
    data class SmartHubContainerEditor(
        val existing: SmartHubItemContainer? = null,
        val targetHubId: String? = null
    ) : LauncherDialog
    data class SmartHubBuiltinEditor(
        val widgetId: String,
        val targetHubId: String? = null
    ) : LauncherDialog
    data class ConfiguringSmartHub(val cardId: String) : LauncherDialog
    data class ConfiguringBuiltinWidget(val widgetId: String) : LauncherDialog
    data class PickingCanvasIcons(val containerId: String) : LauncherDialog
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
internal class LauncherWidgetCallbacks(
    val onRequestAddWidget: (WidgetProviderItem, WidgetDestination) -> Unit,
    val onRequestCreateShortcutActivity: (CreateShortcutActivityItem, PinDestination) -> Unit,
    val onRequestRebindWidget: (String, WidgetDestination) -> Unit,
    val onOpenWidgetSettings: (Int) -> Unit
)

@Immutable
internal class LauncherSystemUiCallbacks(
    val onUpdateSystemBarAppearance: (lightStatusBarIcons: Boolean, lightNavBarIcons: Boolean) -> Unit,
    val onUpdateWindowBackdropBlur: (blurRadiusPx: Int) -> Unit = {},
    val onChangeWallpaper: () -> Unit,
    val onOpenDefaultHomeSettings: () -> Unit,
    val onRestartLauncher: () -> Unit,
    val onBackupLayout: (includeApiKeys: Boolean) -> Unit,
    val onRestoreLayout: () -> Unit,
    val onExportDebugLogs: () -> Unit,
    val onExportErrorLogs: () -> Unit,
    val onClearCrashLog: () -> Unit
)

@Immutable
internal class LauncherAppCallbacks(
    val onLaunchApp: (AppInfo) -> Unit,
    val onLaunchShortcut: (AppShortcutItem) -> Unit,
    val onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    val onDismissSystemPinRequest: () -> Unit,
    val onAcceptSystemPinRequest: (LauncherApps.PinItemRequest, PinDestination) -> Unit,
    val onOpenAppInfo: (AppInfo) -> Unit,
    val onUninstallApp: (AppInfo) -> Unit
)

@Immutable
internal class LauncherContactAndFeedCallbacks(
    val onRequestLocationPermission: () -> Unit,
    val onRequestCalendarPermission: () -> Unit,
    val onRequestContactsPermission: () -> Unit,
    val onRequestCallPhonePermission: () -> Unit = {},
    val onRequestCreateContact: (PinDestination?) -> Unit,
    val onOpenContact: (CachedContact) -> Unit,
    val onDialContact: (String) -> Unit,
    val onMessageContact: (String) -> Unit,
    val onEmailContact: (String) -> Unit = {},
    val onLaunchContactDynamicAction: (ContactDynamicAction) -> Unit = {},
    val onOpenCalendarEvent: (UpcomingCalendarEvent) -> Unit,
    val onOpenCalendarApp: () -> Unit,
    val onOpenWeatherDetails: (String?) -> Unit
)

@Immutable
internal class LauncherNotificationCallbacks(
    val onOpenNotificationAccessSettings: () -> Unit,
    val onOpenAccessibilitySettings: () -> Unit,
    val onRequestWallpaperBlurPermission: () -> Unit = {},
    val onOpenNotification: (ActiveNotificationItem) -> Unit,
    val onTriggerNotificationAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    val onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit
)

@Immutable
internal class LauncherSecurityAndGestureCallbacks(
    val onLockScreen: () -> Unit,
    val onPullNotifications: () -> Unit = {},
    val onPullStatusBar: () -> Unit = {},
    val onOpenRecents: () -> Unit = {},
    val onAuthenticateUser: (title: String, subtitle: String, onSuccess: () -> Unit) -> Unit = { _, _, onSuccess -> onSuccess() },
    val onToggleProfileQuietMode: (serialNumber: Long, enableQuietMode: Boolean) -> Unit = { _, _ -> },
    val onOpenPrivateSpaceSettings: () -> Unit = {},
    val onShowToast: (String) -> Unit
)

@Immutable
internal class LauncherActivityCallbacks(
    val widgets: LauncherWidgetCallbacks,
    val systemUi: LauncherSystemUiCallbacks,
    val apps: LauncherAppCallbacks,
    val contactsAndFeeds: LauncherContactAndFeedCallbacks,
    val notifications: LauncherNotificationCallbacks,
    val securityAndGestures: LauncherSecurityAndGestureCallbacks
) {
    val onRequestAddWidget get() = widgets.onRequestAddWidget
    val onRequestCreateShortcutActivity get() = widgets.onRequestCreateShortcutActivity
    val onRequestRebindWidget get() = widgets.onRequestRebindWidget
    val onOpenWidgetSettings get() = widgets.onOpenWidgetSettings

    val onUpdateSystemBarAppearance get() = systemUi.onUpdateSystemBarAppearance
    val onUpdateWindowBackdropBlur get() = systemUi.onUpdateWindowBackdropBlur
    val onChangeWallpaper get() = systemUi.onChangeWallpaper
    val onOpenDefaultHomeSettings get() = systemUi.onOpenDefaultHomeSettings
    val onRestartLauncher get() = systemUi.onRestartLauncher
    val onBackupLayout get() = systemUi.onBackupLayout
    val onRestoreLayout get() = systemUi.onRestoreLayout
    val onExportDebugLogs get() = systemUi.onExportDebugLogs
    val onExportErrorLogs get() = systemUi.onExportErrorLogs
    val onClearCrashLog get() = systemUi.onClearCrashLog

    val onLaunchApp get() = apps.onLaunchApp
    val onLaunchShortcut get() = apps.onLaunchShortcut
    val onLaunchPinnedShortcut get() = apps.onLaunchPinnedShortcut
    val onDismissSystemPinRequest get() = apps.onDismissSystemPinRequest
    val onAcceptSystemPinRequest get() = apps.onAcceptSystemPinRequest
    val onOpenAppInfo get() = apps.onOpenAppInfo
    val onUninstallApp get() = apps.onUninstallApp

    val onRequestLocationPermission get() = contactsAndFeeds.onRequestLocationPermission
    val onRequestCalendarPermission get() = contactsAndFeeds.onRequestCalendarPermission
    val onRequestContactsPermission get() = contactsAndFeeds.onRequestContactsPermission
    val onRequestCallPhonePermission get() = contactsAndFeeds.onRequestCallPhonePermission
    val onRequestCreateContact get() = contactsAndFeeds.onRequestCreateContact
    val onOpenContact get() = contactsAndFeeds.onOpenContact
    val onDialContact get() = contactsAndFeeds.onDialContact
    val onMessageContact get() = contactsAndFeeds.onMessageContact
    val onEmailContact get() = contactsAndFeeds.onEmailContact
    val onLaunchContactDynamicAction get() = contactsAndFeeds.onLaunchContactDynamicAction
    val onOpenCalendarEvent get() = contactsAndFeeds.onOpenCalendarEvent
    val onOpenCalendarApp get() = contactsAndFeeds.onOpenCalendarApp
    val onOpenWeatherDetails get() = contactsAndFeeds.onOpenWeatherDetails

    val onOpenNotificationAccessSettings get() = notifications.onOpenNotificationAccessSettings
    val onOpenAccessibilitySettings get() = notifications.onOpenAccessibilitySettings
    val onRequestWallpaperBlurPermission get() = notifications.onRequestWallpaperBlurPermission
    val onOpenNotification get() = notifications.onOpenNotification
    val onTriggerNotificationAction get() = notifications.onTriggerNotificationAction
    val onSendDirectReply get() = notifications.onSendDirectReply

    val onLockScreen get() = securityAndGestures.onLockScreen
    val onPullNotifications get() = securityAndGestures.onPullNotifications
    val onPullStatusBar get() = securityAndGestures.onPullStatusBar
    val onOpenRecents get() = securityAndGestures.onOpenRecents
    val onAuthenticateUser get() = securityAndGestures.onAuthenticateUser
    val onToggleProfileQuietMode get() = securityAndGestures.onToggleProfileQuietMode
    val onOpenPrivateSpaceSettings get() = securityAndGestures.onOpenPrivateSpaceSettings
    val onShowToast get() = securityAndGestures.onShowToast
}

@Stable
internal class LauncherUiState {
    val layout = LauncherLayoutRegistry()

    var allApps by mutableStateOf<List<AppInfo>>(emptyList())
    var deviceProfiles by mutableStateOf<List<DeviceProfileInfo>>(emptyList())
    var profileRefreshTick by mutableIntStateOf(0)
    var refreshTrigger by mutableIntStateOf(0)
    var widgetPackageRefreshEpoch by mutableIntStateOf(0)
    val widgetPackageEpochs = mutableStateMapOf<String, Int>()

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
    var isMovingFloatingSearch by mutableStateOf(false)

    var activeContextMenu by mutableStateOf<ContextMenuTarget?>(null)
    val activeAppMenuTarget: AppMenuTarget?
        get() = (activeContextMenu as? ContextMenuTarget.App)?.target

    var activeDialogs by mutableStateOf<List<LauncherDialog>>(emptyList())

    var activeDrag by mutableStateOf<ActiveDrag?>(null)
    var rootSize by mutableStateOf(IntSize.Zero)

    var isPagesOverviewOpen by mutableStateOf(false)
    var activePopupWidgetShortcutId by mutableStateOf<String?>(null)
    var pickerAutoSelectToken by mutableStateOf<Pair<Int, String>?>(null)

    fun emitPickerAutoSelect(token: String) {
        val nextTick = (pickerAutoSelectToken?.first ?: 0) + 1
        pickerAutoSelectToken = nextTick to token
    }

    fun openDialog(dialog: LauncherDialog) {
        val filtered = activeDialogs.filterNot { it::class == dialog::class }
        activeDialogs = filtered + dialog
    }

    inline fun <reified T : LauncherDialog> closeDialog() {
        if (activeDialogs.any { it is T }) {
            activeDialogs = activeDialogs.filterNot { it is T }
        }
    }

    inline fun <reified T : LauncherDialog> findDialog(): T? =
        activeDialogs.lastOrNull { it is T } as? T

    inline fun <reified T : LauncherDialog> hasDialog(): Boolean =
        activeDialogs.any { it is T }

    fun openSettings(section: LauncherSettingsSection? = null) {
        openDialog(LauncherDialog.Settings(section))
    }

    fun openSmartHubContainers(cardId: String? = null) {
        openDialog(LauncherDialog.SmartHubContainers(cardId))
    }

    fun openWeatherCalendarSectionSettings(cardId: String? = null) {
        openDialog(LauncherDialog.WeatherCalendarSectionSettings(cardId))
    }

    fun openNotificationsSectionSettings(cardId: String? = null) {
        openDialog(LauncherDialog.NotificationsSectionSettings(cardId))
    }

    fun openAppDrawerSectionSettings(cardId: String? = null) {
        openDialog(LauncherDialog.AppDrawerSectionSettings(cardId))
    }

    fun openSmartHubBuiltinEditor(widgetId: String, cardId: String? = null) {
        openDialog(LauncherDialog.SmartHubBuiltinEditor(widgetId, cardId))
    }

    var openFolderStack by mutableStateOf<List<FolderContextTarget>>(emptyList())
    var openFolderTarget: FolderContextTarget?
        get() = openFolderStack.lastOrNull()
        set(value) {
            openFolderStack = if (value == null) emptyList() else listOf(value)
        }
    var pendingReorderFolderId by mutableStateOf<String?>(null)

    fun pushNestedFolder(childFolderId: String) {
        val current = openFolderStack.lastOrNull() ?: return
        if (openFolderStack.any { it.folderId == childFolderId }) return
        openFolderStack = openFolderStack + FolderContextTarget(
            folderId = childFolderId,
            location = current.location,
            anchorRect = current.anchorRect,
            parentFolderId = current.folderId,
            touchPosition = layout.lastTouchRootPos ?: current.touchPosition
        )
    }

    fun popFolder() {
        if (openFolderStack.size > 1) {
            openFolderStack = openFolderStack.dropLast(1)
        } else {
            openFolderStack = emptyList()
        }
    }

    var shortcutIcons by mutableStateOf<Map<String, ImageBitmap?>>(emptyMap())
    var cachedContactPhotos by mutableStateOf<Map<String, ImageBitmap?>>(emptyMap())
    var appShortcutSearchResults by mutableStateOf<List<AvailableAppShortcutItem>>(emptyList())
    var contactSearchResults by mutableStateOf<List<ContactInfo>>(emptyList())

    var weatherRefreshTick by mutableIntStateOf(0)
    var lastHandledWeatherRefreshTick by mutableIntStateOf(0)
    var weatherScheduleTick by mutableIntStateOf(0)
    var weatherState by mutableStateOf<WeatherUiState>(WeatherUiState.Loading())
    var lastWeatherFetchKey by mutableStateOf("")
    var upcomingCalendarEvents by mutableStateOf<List<UpcomingCalendarEvent>>(emptyList())

    var appMenuShortcuts by mutableStateOf<List<AppShortcutItem>>(emptyList())
    var appMenuCreateShortcuts by mutableStateOf<List<CreateShortcutActivityItem>>(emptyList())
    var appMenuWidgets by mutableStateOf<List<WidgetProviderItem>>(emptyList())
    var hasShortcutPermission by mutableStateOf(false)

    var availableWidgets by mutableStateOf<List<WidgetProviderItem>>(emptyList())
    var isLoadingWidgets by mutableStateOf(false)

    var availableAppShortcuts by mutableStateOf<List<AvailableAppShortcutItem>>(emptyList())
    var availableCreateShortcuts by mutableStateOf<List<CreateShortcutActivityItem>>(emptyList())
    var isLoadingShortcuts by mutableStateOf(false)
    var shortcutPickerHasHostPerm by mutableStateOf(false)

    var availableContacts by mutableStateOf<List<ContactInfo>>(emptyList())
    var isLoadingContacts by mutableStateOf(false)

    fun dismissImmediateOverlays() {
        activeContextMenu = null
    }

    val hasGlassBackdropOverlay: Boolean by derivedStateOf {
        isDrawerOpen ||
            openFolderTarget != null ||
            activeWidgetAzPadOverlay != null ||
            isPagesOverviewOpen ||
            activePopupWidgetShortcutId != null ||
            activeDialogs.isNotEmpty()
    }

    fun shouldBlurHomeBackdrop(blurBehindFolder: Boolean, blurBehindAppDrawer: Boolean): Boolean =
        (blurBehindAppDrawer && isDrawerOpen) ||
            (blurBehindFolder && openFolderTarget != null) ||
            activeWidgetAzPadOverlay != null ||
            isPagesOverviewOpen ||
            activePopupWidgetShortcutId != null ||
            activeDialogs.isNotEmpty()

    fun hasAnyModalOverlayOpen(): Boolean =
        hasGlassBackdropOverlay ||
            activeDrag != null ||
            resizingWidgetId != null ||
            editingSmartHubWidgetId != null ||
            isMovingFloatingSearch ||
            activeContextMenu != null ||
            pendingReorderFolderId != null

    fun dismissAllModalOverlays() {
        activeDrag = null
        dismissImmediateOverlays()
        openFolderTarget = null
        isPagesOverviewOpen = false
        activePopupWidgetShortcutId = null
        resizingWidgetId = null
        editingSmartHubWidgetId = null
        isMovingFloatingSearch = false
        activeWidgetAzPadOverlay = null
        pendingReorderFolderId = null
        activeDialogs = emptyList()
        if (isDrawerOpen) {
            isDrawerOpen = false
            drawerAutoFocusSearch = false
            drawerSearchQuery = ""
            drawerAzFilterLetter = null
            drawerFilterMode = DrawerFilterMode.ALL
        }
    }

    fun showImmediateLongPressOverlay(
        payload: DragPayload,
        stateHolder: LauncherStateHolder,
        appsByKey: Map<String, AppInfo>,
        touchPos: Offset? = null
    ) {
        val anchor = layout.resolveAnchorRect(payload, touchPos, stateHolder.state)
        val resolvedTouch = touchPos ?: layout.lastTouchRootPos
        val recentIds = stateHolder.state.recentlyUsedItems
        when (payload) {
            is DragPayload.DrawerFolder -> {
                val recentId = recentIds.firstOrNull { it is RecentlyUsedItem.Folder && it.folderId == payload.folderId }?.id
                activeContextMenu = ContextMenuTarget.Folder(
                    FolderContextTarget(
                        folderId = payload.folderId,
                        location = FolderLocation.DRAWER,
                        anchorRect = anchor,
                        recentlyUsedItemId = recentId,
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
                val recentId = recentIds.firstOrNull { it is RecentlyUsedItem.App && it.appKey == payload.appKey }?.id
                appsByKey[payload.appKey]?.let { app ->
                    activeContextMenu = ContextMenuTarget.App(
                        AppMenuTarget(
                            app = app,
                            homeItemId = null,
                            isInDrawer = true,
                            anchorRect = anchor,
                            recentlyUsedItemId = recentId,
                            touchPosition = resolvedTouch
                        )
                    )
                }
            }
            is DragPayload.DrawerShortcut -> {
                val inDrawer = stateHolder.state.isShortcutInDrawer(payload.shortcutId)
                val recentId = recentIds.firstOrNull { it is RecentlyUsedItem.Shortcut && it.shortcutId == payload.shortcutId }?.id
                activeContextMenu = ContextMenuTarget.Shortcut(
                    PinnedShortcutMenuTarget(
                        shortcutId = payload.shortcutId,
                        homeItemId = null,
                        folderId = null,
                        isInDrawer = inDrawer,
                        isMostUsedOnly = !inDrawer,
                        anchorRect = anchor,
                        recentlyUsedItemId = recentId,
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
                val recentId = recentIds.firstOrNull { it is RecentlyUsedItem.Contact && it.lookupKey == payload.lookupKey }?.id
                live.cachedContacts[payload.lookupKey]?.let { contact ->
                    val inDrawer = live.isContactInDrawer(payload.lookupKey)
                    activeContextMenu = ContextMenuTarget.Contact(
                        ContactMenuTarget(
                            contact = contact,
                            isInDrawer = inDrawer,
                            isMostUsedOnly = !inDrawer && (live.hasActiveUsage(MostUsedKeys.forContact(payload.lookupKey)) || recentId != null),
                            anchorRect = anchor,
                            recentlyUsedItemId = recentId,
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
                    activeContextMenu = ContextMenuTarget.App(
                        AppMenuTarget(
                            app = app,
                            homeItemId = null,
                            folderId = payload.folderId,
                            anchorRect = anchor,
                            touchPosition = resolvedTouch
                        )
                    )
                }
            }
            is DragPayload.FolderShortcut -> {
                activeContextMenu = ContextMenuTarget.Shortcut(
                    PinnedShortcutMenuTarget(
                        shortcutId = payload.shortcutId,
                        homeItemId = null,
                        folderId = payload.folderId,
                        anchorRect = anchor,
                        touchPosition = resolvedTouch
                    )
                )
            }
            is DragPayload.FolderContact -> {
                stateHolder.state.cachedContacts[payload.lookupKey]?.let { contact ->
                    activeContextMenu = ContextMenuTarget.Contact(
                        ContactMenuTarget(
                            contact = contact,
                            homeItemId = null,
                            folderId = payload.folderId,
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
    pkg: String
) {
    if (pkg.isNotBlank() && pkg != LauncherBuiltinShortcuts.PACKAGE_NAME) {
        val appCtx = context.applicationContext
        val ids = stateHolder.referencedLauncherShortcutIdsForPackage(pkg)
        AtomicJsonFileStore.ioScope.launch {
            AppRepository.syncSystemPinnedShortcutsForPackage(appCtx, pkg, ids)
        }
    }
}
