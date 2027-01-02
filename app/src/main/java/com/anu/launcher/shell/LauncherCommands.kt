package com.anu.launcher.shell
import com.anu.launcher.feature.settings.LauncherSettingsSection

import androidx.compose.runtime.staticCompositionLocalOf
import com.anu.launcher.data.UpcomingCalendarEvent
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.DrawerViewType
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.LauncherActionType
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationActionItem
import com.anu.launcher.feature.drawer.ActiveAzPadOverlayState

/**
 * Centralized UI command contract dispatched from Home Screen, built-in widgets, Dock,
 * and built-in widgets back to [com.anu.launcher.shell.LauncherRoot] without multi-layer
 * callback prop drilling.
 */
sealed interface LauncherCommand {
    // Drawer, Search & Navigation
    data class OpenDrawer(
        val autoFocusSearch: Boolean = false,
        val azLetter: String? = null,
        val sortMode: DrawerSortMode? = null,
        val filterMode: DrawerFilterMode = DrawerFilterMode.ALL
    ) : LauncherCommand

    data class SetDrawerSortMode(val mode: DrawerSortMode) : LauncherCommand
    data class SetDrawerViewType(val viewType: DrawerViewType) : LauncherCommand
    data object ClearUsageSuggestions : LauncherCommand
    data class UpdateAzPadOverlay(val state: ActiveAzPadOverlayState?) : LauncherCommand
    data object OpenDockEditor : LauncherCommand
    data object OpenDrawerBarEditor : LauncherCommand
    data object OpenPagesOverview : LauncherCommand
    data object OpenCreateDrawerFolder : LauncherCommand
    data object OpenReorderFavourites : LauncherCommand
    data object OpenAddDrawerShortcut : LauncherCommand
    data object OpenAddDrawerContact : LauncherCommand
    data object RequestCreateContact : LauncherCommand
    data class ExecuteLauncherAction(val action: LauncherActionType) : LauncherCommand
    data object OpenSnoozedQueue : LauncherCommand
    data object OpenAllNotifications : LauncherCommand
    data object OpenNotificationHistory : LauncherCommand
    data object OpenNotificationRules : LauncherCommand

    data object OpenNotificationsSectionSettings : LauncherCommand
    data object OpenWeatherCalendarSectionSettings : LauncherCommand
    data object OpenManageLockedApps : LauncherCommand
    data object OpenLogViewer : LauncherCommand
    data class OpenSettings(val section: LauncherSettingsSection? = null) : LauncherCommand
    data object OpenThemeEditor : LauncherCommand
    data object ChangeWallpaper : LauncherCommand
    data object OpenAccessibilitySettings : LauncherCommand
    data object RequestBackupLayout : LauncherCommand
    data object RequestRestoreLayout : LauncherCommand

    // Home item interactions
    data class LaunchApp(val app: AppInfo) : LauncherCommand
    data class OpenAppInfo(val app: AppInfo) : LauncherCommand
    data class OpenInStore(val app: AppInfo) : LauncherCommand
    data class UninstallApp(val app: AppInfo) : LauncherCommand
    data class LaunchPinnedShortcut(val shortcut: PinnedShortcut) : LauncherCommand
    data class LaunchAvailableShortcut(val item: AvailableAppShortcutItem) : LauncherCommand
    data class PinAvailableShortcut(val item: AvailableAppShortcutItem) : LauncherCommand
    data class OpenContact(val contact: CachedContact) : LauncherCommand
    data class DialContact(val contact: CachedContact) : LauncherCommand
    data class MessageContact(val contact: CachedContact) : LauncherCommand
    data class LongPressSearchContact(val contact: CachedContact) : LauncherCommand
    data object RequestContactsPermission : LauncherCommand
    data class OpenHomeFolder(val folder: LauncherFolder) : LauncherCommand
    data class LongPressWidget(val itemId: String) : LauncherCommand
    data class SelectResizeItem(val itemId: String) : LauncherCommand
    data object FinishResizeWidget : LauncherCommand
    data class RebindHomeWidget(val widget: HomeItem.Widget) : LauncherCommand

    // Weather & Calendar feeds
    data object RefreshWeather : LauncherCommand
    data object ConfigureWeather : LauncherCommand
    data object RequestLocationPermission : LauncherCommand
    data object OpenWeatherDetails : LauncherCommand
    data object RequestCalendarPermission : LauncherCommand
    data class OpenCalendarEvent(val event: UpcomingCalendarEvent) : LauncherCommand
    data object OpenCalendarApp : LauncherCommand

    // Notifications feeds
    data object RequestNotificationAccess : LauncherCommand
    data class OpenNotification(val item: ActiveNotificationItem) : LauncherCommand
    data class TriggerNotificationAction(
        val item: ActiveNotificationItem,
        val action: NotificationActionItem
    ) : LauncherCommand
    data class SendDirectReply(
        val item: ActiveNotificationItem,
        val action: NotificationActionItem,
        val text: String,
        val dismissAfter: Boolean
    ) : LauncherCommand
    data class DismissNotification(val key: String) : LauncherCommand
    data class CreateRuleFromNotification(val item: ActiveNotificationItem) : LauncherCommand
    data object ClearAllClearableNotifications : LauncherCommand
}

val LocalLauncherDispatch = staticCompositionLocalOf<(LauncherCommand) -> Unit> { {} }
