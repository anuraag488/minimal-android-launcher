package com.anu.launcher

import android.content.Context
import android.content.pm.LauncherApps
import androidx.compose.runtime.Stable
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
import com.anu.launcher.model.NotificationCardItemContainer
import com.anu.launcher.model.PinDestination
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.RecentSearchItem
import com.anu.launcher.model.WidgetDestination
import com.anu.launcher.model.WidgetProviderItem
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationActionItem
import com.anu.launcher.ui.components.LauncherSettingsSection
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

@Stable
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

@Stable
internal class LauncherUiState {
    var allApps by mutableStateOf<List<AppInfo>>(emptyList())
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

    /**
     * Unified registry of active modal dialogs/sheets.
     * All modal properties below delegate here so glass-blur detection and Home-button
     * dismissal stay automatically complete without manually listing 40+ flags.
     */
    val modalState = LauncherModalHostState()

    /** Single mutually-exclusive immediate context menu overlay. */
    var activeContextMenu by mutableStateOf<ImmediateContextMenu?>(null)
    private var pendingWidgetContainerToken: String? = null

    // --- Immediate context menu property facades ---
    var appMenuTarget: AppMenuTarget?
        get() = (activeContextMenu as? ImmediateContextMenu.App)?.target
        set(value) {
            if (value != null) {
                activeContextMenu = ImmediateContextMenu.App(value)
            } else if (activeContextMenu is ImmediateContextMenu.App) {
                activeContextMenu = null
            }
        }

    var folderOptionsTarget: FolderContextTarget?
        get() = (activeContextMenu as? ImmediateContextMenu.Folder)?.target
        set(value) {
            if (value != null) {
                activeContextMenu = ImmediateContextMenu.Folder(value)
            } else if (activeContextMenu is ImmediateContextMenu.Folder) {
                activeContextMenu = null
            }
        }

    var shortcutMenuTarget: PinnedShortcutMenuTarget?
        get() = (activeContextMenu as? ImmediateContextMenu.Shortcut)?.target
        set(value) {
            if (value != null) {
                activeContextMenu = ImmediateContextMenu.Shortcut(value)
            } else if (activeContextMenu is ImmediateContextMenu.Shortcut) {
                activeContextMenu = null
            }
        }

    var contactMenuTarget: ContactMenuTarget?
        get() = (activeContextMenu as? ImmediateContextMenu.Contact)?.target
        set(value) {
            if (value != null) {
                activeContextMenu = ImmediateContextMenu.Contact(value)
            } else if (activeContextMenu is ImmediateContextMenu.Contact) {
                activeContextMenu = null
            }
        }

    var widgetMenuSmartHubContainerToken: String?
        get() = (activeContextMenu as? ImmediateContextMenu.Widget)?.smartHubContainerToken
            ?: pendingWidgetContainerToken
        set(value) {
            pendingWidgetContainerToken = value
            val current = activeContextMenu
            if (current is ImmediateContextMenu.Widget) {
                activeContextMenu = current.copy(smartHubContainerToken = value)
            }
        }

    var widgetMenuTargetId: String?
        get() = (activeContextMenu as? ImmediateContextMenu.Widget)?.targetId
        set(value) {
            if (value != null) {
                activeContextMenu = ImmediateContextMenu.Widget(value, pendingWidgetContainerToken)
            } else {
                pendingWidgetContainerToken = null
                if (activeContextMenu is ImmediateContextMenu.Widget) {
                    activeContextMenu = null
                }
            }
        }

    var canvasWidgetMenuTarget: CanvasWidgetMenuTarget?
        get() = (activeContextMenu as? ImmediateContextMenu.CanvasWidget)?.target
        set(value) {
            if (value != null) {
                activeContextMenu = ImmediateContextMenu.CanvasWidget(value)
            } else if (activeContextMenu is ImmediateContextMenu.CanvasWidget) {
                activeContextMenu = null
            }
        }

    // --- Modal dialog/sheet property facades backed by modalState ---
    var isHomeMenuOpen: Boolean
        get() = modalState.isOpen(LauncherModalKey.HOME_MENU)
        set(value) = modalState.setFlag(LauncherModalKey.HOME_MENU, value) { LauncherModal.HomeMenu }

    var isPagesOverviewOpen: Boolean
        get() = modalState.isOpen(LauncherModalKey.PAGES_OVERVIEW)
        set(value) = modalState.setFlag(LauncherModalKey.PAGES_OVERVIEW, value) { LauncherModal.PagesOverview }

    var activePopupWidgetShortcutId: String?
        get() = (modalState[LauncherModalKey.POPUP_WIDGET] as? LauncherModal.PopupWidget)?.shortcutId
        set(value) = modalState.setPayload(LauncherModalKey.POPUP_WIDGET, value) { LauncherModal.PopupWidget(it) }

    var launcherActionPickerDestination: PinDestination?
        get() = (modalState[LauncherModalKey.LAUNCHER_ACTION_PICKER] as? LauncherModal.LauncherActionPicker)?.destination
        set(value) = modalState.setPayload(LauncherModalKey.LAUNCHER_ACTION_PICKER, value) { LauncherModal.LauncherActionPicker(it) }

    var isBackupExportConfirmOpen: Boolean
        get() = modalState.isOpen(LauncherModalKey.BACKUP_EXPORT_CONFIRM)
        set(value) = modalState.setFlag(LauncherModalKey.BACKUP_EXPORT_CONFIRM, value) { LauncherModal.BackupExportConfirm }

    var isHomeAddItemPickerOpen: Boolean
        get() = modalState.isOpen(LauncherModalKey.HOME_ADD_ITEM_PICKER)
        set(value) = modalState.setFlag(LauncherModalKey.HOME_ADD_ITEM_PICKER, value) { LauncherModal.HomeAddItemPicker }

    var pickerAutoSelectToken by mutableStateOf<Pair<Int, String>?>(null)

    fun emitPickerAutoSelect(token: String) {
        val nextTick = (pickerAutoSelectToken?.first ?: 0) + 1
        pickerAutoSelectToken = nextTick to token
    }

    private var pendingSettingsSection: LauncherSettingsSection? = null

    var isSettingsOpen: Boolean
        get() = modalState.isOpen(LauncherModalKey.SETTINGS)
        set(value) {
            if (value) {
                modalState.open(LauncherModal.Settings(pendingSettingsSection))
            } else {
                pendingSettingsSection = null
                modalState.close(LauncherModalKey.SETTINGS)
            }
        }

    var initialSettingsSection: LauncherSettingsSection?
        get() = (modalState[LauncherModalKey.SETTINGS] as? LauncherModal.Settings)?.initialSection
            ?: pendingSettingsSection
        set(value) {
            pendingSettingsSection = value
            if (modalState.isOpen(LauncherModalKey.SETTINGS)) {
                modalState.open(LauncherModal.Settings(value))
            }
        }

    fun openSettings(section: LauncherSettingsSection? = null) {
        pendingSettingsSection = section
        modalState.open(LauncherModal.Settings(section))
    }

    var isWeatherConfigOpen: Boolean
        get() = modalState.isOpen(LauncherModalKey.WEATHER_CONFIG)
        set(value) = modalState.setFlag(LauncherModalKey.WEATHER_CONFIG, value) { LauncherModal.WeatherConfig }

    var isNotificationRulesOpen: Boolean
        get() = modalState.isOpen(LauncherModalKey.NOTIFICATION_RULES)
        set(value) = modalState.setFlag(LauncherModalKey.NOTIFICATION_RULES, value) { LauncherModal.NotificationRules }

    var notificationRuleEditorSeed: RuleEditorSheetSeed?
        get() = (modalState[LauncherModalKey.NOTIFICATION_RULE_EDITOR] as? LauncherModal.NotificationRuleEditor)?.seed
        set(value) = modalState.setPayload(LauncherModalKey.NOTIFICATION_RULE_EDITOR, value) { LauncherModal.NotificationRuleEditor(it) }

    var isNotificationContainersOpen: Boolean
        get() = modalState.isOpen(LauncherModalKey.NOTIFICATION_CONTAINERS)
        set(value) = modalState.setFlag(LauncherModalKey.NOTIFICATION_CONTAINERS, value) { LauncherModal.NotificationContainers }

    var notificationContainersTargetCardId by mutableStateOf<String?>(null)

    fun openNotificationContainers(cardId: String? = null) {
        notificationContainersTargetCardId = cardId
        isNotificationContainersOpen = true
    }

    var sectionSettingsTargetCardId by mutableStateOf<String?>(null)

    var isEditingWeatherCalendarContainer: Boolean
        get() = modalState.isOpen(LauncherModalKey.EDIT_WEATHER_CALENDAR_CONTAINER)
        set(value) = modalState.setFlag(LauncherModalKey.EDIT_WEATHER_CALENDAR_CONTAINER, value) { LauncherModal.EditWeatherCalendarContainer }

    var isEditingNotificationsContainer: Boolean
        get() = modalState.isOpen(LauncherModalKey.EDIT_NOTIFICATIONS_CONTAINER)
        set(value) = modalState.setFlag(LauncherModalKey.EDIT_NOTIFICATIONS_CONTAINER, value) { LauncherModal.EditNotificationsContainer }

    var isEditingAppDrawerContainer: Boolean
        get() = modalState.isOpen(LauncherModalKey.EDIT_APP_DRAWER_CONTAINER)
        set(value) = modalState.setFlag(LauncherModalKey.EDIT_APP_DRAWER_CONTAINER, value) { LauncherModal.EditAppDrawerContainer }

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

    var editingNotificationContainer: NotificationCardItemContainer?
        get() = (modalState[LauncherModalKey.EDIT_NOTIFICATION_CONTAINER] as? LauncherModal.EditNotificationContainer)?.container
        set(value) = modalState.setPayload(LauncherModalKey.EDIT_NOTIFICATION_CONTAINER, value) { LauncherModal.EditNotificationContainer(it) }

    var isCreatingNotificationContainer: Boolean
        get() = modalState.isOpen(LauncherModalKey.CREATE_NOTIFICATION_CONTAINER)
        set(value) = modalState.setFlag(LauncherModalKey.CREATE_NOTIFICATION_CONTAINER, value) { LauncherModal.CreateNotificationContainer }

    var configuringNotificationCardId: String?
        get() = (modalState[LauncherModalKey.CONFIGURE_NOTIFICATION_CARD] as? LauncherModal.ConfigureNotificationCard)?.cardId
        set(value) = modalState.setPayload(LauncherModalKey.CONFIGURE_NOTIFICATION_CARD, value) { LauncherModal.ConfigureNotificationCard(it) }

    var configuringNotificationsWidgetId: String?
        get() = (modalState[LauncherModalKey.CONFIGURE_NOTIFICATIONS_WIDGET] as? LauncherModal.ConfigureNotificationsWidget)?.widgetId
        set(value) = modalState.setPayload(LauncherModalKey.CONFIGURE_NOTIFICATIONS_WIDGET, value) { LauncherModal.ConfigureNotificationsWidget(it) }

    var configuringAppDrawerWidgetId: String?
        get() = (modalState[LauncherModalKey.CONFIGURE_APP_DRAWER_WIDGET] as? LauncherModal.ConfigureAppDrawerWidget)?.widgetId
        set(value) = modalState.setPayload(LauncherModalKey.CONFIGURE_APP_DRAWER_WIDGET, value) { LauncherModal.ConfigureAppDrawerWidget(it) }

    var pickingCanvasIconsContainerId: String?
        get() = (modalState[LauncherModalKey.PICK_CANVAS_ICONS] as? LauncherModal.PickCanvasIcons)?.containerId
        set(value) = modalState.setPayload(LauncherModalKey.PICK_CANVAS_ICONS, value) { LauncherModal.PickCanvasIcons(it) }

    var isSnoozedQueueOpen: Boolean
        get() = modalState.isOpen(LauncherModalKey.SNOOZED_QUEUE)
        set(value) = modalState.setFlag(LauncherModalKey.SNOOZED_QUEUE, value) { LauncherModal.SnoozedQueue }

    var appNotificationDialogTarget: AppInfo?
        get() = (modalState[LauncherModalKey.APP_NOTIFICATIONS_PREVIEW] as? LauncherModal.AppNotificationsPreview)?.app
        set(value) = modalState.setPayload(LauncherModalKey.APP_NOTIFICATIONS_PREVIEW, value) { LauncherModal.AppNotificationsPreview(it) }

    var isAllNotificationsDialogOpen: Boolean
        get() = modalState.isOpen(LauncherModalKey.ALL_NOTIFICATIONS)
        set(value) = modalState.setFlag(LauncherModalKey.ALL_NOTIFICATIONS, value) { LauncherModal.AllNotifications }

    var isNotificationHistoryOpen: Boolean
        get() = modalState.isOpen(LauncherModalKey.NOTIFICATION_HISTORY)
        set(value) = modalState.setFlag(LauncherModalKey.NOTIFICATION_HISTORY, value) { LauncherModal.NotificationHistory }

    var isLogViewerOpen: Boolean
        get() = modalState.isOpen(LauncherModalKey.LOG_VIEWER)
        set(value) = modalState.setFlag(LauncherModalKey.LOG_VIEWER, value) { LauncherModal.LogViewer }

    var isReorderPinnedDrawerOpen: Boolean
        get() = modalState.isOpen(LauncherModalKey.REORDER_PINNED_DRAWER)
        set(value) = modalState.setFlag(LauncherModalKey.REORDER_PINNED_DRAWER, value) { LauncherModal.ReorderPinnedDrawer }

    var openFolderStack by mutableStateOf<List<FolderContextTarget>>(emptyList())
    var openFolderTarget: FolderContextTarget?
        get() = openFolderStack.lastOrNull()
        set(value) {
            openFolderStack = if (value == null) emptyList() else listOf(value)
        }

    var renameFolderId: String?
        get() = (modalState[LauncherModalKey.RENAME_FOLDER] as? LauncherModal.RenameFolder)?.folderId
        set(value) = modalState.setPayload(LauncherModalKey.RENAME_FOLDER, value) { LauncherModal.RenameFolder(it) }

    var manageAppsFolderId: String?
        get() = (modalState[LauncherModalKey.MANAGE_FOLDER_ITEMS] as? LauncherModal.ManageFolderItems)?.folderId
        set(value) = modalState.setPayload(LauncherModalKey.MANAGE_FOLDER_ITEMS, value) { LauncherModal.ManageFolderItems(it) }

    var folderSettingsFolderId: String?
        get() = (modalState[LauncherModalKey.FOLDER_SETTINGS] as? LauncherModal.FolderSettings)?.folderId
        set(value) = modalState.setPayload(LauncherModalKey.FOLDER_SETTINGS, value) { LauncherModal.FolderSettings(it) }

    var folderIconPickerFolderId: String?
        get() = (modalState[LauncherModalKey.FOLDER_ICON_PICKER] as? LauncherModal.FolderIconPicker)?.folderId
        set(value) = modalState.setPayload(LauncherModalKey.FOLDER_ICON_PICKER, value) { LauncherModal.FolderIconPicker(it) }

    var pendingReorderFolderId by mutableStateOf<String?>(null)

    var creatingFolderLocation: FolderLocation?
        get() = (modalState[LauncherModalKey.CREATE_FOLDER] as? LauncherModal.CreateFolder)?.location
        set(value) = modalState.setPayload(LauncherModalKey.CREATE_FOLDER, value) { LauncherModal.CreateFolder(it) }

    var creatingSubfolderParentId: String?
        get() = (modalState[LauncherModalKey.CREATE_SUBFOLDER] as? LauncherModal.CreateSubfolder)?.parentFolderId
        set(value) = modalState.setPayload(LauncherModalKey.CREATE_SUBFOLDER, value) { LauncherModal.CreateSubfolder(it) }

    var movingFolderToParentId: String?
        get() = (modalState[LauncherModalKey.MOVE_FOLDER_TO_PARENT] as? LauncherModal.MoveFolderToParent)?.childFolderId
        set(value) = modalState.setPayload(LauncherModalKey.MOVE_FOLDER_TO_PARENT, value) { LauncherModal.MoveFolderToParent(it) }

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

    var movingWidgetToFolderId: String?
        get() = (modalState[LauncherModalKey.MOVE_WIDGET_TO_FOLDER] as? LauncherModal.MoveWidgetToFolder)?.widgetItemId
        set(value) = modalState.setPayload(LauncherModalKey.MOVE_WIDGET_TO_FOLDER, value) { LauncherModal.MoveWidgetToFolder(it) }

    var pendingDeleteFolderId: String?
        get() = (modalState[LauncherModalKey.DELETE_FOLDER] as? LauncherModal.DeleteFolder)?.folderId
        set(value) = modalState.setPayload(LauncherModalKey.DELETE_FOLDER, value) { LauncherModal.DeleteFolder(it) }

    var pendingDeleteShortcutId: String?
        get() = (modalState[LauncherModalKey.DELETE_SHORTCUT] as? LauncherModal.DeleteShortcut)?.shortcutId
        set(value) = modalState.setPayload(LauncherModalKey.DELETE_SHORTCUT, value) { LauncherModal.DeleteShortcut(it) }

    var pendingDeleteContactLookupKey: String?
        get() = (modalState[LauncherModalKey.DELETE_CONTACT] as? LauncherModal.DeleteContact)?.lookupKey
        set(value) = modalState.setPayload(LauncherModalKey.DELETE_CONTACT, value) { LauncherModal.DeleteContact(it) }

    var pendingRemovePageIndex: Int?
        get() = (modalState[LauncherModalKey.REMOVE_PAGE] as? LauncherModal.RemovePage)?.pageIndex
        set(value) = modalState.setPayload(LauncherModalKey.REMOVE_PAGE, value) { LauncherModal.RemovePage(it) }

    var pendingPinSearchShortcut: AvailableAppShortcutItem?
        get() = (modalState[LauncherModalKey.PIN_SEARCH_SHORTCUT] as? LauncherModal.PinSearchShortcut)?.shortcut
        set(value) = modalState.setPayload(LauncherModalKey.PIN_SEARCH_SHORTCUT, value) { LauncherModal.PinSearchShortcut(it) }

    var widgetPickerDestination: WidgetDestination?
        get() = (modalState[LauncherModalKey.WIDGET_PICKER] as? LauncherModal.WidgetPicker)?.destination
        set(value) = modalState.setPayload(LauncherModalKey.WIDGET_PICKER, value) { LauncherModal.WidgetPicker(it) }

    var shortcutPickerDestination: PinDestination?
        get() = (modalState[LauncherModalKey.SHORTCUT_PICKER] as? LauncherModal.ShortcutPicker)?.destination
        set(value) = modalState.setPayload(LauncherModalKey.SHORTCUT_PICKER, value) { LauncherModal.ShortcutPicker(it) }

    var contactPickerDestination: PinDestination?
        get() = (modalState[LauncherModalKey.CONTACT_PICKER] as? LauncherModal.ContactPicker)?.destination
        set(value) = modalState.setPayload(LauncherModalKey.CONTACT_PICKER, value) { LauncherModal.ContactPicker(it) }

    // --- Async picker & data caches ---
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
        pendingWidgetContainerToken = null
        activeContextMenu = null
    }

    fun hasAnyGlassBackdropOverlayOpen(): Boolean =
        isDrawerOpen ||
            openFolderTarget != null ||
            activeWidgetAzPadOverlay != null ||
            modalState.hasAnyOpen

    fun hasAnyModalOverlayOpen(): Boolean =
        hasAnyGlassBackdropOverlayOpen() ||
            activeDrag != null ||
            resizingWidgetId != null ||
            editingSmartHubWidgetId != null ||
            activeContextMenu != null ||
            pendingReorderFolderId != null

    fun dismissAllModalOverlays() {
        activeDrag = null
        dismissImmediateOverlays()
        modalState.clearAll()
        pendingSettingsSection = null
        notificationContainersTargetCardId = null
        sectionSettingsTargetCardId = null
        openFolderTarget = null
        resizingWidgetId = null
        editingSmartHubWidgetId = null
        activeWidgetAzPadOverlay = null
        pendingReorderFolderId = null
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
            is DragPayload.HomeResizable -> touchFallback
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
            is DragPayload.HomeResizable -> Unit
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
