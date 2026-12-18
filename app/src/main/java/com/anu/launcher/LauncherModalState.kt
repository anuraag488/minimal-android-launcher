package com.anu.launcher

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.NotificationCardItemContainer
import com.anu.launcher.model.PinDestination
import com.anu.launcher.model.WidgetDestination
import com.anu.launcher.ui.components.LauncherSettingsSection
import com.anu.launcher.ui.components.RuleEditorSheetSeed

/**
 * Mutually-exclusive in-window contextual menus triggered by long-pressing an item, folder,
 * or widget. Modeling them as a sealed hierarchy guarantees at most one context menu is open
 * at a time and makes [LauncherUiState.dismissImmediateOverlays] exhaustive by construction.
 */
internal sealed interface ImmediateContextMenu {
    data class App(val target: AppMenuTarget) : ImmediateContextMenu
    data class Folder(val target: FolderContextTarget) : ImmediateContextMenu
    data class Shortcut(val target: PinnedShortcutMenuTarget) : ImmediateContextMenu
    data class Contact(val target: ContactMenuTarget) : ImmediateContextMenu
    data class Widget(
        val targetId: String,
        val smartHubContainerToken: String? = null
    ) : ImmediateContextMenu
    data class CanvasWidget(val target: CanvasWidgetMenuTarget) : ImmediateContextMenu
}

/**
 * Slot keys for stacked modal dialogs/sheets hosted in [LauncherModalHostState].
 * Distinct keys allow valid stacked flows (e.g. Settings -> WeatherConfig, Rules -> RuleEditor,
 * FolderItemPicker -> ShortcutPicker) while ensuring every modal participates automatically in
 * glass backdrop blur, Home-button dismissal, and `hasAnyModalOverlayOpen()`.
 */
internal enum class LauncherModalKey {
    HOME_MENU,
    PAGES_OVERVIEW,
    POPUP_WIDGET,
    LAUNCHER_ACTION_PICKER,
    BACKUP_EXPORT_CONFIRM,
    HOME_ADD_ITEM_PICKER,
    SETTINGS,
    WEATHER_CONFIG,
    NOTIFICATION_RULES,
    NOTIFICATION_RULE_EDITOR,
    NOTIFICATION_CONTAINERS,
    EDIT_WEATHER_CALENDAR_CONTAINER,
    EDIT_NOTIFICATIONS_CONTAINER,
    EDIT_APP_DRAWER_CONTAINER,
    EDIT_NOTIFICATION_CONTAINER,
    CREATE_NOTIFICATION_CONTAINER,
    CONFIGURE_NOTIFICATION_CARD,
    CONFIGURE_NOTIFICATIONS_WIDGET,
    CONFIGURE_APP_DRAWER_WIDGET,
    PICK_CANVAS_ICONS,
    SNOOZED_QUEUE,
    APP_NOTIFICATIONS_PREVIEW,
    ALL_NOTIFICATIONS,
    NOTIFICATION_HISTORY,
    LOG_VIEWER,
    REORDER_PINNED_DRAWER,
    RENAME_FOLDER,
    MANAGE_FOLDER_ITEMS,
    FOLDER_SETTINGS,
    FOLDER_ICON_PICKER,
    CREATE_FOLDER,
    CREATE_SUBFOLDER,
    MOVE_FOLDER_TO_PARENT,
    MOVE_WIDGET_TO_FOLDER,
    WIDGET_PICKER,
    SHORTCUT_PICKER,
    CONTACT_PICKER,
    PIN_SEARCH_SHORTCUT,
    DELETE_FOLDER,
    DELETE_SHORTCUT,
    DELETE_CONTACT,
    REMOVE_PAGE
}

internal sealed interface LauncherModal {
    val key: LauncherModalKey

    data object HomeMenu : LauncherModal {
        override val key get() = LauncherModalKey.HOME_MENU
    }
    data object PagesOverview : LauncherModal {
        override val key get() = LauncherModalKey.PAGES_OVERVIEW
    }
    data class PopupWidget(val shortcutId: String) : LauncherModal {
        override val key get() = LauncherModalKey.POPUP_WIDGET
    }
    data class LauncherActionPicker(val destination: PinDestination) : LauncherModal {
        override val key get() = LauncherModalKey.LAUNCHER_ACTION_PICKER
    }
    data object BackupExportConfirm : LauncherModal {
        override val key get() = LauncherModalKey.BACKUP_EXPORT_CONFIRM
    }
    data object HomeAddItemPicker : LauncherModal {
        override val key get() = LauncherModalKey.HOME_ADD_ITEM_PICKER
    }
    data class Settings(val initialSection: LauncherSettingsSection? = null) : LauncherModal {
        override val key get() = LauncherModalKey.SETTINGS
    }
    data object WeatherConfig : LauncherModal {
        override val key get() = LauncherModalKey.WEATHER_CONFIG
    }
    data object NotificationRules : LauncherModal {
        override val key get() = LauncherModalKey.NOTIFICATION_RULES
    }
    data class NotificationRuleEditor(val seed: RuleEditorSheetSeed) : LauncherModal {
        override val key get() = LauncherModalKey.NOTIFICATION_RULE_EDITOR
    }
    data object NotificationContainers : LauncherModal {
        override val key get() = LauncherModalKey.NOTIFICATION_CONTAINERS
    }
    data object EditWeatherCalendarContainer : LauncherModal {
        override val key get() = LauncherModalKey.EDIT_WEATHER_CALENDAR_CONTAINER
    }
    data object EditNotificationsContainer : LauncherModal {
        override val key get() = LauncherModalKey.EDIT_NOTIFICATIONS_CONTAINER
    }
    data object EditAppDrawerContainer : LauncherModal {
        override val key get() = LauncherModalKey.EDIT_APP_DRAWER_CONTAINER
    }
    data class EditNotificationContainer(val container: NotificationCardItemContainer) : LauncherModal {
        override val key get() = LauncherModalKey.EDIT_NOTIFICATION_CONTAINER
    }
    data object CreateNotificationContainer : LauncherModal {
        override val key get() = LauncherModalKey.CREATE_NOTIFICATION_CONTAINER
    }
    data class ConfigureNotificationCard(val cardId: String) : LauncherModal {
        override val key get() = LauncherModalKey.CONFIGURE_NOTIFICATION_CARD
    }
    data class ConfigureNotificationsWidget(val widgetId: String) : LauncherModal {
        override val key get() = LauncherModalKey.CONFIGURE_NOTIFICATIONS_WIDGET
    }
    data class ConfigureAppDrawerWidget(val widgetId: String) : LauncherModal {
        override val key get() = LauncherModalKey.CONFIGURE_APP_DRAWER_WIDGET
    }
    data class PickCanvasIcons(val containerId: String) : LauncherModal {
        override val key get() = LauncherModalKey.PICK_CANVAS_ICONS
    }
    data object SnoozedQueue : LauncherModal {
        override val key get() = LauncherModalKey.SNOOZED_QUEUE
    }
    data class AppNotificationsPreview(val app: AppInfo) : LauncherModal {
        override val key get() = LauncherModalKey.APP_NOTIFICATIONS_PREVIEW
    }
    data object AllNotifications : LauncherModal {
        override val key get() = LauncherModalKey.ALL_NOTIFICATIONS
    }
    data object NotificationHistory : LauncherModal {
        override val key get() = LauncherModalKey.NOTIFICATION_HISTORY
    }
    data object LogViewer : LauncherModal {
        override val key get() = LauncherModalKey.LOG_VIEWER
    }
    data object ReorderPinnedDrawer : LauncherModal {
        override val key get() = LauncherModalKey.REORDER_PINNED_DRAWER
    }
    data class RenameFolder(val folderId: String) : LauncherModal {
        override val key get() = LauncherModalKey.RENAME_FOLDER
    }
    data class ManageFolderItems(val folderId: String) : LauncherModal {
        override val key get() = LauncherModalKey.MANAGE_FOLDER_ITEMS
    }
    data class FolderSettings(val folderId: String) : LauncherModal {
        override val key get() = LauncherModalKey.FOLDER_SETTINGS
    }
    data class FolderIconPicker(val folderId: String) : LauncherModal {
        override val key get() = LauncherModalKey.FOLDER_ICON_PICKER
    }
    data class CreateFolder(val location: FolderLocation) : LauncherModal {
        override val key get() = LauncherModalKey.CREATE_FOLDER
    }
    data class CreateSubfolder(val parentFolderId: String) : LauncherModal {
        override val key get() = LauncherModalKey.CREATE_SUBFOLDER
    }
    data class MoveFolderToParent(val childFolderId: String) : LauncherModal {
        override val key get() = LauncherModalKey.MOVE_FOLDER_TO_PARENT
    }
    data class MoveWidgetToFolder(val widgetItemId: String) : LauncherModal {
        override val key get() = LauncherModalKey.MOVE_WIDGET_TO_FOLDER
    }
    data class WidgetPicker(val destination: WidgetDestination) : LauncherModal {
        override val key get() = LauncherModalKey.WIDGET_PICKER
    }
    data class ShortcutPicker(val destination: PinDestination) : LauncherModal {
        override val key get() = LauncherModalKey.SHORTCUT_PICKER
    }
    data class ContactPicker(val destination: PinDestination) : LauncherModal {
        override val key get() = LauncherModalKey.CONTACT_PICKER
    }
    data class PinSearchShortcut(val shortcut: AvailableAppShortcutItem) : LauncherModal {
        override val key get() = LauncherModalKey.PIN_SEARCH_SHORTCUT
    }
    data class DeleteFolder(val folderId: String) : LauncherModal {
        override val key get() = LauncherModalKey.DELETE_FOLDER
    }
    data class DeleteShortcut(val shortcutId: String) : LauncherModal {
        override val key get() = LauncherModalKey.DELETE_SHORTCUT
    }
    data class DeleteContact(val lookupKey: String) : LauncherModal {
        override val key get() = LauncherModalKey.DELETE_CONTACT
    }
    data class RemovePage(val pageIndex: Int) : LauncherModal {
        override val key get() = LauncherModalKey.REMOVE_PAGE
    }
}

@Stable
internal class LauncherModalHostState {
    val activeModals = mutableStateMapOf<LauncherModalKey, LauncherModal>()

    val hasAnyOpen: Boolean
        get() = activeModals.isNotEmpty()

    operator fun get(key: LauncherModalKey): LauncherModal? = activeModals[key]

    fun isOpen(key: LauncherModalKey): Boolean = activeModals.containsKey(key)

    fun open(modal: LauncherModal) {
        activeModals[modal.key] = modal
    }

    fun close(key: LauncherModalKey) {
        activeModals.remove(key)
    }

    fun setFlag(key: LauncherModalKey, open: Boolean, factory: () -> LauncherModal) {
        if (open) {
            activeModals[key] = factory()
        } else {
            activeModals.remove(key)
        }
    }

    fun <T : Any> setPayload(key: LauncherModalKey, value: T?, factory: (T) -> LauncherModal) {
        if (value != null) {
            activeModals[key] = factory(value)
        } else {
            activeModals.remove(key)
        }
    }

    fun clearAll() {
        activeModals.clear()
    }
}
