package com.anu.launcher.model

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.pm.ShortcutInfo
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap

object HomeGridConfig {
    const val SUBGRID_SCALE = 2 // 1 full grid cell = 2 sub-grid units (0.5-cell precision)

    const val DEFAULT_COLUMNS = 4
    const val MIN_COLUMNS = 3
    const val MAX_COLUMNS = 8

    const val DEFAULT_ROWS = 6
    const val MIN_ROWS = 4
    const val MAX_ROWS = 10

    const val DEFAULT_DRAWER_COLUMNS = 4
    const val MIN_DRAWER_COLUMNS = 3
    const val MAX_DRAWER_COLUMNS = 6

    const val MAX_PAGES = 8
    const val MAX_SCROLLABLE_ROWS = 40
    const val MAX_SCROLLABLE_SUB_ROWS = MAX_SCROLLABLE_ROWS * SUBGRID_SCALE

    fun formatSubSpan(subUnits: Int): String {
        val whole = subUnits / SUBGRID_SCALE
        val rem = subUnits % SUBGRID_SCALE
        return if (rem == 0) "$whole" else "$whole.5"
    }
}

enum class HomeGestureAction(
    override val storageKey: String,
    val label: String,
    val launcherAction: LauncherActionType? = null
) : StorageKeyEnum {
    NONE("none", "Off", null),
    LOCK_SCREEN("lock_screen", "Lock Screen", LauncherActionType.LOCK_SCREEN),
    OPEN_DRAWER("open_drawer", "App Drawer", LauncherActionType.APP_DRAWER),
    OPEN_SEARCH("open_search", "Search", LauncherActionType.SEARCH),
    OPEN_SETTINGS("open_settings", "Settings", LauncherActionType.SETTINGS),
    PULL_NOTIFICATIONS("pull_notifications", "Pull Notification", LauncherActionType.PULL_NOTIFICATIONS),
    PULL_STATUS_BAR("pull_status_bar", "Pull Status Bar", LauncherActionType.PULL_STATUS_BAR),
    RECENTS("recents", "Recents", LauncherActionType.RECENTS),
    NOTIFICATIONS("notifications", "Notifications", LauncherActionType.NOTIFICATIONS),
    LOCK_ALL_APPS("lock_all_apps", "Lock Apps Now", LauncherActionType.LOCK_ALL_APPS),
    LAUNCH_APP("launch_app", "App", null),
    LAUNCH_SHORTCUT("launch_shortcut", "Shortcut", null);

    val needsAccessibility: Boolean
        get() = launcherAction?.needsAccessibility == true

    val needsNotificationAccess: Boolean
        get() = launcherAction?.needsNotificationAccess == true

    companion object {
        fun fromStorageKey(key: String?, default: HomeGestureAction): HomeGestureAction = enumFromStorageKey(key, default)
    }
}

enum class HomeGestureSlot(val label: String) {
    DOUBLE_TAP("Double-tap empty area"),
    SWIPE_UP("Swipe up on Home"),
    SWIPE_DOWN("Swipe down on Home")
}

@Immutable
data class GridCell(
    val col: Int,
    val row: Int
)

/**
 * Rectangle in sub-grid units (1 full cell = [HomeGridConfig.SUBGRID_SCALE] units).
 */
@Immutable
data class GridRect(
    val col: Int,
    val row: Int,
    val colSpan: Int,
    val rowSpan: Int
) {
    fun overlaps(other: GridRect): Boolean {
        return col < other.col + other.colSpan &&
            col + colSpan > other.col &&
            row < other.row + other.rowSpan &&
            row + rowSpan > other.row
    }

    fun isWithinGrid(subColumns: Int, subRows: Int): Boolean {
        return col >= 0 && row >= 0 && colSpan >= 1 && rowSpan >= 1 &&
            col + colSpan <= subColumns && row + rowSpan <= subRows
    }
}

enum class AppProfileType(
    override val storageKey: String,
    val label: String
) : StorageKeyEnum {
    PERSONAL("personal", "Personal"),
    WORK("work", "Work"),
    PRIVATE("private", "Private Space"),
    CLONE("clone", "Clone")
}

@Immutable
data class DeviceProfileInfo(
    val serialNumber: Long,
    val type: AppProfileType,
    val isQuietMode: Boolean = false,
    val isEntryPointHidden: Boolean = false
)

@Immutable
data class AppInfo(
    val label: String,
    val packageName: String,
    val activityName: String,
    val icon: ImageBitmap?,
    val firstInstallTime: Long = 0L,
    val lastUpdateTime: Long = 0L,
    val isSystemApp: Boolean = false,
    val userSerialNumber: Long = -1L,
    val profileType: AppProfileType = AppProfileType.PERSONAL,
    val isProfilePaused: Boolean = false
) {
    val key: String
        get() = if (profileType == AppProfileType.PERSONAL || userSerialNumber < 0L) {
            "$packageName/$activityName"
        } else {
            "$packageName/$activityName#u$userSerialNumber"
        }
    val isPersonalProfile: Boolean get() = profileType == AppProfileType.PERSONAL
    val notificationBadgeKey: String
        get() = if (isPersonalProfile || userSerialNumber < 0L) {
            packageName
        } else {
            "$packageName#u$userSerialNumber"
        }
}

object NewlyInstalledConfig {
    const val WINDOW_DAYS = 3L
    const val WINDOW_MS = WINDOW_DAYS * 24L * 60L * 60L * 1000L

    fun isNewlyInstalled(
        app: AppInfo,
        state: LauncherState,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (app.isSystemApp) return false
        val installedAt = app.firstInstallTime
        if (installedAt <= 0L) return false
        val ageMs = nowMillis - installedAt
        if (ageMs !in 0L until WINDOW_MS) return false
        val lastLaunch = state.usageStats[app.key]?.lastLaunchMillis ?: 0L
        return lastLaunch < installedAt
    }

    fun resolveNewlyInstalledApps(
        allApps: List<AppInfo>,
        state: LauncherState,
        nowMillis: Long = System.currentTimeMillis()
    ): List<AppInfo> = allApps
        .filter { isNewlyInstalled(it, state, nowMillis) }
        .sortedWith(
            compareByDescending<AppInfo> { it.firstInstallTime }
                .thenBy { it.label.lowercase() }
        )
}

@Immutable
data class AppShortcutItem(
    val shortcutInfo: ShortcutInfo,
    val label: String,
    val icon: ImageBitmap?
)

@Immutable
data class AvailableAppShortcutItem(
    val shortcutInfo: ShortcutInfo,
    val label: String,
    val appName: String,
    val packageName: String,
    val icon: ImageBitmap?
)

@Immutable
data class CreateShortcutActivityItem(
    val label: String,
    val appName: String,
    val packageName: String,
    val activityName: String,
    val icon: ImageBitmap?
)

/**
 * Canonical pinned shortcut stored in launcher state.
 * Supports both Android 8+ [LauncherApps] shortcuts ([shortcutId] != null)
 * and legacy intent-based shortcuts ([intentUri] != null).
 */
enum class LauncherActionType(
    val id: String,
    val uri: String,
    val label: String,
    val subtitle: String,
    val needsAccessibility: Boolean = false,
    val needsNotificationAccess: Boolean = false
) {
    LOCK_SCREEN(
        id = "builtin_lock_screen",
        uri = "launcher://builtin/lock_screen",
        label = "Lock Screen",
        subtitle = "Lock device screen with one tap",
        needsAccessibility = true
    ),
    PULL_NOTIFICATIONS(
        id = "builtin_pull_notifications",
        uri = "launcher://builtin/pull_notifications",
        label = "Pull Notification",
        subtitle = "Expand the system notification shade",
        needsAccessibility = true
    ),
    PULL_STATUS_BAR(
        id = "builtin_pull_status_bar",
        uri = "launcher://builtin/pull_status_bar",
        label = "Pull Status Bar",
        subtitle = "Expand system Quick Settings & status bar",
        needsAccessibility = true
    ),
    RECENTS(
        id = "builtin_recents",
        uri = "launcher://builtin/recents",
        label = "Recents",
        subtitle = "Open the recent apps switcher",
        needsAccessibility = true
    ),
    APP_DRAWER(
        id = "builtin_app_drawer",
        uri = "launcher://builtin/app_drawer",
        label = "App Drawer",
        subtitle = "Open the App Drawer"
    ),
    SEARCH(
        id = "builtin_search",
        uri = "launcher://builtin/search",
        label = "Search",
        subtitle = "Open App Drawer directly in search mode"
    ),
    NOTIFICATIONS(
        id = "builtin_all_notifications",
        uri = "launcher://builtin/all_notifications",
        label = "Notifications",
        subtitle = "Preview all active notifications in dialog",
        needsNotificationAccess = true
    ),
    SETTINGS(
        id = "builtin_settings",
        uri = "launcher://builtin/settings",
        label = "Settings",
        subtitle = "Open Launcher Settings"
    ),
    LOCK_ALL_APPS(
        id = "builtin_lock_all_apps",
        uri = "launcher://builtin/lock_all_apps",
        label = "Lock Apps Now",
        subtitle = "Immediately re-lock all locked apps & Hidden Vault"
    )
}

object LauncherBuiltinShortcuts {
    const val PACKAGE_NAME = "__launcher_builtin__"
    const val NOTIFICATION_HISTORY_ID = "builtin_notification_history"
    const val NOTIFICATION_HISTORY_URI = "launcher://builtin/notification_history"
    const val POPUP_WIDGET_URI_PREFIX = "launcher://builtin/popup_widget/"
    const val MIN_POPUP_WIDGET_HEIGHT_DP = 140
    const val MAX_POPUP_WIDGET_HEIGHT_DP = 560
    const val DEFAULT_POPUP_WIDGET_HEIGHT_DP = 260

    fun actionShortcut(action: LauncherActionType): PinnedShortcut = PinnedShortcut(
        id = action.id,
        label = action.label,
        packageName = PACKAGE_NAME,
        intentUri = action.uri
    )

    fun resolveAction(shortcut: PinnedShortcut): LauncherActionType? =
        LauncherActionType.entries.firstOrNull { action ->
            shortcut.intentUri == action.uri || shortcut.id == action.id
        }

    fun popupWidgetShortcut(
        label: String,
        appWidgetId: Int,
        providerComponent: String?,
        heightDp: Int = DEFAULT_POPUP_WIDGET_HEIGHT_DP,
        iconBase64: String? = null
    ): PinnedShortcut {
        val scId = "popup_widget_${java.util.UUID.randomUUID()}"
        return PinnedShortcut(
            id = scId,
            label = label.trim().ifEmpty { "Popup Widget" },
            packageName = PACKAGE_NAME,
            intentUri = "$POPUP_WIDGET_URI_PREFIX$scId",
            iconBase64 = iconBase64,
            popupWidgetId = appWidgetId,
            popupWidgetProvider = providerComponent,
            popupWidgetHeightDp = heightDp.coerceIn(MIN_POPUP_WIDGET_HEIGHT_DP, MAX_POPUP_WIDGET_HEIGHT_DP)
        )
    }

    fun isPopupWidget(shortcut: PinnedShortcut): Boolean =
        shortcut.popupWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID ||
            !shortcut.popupWidgetProvider.isNullOrBlank() ||
            shortcut.intentUri?.startsWith(POPUP_WIDGET_URI_PREFIX) == true

    fun notificationHistoryShortcut(): PinnedShortcut = PinnedShortcut(
        id = NOTIFICATION_HISTORY_ID,
        label = "Notification History",
        packageName = PACKAGE_NAME,
        intentUri = NOTIFICATION_HISTORY_URI
    )

    fun isAllNotifications(shortcut: PinnedShortcut): Boolean =
        resolveAction(shortcut) == LauncherActionType.NOTIFICATIONS

    fun isNotificationHistory(shortcut: PinnedShortcut): Boolean =
        shortcut.intentUri == NOTIFICATION_HISTORY_URI || shortcut.id == NOTIFICATION_HISTORY_ID

    fun isBuiltin(shortcut: PinnedShortcut): Boolean =
        shortcut.packageName == PACKAGE_NAME ||
            resolveAction(shortcut) != null ||
            isNotificationHistory(shortcut) ||
            isPopupWidget(shortcut)
}

@Immutable
data class PinnedShortcut(
    val id: String,
    val label: String,
    val packageName: String,
    val shortcutId: String? = null,
    val intentUri: String? = null,
    val iconBase64: String? = null,
    val popupWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID,
    val popupWidgetProvider: String? = null,
    val popupWidgetHeightDp: Int = LauncherBuiltinShortcuts.DEFAULT_POPUP_WIDGET_HEIGHT_DP
)

/**
 * Persisted summary for a contact cached in Most Used.
 */
@Immutable
data class CachedContact(
    val lookupKey: String,
    val contactId: Long,
    val displayName: String,
    val primaryPhone: String? = null,
    val photoUri: String? = null
)

enum class ContactDefaultActionType(
    override val storageKey: String,
    val label: String
) : StorageKeyEnum {
    CALL("call", "Call"),
    SMS("sms", "SMS"),
    EMAIL("email", "Email"),
    DYNAMIC_APP("dynamic_app", "App"),
    OPEN_CARD("open_card", "Open in Contacts");

    companion object {
        fun fromStorageKeyOrNull(key: String?): ContactDefaultActionType? = enumFromStorageKeyOrNull(key)
    }
}

@Immutable
data class ContactDefaultAction(
    val type: ContactDefaultActionType,
    val phoneNumber: String? = null,
    val emailAddress: String? = null,
    val packageName: String? = null,
    val mimeType: String? = null,
    val appName: String? = null,
    val actionLabel: String? = null
) {
    fun displaySummary(): String = when (type) {
        ContactDefaultActionType.CALL ->
            if (!phoneNumber.isNullOrBlank()) "Call $phoneNumber" else "Call"
        ContactDefaultActionType.SMS ->
            if (!phoneNumber.isNullOrBlank()) "SMS $phoneNumber" else "SMS"
        ContactDefaultActionType.EMAIL ->
            if (!emailAddress.isNullOrBlank()) "Email $emailAddress" else "Email"
        ContactDefaultActionType.DYNAMIC_APP -> {
            val app = appName?.trim().orEmpty().ifEmpty { packageName.orEmpty().ifEmpty { "App" } }
            val act = actionLabel?.trim().orEmpty()
            if (act.isNotEmpty() && !act.equals(app, ignoreCase = true)) "$app • $act" else app
        }
        ContactDefaultActionType.OPEN_CARD -> "Open in Contacts"
    }
}

enum class ContactDynamicActionKind {
    MESSAGE,
    VOICE_CALL,
    VIDEO_CALL,
    OTHER
}

@Immutable
data class ContactPhoneEntry(
    val number: String,
    val typeLabel: String
)

@Immutable
data class ContactEmailEntry(
    val address: String,
    val typeLabel: String
)

@Immutable
data class ContactDynamicAction(
    val dataRowId: Long,
    val mimeType: String,
    val packageName: String,
    val appName: String,
    val actionLabel: String,
    val detailLabel: String,
    val kind: ContactDynamicActionKind,
    val appIcon: ImageBitmap? = null,
    val activityName: String = ""
)

@Immutable
data class ContactActionDetails(
    val contact: CachedContact,
    val phones: List<ContactPhoneEntry> = emptyList(),
    val emails: List<ContactEmailEntry> = emptyList(),
    val dynamicActions: List<ContactDynamicAction> = emptyList()
)

/**
 * In-memory contact search / display item with optional shaped avatar bitmap and dynamic app actions.
 */
@Immutable
data class ContactInfo(
    val lookupKey: String,
    val contactId: Long,
    val displayName: String,
    val primaryPhone: String? = null,
    val photoUri: String? = null,
    val photo: ImageBitmap? = null,
    val dynamicActions: List<ContactDynamicAction> = emptyList()
) {
    fun toCachedContact(): CachedContact = CachedContact(
        lookupKey = lookupKey,
        contactId = contactId,
        displayName = displayName,
        primaryPhone = primaryPhone,
        photoUri = photoUri
    )
}

/**
 * Widget hosted directly inside a folder.
 * [providerComponent] is persisted in backups so widgets can be re-bound in-place after a clean restore.
 */
@Immutable
data class FolderWidget(
    val id: String,
    val appWidgetId: Int,
    val heightDp: Int = 160,
    val providerComponent: String? = null,
    val removePadding: Boolean? = null
)

/**
 * Canonical folder entity.
 * Both the App Drawer and Home Screen pages reference folders by [id].
 * Dragging a folder from Drawer to Home links the same [id] so name, apps, and folder widgets stay synced.
 */
@Immutable
data class LauncherFolder(
    val id: String,
    val name: String,
    val appKeys: List<String>,
    val widgets: List<FolderWidget> = emptyList(),
    val shortcutIds: List<String> = emptyList(),
    val contactLookupKeys: List<String> = emptyList(),
    val childFolderIds: List<String> = emptyList(),
    val sortMode: FolderSortMode? = null,
    val gridColumns: Int? = null,
    val gridRows: Int? = null,
    val showSections: Boolean? = null,
    val customItemOrder: List<String> = emptyList()
)

/**
 * All [col], [row], [colSpan], [rowSpan] values are stored in sub-grid units
 * where 2 units = 1 full grid cell (0.5-cell precision).
 */
@Immutable
sealed interface HomeItem {
    val id: String
    val col: Int
    val row: Int
    val colSpan: Int
    val rowSpan: Int

    fun gridRect(): GridRect = GridRect(col, row, colSpan, rowSpan)

    sealed interface Resizable : HomeItem

    @Immutable
    data class AppShortcut(
        override val id: String,
        val appKey: String,
        override val col: Int = 0,
        override val row: Int = 0
    ) : HomeItem {
        override val colSpan: Int get() = HomeGridConfig.SUBGRID_SCALE
        override val rowSpan: Int get() = HomeGridConfig.SUBGRID_SCALE
    }

    @Immutable
    data class FolderRef(
        override val id: String,
        val folderId: String,
        override val col: Int = 0,
        override val row: Int = 0,
        override val colSpan: Int = HomeGridConfig.SUBGRID_SCALE,
        override val rowSpan: Int = HomeGridConfig.SUBGRID_SCALE
    ) : HomeItem {
        val isEnlargedCard: Boolean
            get() = colSpan > HomeGridConfig.SUBGRID_SCALE || rowSpan > HomeGridConfig.SUBGRID_SCALE
    }

    @Immutable
    data class Widget(
        override val id: String,
        val appWidgetId: Int,
        override val col: Int = 0,
        override val row: Int = 0,
        override val colSpan: Int = 4 * HomeGridConfig.SUBGRID_SCALE,
        override val rowSpan: Int = 2 * HomeGridConfig.SUBGRID_SCALE,
        val providerComponent: String? = null,
        val removePadding: Boolean? = null
    ) : Resizable

    @Immutable
    data class SmartHub(
        override val id: String,
        override val col: Int = 0,
        override val row: Int = 0,
        override val colSpan: Int = 4 * HomeGridConfig.SUBGRID_SCALE,
        override val rowSpan: Int = 2 * HomeGridConfig.SUBGRID_SCALE,
        val showNotificationsOverride: Boolean? = null,
        val pinNotificationsOverride: Boolean? = null,
        val showHeaderOverride: Boolean? = null,
        val showWeatherCalendarOverride: Boolean? = null,
        val pinWeatherCalendarOverride: Boolean? = null,
        val hideBackgroundOverride: Boolean? = null,
        val blurBackgroundOverride: Boolean? = null,
        val searchPositionOverride: SmartHubSearchPosition? = null,
        val enabledContainerIdsOverride: List<String>? = null,
        val enabledHubWidgetIdsOverride: List<String>? = null,
        val sectionOrderOverride: List<String>? = null,
        val notificationIncludePackagesOverride: List<String>? = null,
        val notificationExcludePackagesOverride: List<String>? = null,
        val showAppDrawerOverride: Boolean? = null,
        val groupNotificationsOverride: Boolean? = null,
        val maxVisibleCountOverride: Int? = null,
        val enabledBuiltinIdsOverride: List<String>? = null
    ) : Resizable {
        val hasCustomOverrides: Boolean
            get() = showNotificationsOverride != null ||
                pinNotificationsOverride != null ||
                showHeaderOverride != null ||
                showWeatherCalendarOverride != null ||
                pinWeatherCalendarOverride != null ||
                hideBackgroundOverride != null ||
                blurBackgroundOverride != null ||
                searchPositionOverride != null ||
                enabledContainerIdsOverride != null ||
                enabledHubWidgetIdsOverride != null ||
                enabledBuiltinIdsOverride != null ||
                sectionOrderOverride != null ||
                notificationIncludePackagesOverride != null ||
                notificationExcludePackagesOverride != null ||
                showAppDrawerOverride != null ||
                groupNotificationsOverride != null ||
                maxVisibleCountOverride != null
    }

    @Immutable
    data class WeatherCalendarWidget(
        override val id: String,
        override val col: Int = 0,
        override val row: Int = 0,
        override val colSpan: Int = 4 * HomeGridConfig.SUBGRID_SCALE,
        override val rowSpan: Int = 3,
        val showWeatherOverride: Boolean? = null,
        val showCalendarOverride: Boolean? = null
    ) : Resizable

    @Immutable
    data class NotificationsWidget(
        override val id: String,
        override val col: Int = 0,
        override val row: Int = 0,
        override val colSpan: Int = 4 * HomeGridConfig.SUBGRID_SCALE,
        override val rowSpan: Int = 2 * HomeGridConfig.SUBGRID_SCALE,
        val showHeaderOverride: Boolean? = null,
        val hideBackgroundOverride: Boolean? = null,
        val notificationIncludePackagesOverride: List<String>? = null,
        val notificationExcludePackagesOverride: List<String>? = null,
        val groupNotificationsOverride: Boolean? = null,
        val maxVisibleCountOverride: Int? = null
    ) : Resizable {
        val hasCustomOverrides: Boolean
            get() = showHeaderOverride != null ||
                hideBackgroundOverride != null ||
                notificationIncludePackagesOverride != null ||
                notificationExcludePackagesOverride != null ||
                groupNotificationsOverride != null ||
                maxVisibleCountOverride != null
    }

    @Immutable
    data class AppDrawerWidget(
        override val id: String,
        override val col: Int = 0,
        override val row: Int = 0,
        override val colSpan: Int = 4 * HomeGridConfig.SUBGRID_SCALE,
        override val rowSpan: Int = 3 * HomeGridConfig.SUBGRID_SCALE,
        val layoutStyleOverride: DrawerLayoutStyle? = null,
        val columnsOverride: Int? = null,
        val searchBarPositionOverride: DrawerSearchBarPosition? = null,
        val showBottomBarOverride: Boolean? = null,
        val showSectionsOverride: Boolean? = null,
        val hiddenSectionsOverride: Set<DrawerSectionOption>? = null,
        val hideHomeAppsOverride: Boolean? = null,
        val azRailPositionOverride: DrawerAzRailPosition? = null
    ) : Resizable {
        val hasCustomOverrides: Boolean
            get() = layoutStyleOverride != null ||
                columnsOverride != null ||
                searchBarPositionOverride != null ||
                showBottomBarOverride != null ||
                showSectionsOverride != null ||
                hiddenSectionsOverride != null ||
                hideHomeAppsOverride != null ||
                azRailPositionOverride != null
    }

    @Immutable
    data class PinnedShortcutRef(
        override val id: String,
        val shortcutId: String,
        override val col: Int = 0,
        override val row: Int = 0
    ) : HomeItem {
        override val colSpan: Int get() = HomeGridConfig.SUBGRID_SCALE
        override val rowSpan: Int get() = HomeGridConfig.SUBGRID_SCALE
    }

    @Immutable
    data class ContactRef(
        override val id: String,
        val lookupKey: String,
        override val col: Int = 0,
        override val row: Int = 0
    ) : HomeItem {
        override val colSpan: Int get() = HomeGridConfig.SUBGRID_SCALE
        override val rowSpan: Int get() = HomeGridConfig.SUBGRID_SCALE
    }
}

@Immutable
data class HomePage(
    val id: String,
    val items: List<HomeItem> = emptyList(),
    val verticalScrollEnabled: Boolean = false
)

@Immutable
data class WidgetProviderItem(
    val providerInfo: AppWidgetProviderInfo,
    val label: String,
    val appName: String,
    val defaultHeightDp: Int,
    val defaultColSpan: Int = 4, // in full grid cells for display
    val defaultRowSpan: Int = 2, // in full grid cells for display
    val preview: ImageBitmap?
)

enum class FolderLocation {
    HOME,
    DRAWER
}

sealed interface WidgetDestination {
    @Immutable
    data class HomePageTarget(val pageIndex: Int) : WidgetDestination
    @Immutable
    data class FolderTarget(val folderId: String) : WidgetDestination

    @Immutable
    data class SmartHubContainerTarget(val containerId: String) : WidgetDestination
    @Immutable
    data class SmartHubDirectWidgetTarget(val targetHubId: String? = null) : WidgetDestination
    @Immutable
    data class RebindHomeWidget(val itemId: String) : WidgetDestination
    @Immutable
    data class RebindFolderWidget(val folderId: String, val folderWidgetId: String) : WidgetDestination
    @Immutable
    data class RebindSmartHubWidget(val hubWidgetId: String, val slotId: String) : WidgetDestination
    @Immutable
    data class PopupWidgetShortcutTarget(val pinDestination: PinDestination) : WidgetDestination
    @Immutable
    data class RebindPopupWidgetShortcut(val shortcutId: String) : WidgetDestination
}
