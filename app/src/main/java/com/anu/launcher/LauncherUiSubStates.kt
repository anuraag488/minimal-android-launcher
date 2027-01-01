package com.anu.launcher

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntSize
import com.anu.launcher.data.UpcomingCalendarEvent
import com.anu.launcher.data.WeatherUiState
import com.anu.launcher.feature.drawer.ActiveAzPadOverlayState
import com.anu.launcher.model.ActiveDrag
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AppShortcutItem
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.ContactInfo
import com.anu.launcher.model.CreateShortcutActivityItem
import com.anu.launcher.model.DeviceProfileInfo
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.WidgetProviderItem

@Stable
internal class LauncherAppCatalogState {
    var allApps by mutableStateOf<List<AppInfo>>(emptyList())
    var deviceProfiles by mutableStateOf<List<DeviceProfileInfo>>(emptyList())
    var profileRefreshTick by mutableIntStateOf(0)
    var refreshTrigger by mutableIntStateOf(0)
    var widgetPackageRefreshEpoch by mutableIntStateOf(0)
    val widgetPackageEpochs = mutableStateMapOf<String, Int>()
    var shortcutIcons by mutableStateOf(emptyMap<String, ImageBitmap?>())
    var cachedContactPhotos by mutableStateOf(emptyMap<String, ImageBitmap?>())
}

@Stable
internal class LauncherDrawerSessionState {
    var isDrawerOpen by mutableStateOf(false)
    var drawerAutoFocusSearch by mutableStateOf(false)
    var drawerSearchQuery by mutableStateOf("")
    var drawerAzFilterLetter by mutableStateOf<String?>(null)
    var drawerFilterMode by mutableStateOf(DrawerFilterMode.ALL)
    var activeWidgetAzPadOverlay by mutableStateOf<ActiveAzPadOverlayState?>(null)
    var appShortcutSearchResults by mutableStateOf<List<AvailableAppShortcutItem>>(emptyList())
    var contactSearchResults by mutableStateOf<List<ContactInfo>>(emptyList())

    fun closeAndReset() {
        activeWidgetAzPadOverlay = null
        if (isDrawerOpen) {
            isDrawerOpen = false
            drawerAutoFocusSearch = false
            drawerSearchQuery = ""
            drawerAzFilterLetter = null
            drawerFilterMode = DrawerFilterMode.ALL
        }
    }
}

@Stable
internal class LauncherGestureDragState {
    var activeDrag by mutableStateOf<ActiveDrag?>(null)
    var rootSize by mutableStateOf(IntSize.Zero)
    var resizingWidgetId by mutableStateOf<String?>(null)
    var isResizeModeActive by mutableStateOf(false)

    fun clear() {
        activeDrag = null
        resizingWidgetId = null
        isResizeModeActive = false
    }
}

@Stable
internal class LauncherOverlayNavigationState(
    private val layout: LauncherLayoutRegistry
) {
    var activeContextMenu by mutableStateOf<ContextMenuTarget?>(null)
    val activeAppMenuTarget: AppMenuTarget?
        get() = (activeContextMenu as? ContextMenuTarget.App)?.target

    var activeDialogs by mutableStateOf<List<LauncherDialog>>(emptyList())
    var isPagesOverviewOpen by mutableStateOf(false)
    var activePopupWidgetShortcutId by mutableStateOf<String?>(null)
    var pickerAutoSelectToken by mutableStateOf<Pair<Int, String>?>(null)

    var openFolderStack by mutableStateOf<List<FolderContextTarget>>(emptyList())
    var openFolderTarget: FolderContextTarget?
        get() = openFolderStack.lastOrNull()
        set(value) {
            openFolderStack = if (value == null) emptyList() else listOf(value)
        }
    var pendingReorderFolderId by mutableStateOf<String?>(null)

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

    fun dismissImmediateOverlays() {
        activeContextMenu = null
    }

    fun dismissAll() {
        dismissImmediateOverlays()
        openFolderTarget = null
        isPagesOverviewOpen = false
        activePopupWidgetShortcutId = null
        pendingReorderFolderId = null
        activeDialogs = emptyList()
    }
}

@Stable
internal class LauncherLiveFeedsAndPickersState {
    var weatherRefreshTick by mutableIntStateOf(0)
    var lastHandledWeatherRefreshTick: Int = 0
    var weatherScheduleTick by mutableIntStateOf(0)
    var weatherState by mutableStateOf<WeatherUiState>(WeatherUiState.Loading())
    var lastWeatherFetchKey: String = ""
    var upcomingCalendarEvents by mutableStateOf<List<UpcomingCalendarEvent>>(emptyList())
    var calendarBoundaryTick by mutableIntStateOf(0)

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
}
