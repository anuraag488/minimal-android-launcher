package com.anu.launcher.shell

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.WeatherUiState
import com.anu.launcher.data.clearUsageHistory
import com.anu.launcher.data.recordContactInteraction
import com.anu.launcher.data.recordFolderOpen
import com.anu.launcher.feature.notifications.RuleEditorSheetSeed
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.DrawerFilterMode
import com.anu.launcher.model.FolderLocation
import com.anu.launcher.model.LauncherActionType
import com.anu.launcher.model.PinDestination
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.WeatherTapAction
import com.anu.launcher.model.WidgetDestination
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.LauncherSettingsActivity
import com.anu.launcher.system.LauncherSystemIntentHelper

/**
 * Centralized [LauncherCommand] dispatcher extracted from [LauncherRoot] so root composition
 * remains concise and command routing is isolated in one file.
 */
@Composable
internal fun rememberLauncherCommandDispatcher(
    context: Context,
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    currentPageIndex: Int,
    isEditLocked: Boolean,
    executeLauncherAction: (LauncherActionType) -> Unit,
    executePinnedShortcut: (PinnedShortcut) -> Unit,
    handleContactTap: (CachedContact) -> Unit,
    launchOrPreviewApp: (AppInfo) -> Unit,
    requestBackupLayout: () -> Unit,
    callbacks: LauncherActivityCallbacks
): (LauncherCommand) -> Unit {
    val latestCurrentPageIndexForDispatch by rememberUpdatedState(currentPageIndex)
    val latestHomeGridLockedForDispatch by rememberUpdatedState(isEditLocked)
    val latestExecuteLauncherActionForDispatch by rememberUpdatedState(executeLauncherAction)
    val latestExecutePinnedShortcutForDispatch by rememberUpdatedState(executePinnedShortcut)
    val latestHandleContactTapForDispatch by rememberUpdatedState(handleContactTap)
    val launcherDispatch: (LauncherCommand) -> Unit = remember(ui, stateHolder, callbacks, launchOrPreviewApp, requestBackupLayout) {
        { cmd ->
            when (cmd) {
                is LauncherCommand.OpenDrawer -> {
                    ui.resizingWidgetId = null
                    if (cmd.sortMode != null) {
                        stateHolder.updateSettings { copy(drawerSortMode = cmd.sortMode) }
                    }
                    if (cmd.filterMode == DrawerFilterMode.HIDDEN) {
                        stateHolder.runWithHiddenVaultUnlock(callbacks) {
                            ui.drawerSearchQuery = ""
                            ui.drawerAzFilterLetter = cmd.azLetter
                            ui.drawerFilterMode = DrawerFilterMode.HIDDEN
                            ui.drawerAutoFocusSearch = cmd.autoFocusSearch
                            ui.isDrawerOpen = true
                        }
                    } else {
                        ui.drawerSearchQuery = ""
                        ui.drawerAzFilterLetter = cmd.azLetter
                        ui.drawerFilterMode = cmd.filterMode
                        ui.drawerAutoFocusSearch = cmd.autoFocusSearch
                        ui.isDrawerOpen = true
                    }
                }
                is LauncherCommand.SetDrawerSortMode -> stateHolder.updateSettings { copy(drawerSortMode = cmd.mode) }
                is LauncherCommand.SetDrawerViewType -> stateHolder.updateSettings { copy(drawerViewType = cmd.viewType) }
                LauncherCommand.ClearUsageSuggestions -> {
                    stateHolder.clearUsageHistory()
                    callbacks.onShowToast("Cleared Frequent history")
                }
                is LauncherCommand.UpdateAzPadOverlay -> ui.activeWidgetAzPadOverlay = cmd.state
                LauncherCommand.OpenDockEditor -> ui.openDialog(LauncherDialog.DockEditor)
                LauncherCommand.OpenDrawerBarEditor -> ui.openDialog(LauncherDialog.DrawerBarEditor)
                LauncherCommand.OpenPagesOverview -> {
                    ui.dismissImmediateOverlays()
                    ui.resizingWidgetId = null
                    ui.isPagesOverviewOpen = true
                }
                LauncherCommand.OpenCreateDrawerFolder -> ui.openDialog(LauncherDialog.CreateFolder(FolderLocation.DRAWER))
                LauncherCommand.OpenReorderFavourites -> ui.openDialog(LauncherDialog.ReorderPinnedDrawer)
                LauncherCommand.OpenAddDrawerShortcut -> ui.openDialog(LauncherDialog.ShortcutPicker(PinDestination.DrawerTarget))
                LauncherCommand.OpenAddDrawerContact -> ui.openDialog(LauncherDialog.ContactPicker(PinDestination.DrawerTarget))
                LauncherCommand.RequestCreateContact -> callbacks.onRequestCreateContact(null)
                is LauncherCommand.ExecuteLauncherAction -> latestExecuteLauncherActionForDispatch(cmd.action)
                LauncherCommand.OpenSnoozedQueue -> {
                    ui.openFolderTarget = null
                    ui.openDialog(LauncherDialog.SnoozedQueue)
                }
                LauncherCommand.OpenAllNotifications -> {
                    ui.openFolderTarget = null
                    ui.openDialog(LauncherDialog.AllNotifications)
                }
                LauncherCommand.OpenNotificationHistory -> {
                    ui.openFolderTarget = null
                    ui.openDialog(LauncherDialog.NotificationHistory)
                }
                LauncherCommand.OpenNotificationRules -> {
                    ui.openFolderTarget = null
                    ui.openDialog(LauncherDialog.NotificationRules)
                }

                LauncherCommand.OpenNotificationsSectionSettings -> {
                    ui.openFolderTarget = null
                    ui.openNotificationsSectionSettings()
                }
                LauncherCommand.OpenWeatherCalendarSectionSettings -> ui.openWeatherCalendarSectionSettings()
                LauncherCommand.OpenManageLockedApps -> ui.openDialog(LauncherDialog.ManageLockedApps)
                LauncherCommand.OpenLogViewer -> ui.openDialog(LauncherDialog.LogViewer)
                is LauncherCommand.OpenSettings -> {
                    LauncherSettingsActivity.launch(context, initialSection = cmd.section)
                }
                LauncherCommand.OpenThemeEditor -> {
                    LauncherSettingsActivity.launch(context, openThemeEditor = true)
                }
                LauncherCommand.ChangeWallpaper -> LauncherSystemIntentHelper.openWallpaperPicker(context, callbacks.onShowToast)
                LauncherCommand.OpenAccessibilitySettings -> LauncherSystemIntentHelper.openAccessibilitySettings(context, callbacks.onShowToast)
                LauncherCommand.RequestBackupLayout -> requestBackupLayout()
                LauncherCommand.RequestRestoreLayout -> callbacks.onRestoreLayout()

                is LauncherCommand.LaunchApp -> launchOrPreviewApp(cmd.app)
                is LauncherCommand.OpenAppInfo -> LauncherSystemIntentHelper.openAppInfo(context, cmd.app)
                is LauncherCommand.OpenInStore -> LauncherSystemIntentHelper.openInAppStore(context, cmd.app, callbacks.onShowToast)
                is LauncherCommand.UninstallApp -> LauncherSystemIntentHelper.uninstallApp(context, cmd.app, callbacks.onShowToast)
                is LauncherCommand.LaunchPinnedShortcut -> latestExecutePinnedShortcutForDispatch(cmd.shortcut)
                is LauncherCommand.LaunchAvailableShortcut -> {
                    launchAvailableShortcutRespectingLock(
                        context = context,
                        item = cmd.item,
                        stateHolder = stateHolder,
                        callbacks = callbacks,
                        beforeLaunch = { ui.openFolderTarget = null }
                    )
                }
                is LauncherCommand.PinAvailableShortcut -> {
                    ui.openDialog(LauncherDialog.PinSearchShortcutConfirm(cmd.item))
                }
                is LauncherCommand.OpenContact -> latestHandleContactTapForDispatch(cmd.contact)
                is LauncherCommand.DialContact -> {
                    ui.openFolderTarget = null
                    stateHolder.recordContactInteraction(cmd.contact)
                    val phone = cmd.contact.primaryPhone
                    if (phone.isNullOrBlank()) callbacks.onOpenContact(cmd.contact) else callbacks.onDialContact(phone)
                }
                is LauncherCommand.MessageContact -> {
                    ui.openFolderTarget = null
                    stateHolder.recordContactInteraction(cmd.contact)
                    val phone = cmd.contact.primaryPhone
                    if (phone.isNullOrBlank()) callbacks.onOpenContact(cmd.contact) else callbacks.onMessageContact(phone)
                }
                is LauncherCommand.LongPressSearchContact -> {
                    openDrawerContactContextMenu(ui, stateHolder.stateWithUsage, cmd.contact)
                }
                LauncherCommand.RequestContactsPermission -> callbacks.onRequestContactsPermission()
                is LauncherCommand.OpenHomeFolder -> {
                    stateHolder.recordFolderOpen(cmd.folder.id)
                    val anchor = ui.layout.resolveHomeFolderRect(stateHolder.state, latestCurrentPageIndexForDispatch, cmd.folder.id)
                    ui.openFolderTarget = FolderContextTarget(
                        folderId = cmd.folder.id,
                        location = FolderLocation.HOME,
                        anchorRect = anchor,
                        touchPosition = ui.layout.lastTouchRootPos
                    )
                }
                is LauncherCommand.LongPressWidget -> {
                    if (latestHomeGridLockedForDispatch) {
                        callbacks.onShowToast("Layout editing is locked")
                    } else {
                        ui.resizingWidgetId = null
                        ui.activeContextMenu = ContextMenuTarget.HomeWidget(cmd.itemId)
                    }
                }

                is LauncherCommand.SelectResizeItem -> {
                    if (!latestHomeGridLockedForDispatch) {
                        ui.activeContextMenu = null
                        ui.isResizeModeActive = true
                        ui.resizingWidgetId = cmd.itemId
                    }
                }
                LauncherCommand.FinishResizeWidget -> {
                    ui.resizingWidgetId = null
                    ui.isResizeModeActive = false
                }
                is LauncherCommand.RebindHomeWidget -> {
                    cmd.widget.providerComponent?.let { comp ->
                        callbacks.onRequestRebindWidget(comp, WidgetDestination.RebindHomeWidget(cmd.widget.id))
                    }
                }

                LauncherCommand.RefreshWeather -> ui.weatherRefreshTick++
                LauncherCommand.ConfigureWeather -> ui.openDialog(LauncherDialog.WeatherConfig)
                LauncherCommand.RequestLocationPermission -> callbacks.onRequestLocationPermission()
                LauncherCommand.OpenWeatherDetails -> {
                    val snap = when (val ws = ui.weatherState) {
                        is WeatherUiState.Loaded -> ws.snapshot
                        is WeatherUiState.Loading -> ws.previous
                        is WeatherUiState.Error -> ws.previous
                        else -> null
                    }
                    when (stateHolder.state.settings.weatherTapAction) {
                        WeatherTapAction.FORECAST_SHEET -> {
                            if (snap != null) ui.openDialog(LauncherDialog.WeatherForecast)
                            else ui.openDialog(LauncherDialog.WeatherConfig)
                        }
                        WeatherTapAction.WEATHER_APP -> {
                            LauncherSystemIntentHelper.openWeatherApp(
                                context = context,
                                configuredAppKey = stateHolder.state.settings.weatherTapAppKey,
                                allApps = ui.allApps,
                                onLaunchApp = launchOrPreviewApp,
                                onFallback = {
                                    if (snap != null) ui.openDialog(LauncherDialog.WeatherForecast)
                                    else LauncherSystemIntentHelper.openWeatherDetails(context, null, callbacks.onShowToast)
                                },
                                onShowToast = callbacks.onShowToast
                            )
                        }
                        WeatherTapAction.WEB_FORECAST -> {
                            LauncherSystemIntentHelper.openWeatherDetails(
                                context = context,
                                locationName = snap?.locationName,
                                onShowToast = callbacks.onShowToast,
                                latitude = snap?.latitude,
                                longitude = snap?.longitude
                            )
                        }
                        WeatherTapAction.REFRESH -> {
                            ui.weatherRefreshTick++
                            callbacks.onShowToast("Refreshing weather…")
                        }
                    }
                }
                LauncherCommand.RequestCalendarPermission -> callbacks.onRequestCalendarPermission()
                is LauncherCommand.OpenCalendarEvent -> LauncherSystemIntentHelper.openCalendarEvent(context, cmd.event, callbacks.onShowToast)
                LauncherCommand.OpenCalendarApp -> LauncherSystemIntentHelper.openCalendarApp(context, callbacks.onShowToast)

                LauncherCommand.RequestNotificationAccess -> LauncherSystemIntentHelper.openNotificationAccessSettings(context, callbacks.onShowToast)
                is LauncherCommand.OpenNotification -> callbacks.onOpenNotification(cmd.item)
                is LauncherCommand.TriggerNotificationAction -> callbacks.onTriggerNotificationAction(cmd.item, cmd.action)
                is LauncherCommand.SendDirectReply -> callbacks.onSendDirectReply(cmd.item, cmd.action, cmd.text, cmd.dismissAfter)
                is LauncherCommand.DismissNotification -> NotificationHub.dismiss(cmd.key)
                is LauncherCommand.CreateRuleFromNotification -> {
                    ui.openDialog(LauncherDialog.NotificationRuleEditor(RuleEditorSheetSeed(fromNotification = cmd.item)))
                }
                LauncherCommand.ClearAllClearableNotifications -> NotificationHub.clearAllClearable()
            }
        }
    }
    return launcherDispatch
}
