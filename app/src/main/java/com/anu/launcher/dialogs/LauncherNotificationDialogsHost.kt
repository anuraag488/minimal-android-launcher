package com.anu.launcher.dialogs
import com.anu.launcher.core.runQuietly



import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.anu.launcher.feature.notifications.SnoozedNotificationsSheetDialog
import com.anu.launcher.data.NotificationSnoozeStore
import com.anu.launcher.feature.home.ItemsWidgetEditorDialog
import com.anu.launcher.feature.home.DockEditorDialog
import com.anu.launcher.feature.drawer.DrawerBarEditorDialog
import com.anu.launcher.data.addBuiltinWidgetToHome
import com.anu.launcher.data.updateBuiltinItemsWidgetConfig
import com.anu.launcher.model.BuiltinWidgetType
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.AppInfo
import com.anu.launcher.feature.notifications.LocalNotificationLiveFeed
import com.anu.launcher.core.LauncherLogger
import com.anu.launcher.data.NotificationHistoryEntry
import com.anu.launcher.data.NotificationHistoryStore
import com.anu.launcher.data.recordAppLaunch
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.service.PendingIntentCompat
import com.anu.launcher.system.LauncherSystemIntentHelper
import com.anu.launcher.feature.notifications.AllNotificationsSheetDialog
import com.anu.launcher.feature.notifications.AppNotificationsPreviewDialog

import com.anu.launcher.feature.settings.LauncherLogViewerDialog
import com.anu.launcher.feature.notifications.NotificationRowDisplayConfig
import com.anu.launcher.feature.notifications.NotificationUiRuntimeStore
import com.anu.launcher.feature.notifications.RuleEditorSheetSeed
import com.anu.launcher.feature.home.NotificationsWidgetSettingsDialog
import com.anu.launcher.feature.home.WeatherCalendarWidgetSettingsDialog
import androidx.compose.runtime.derivedStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anu.launcher.data.AppLockSessionStore
import com.anu.launcher.shell.LauncherActivityCallbacks
import com.anu.launcher.shell.LauncherCommand
import com.anu.launcher.shell.LauncherDialog
import com.anu.launcher.shell.LauncherUiState
import com.anu.launcher.shell.LocalLauncherDispatch
import com.anu.launcher.shell.redactedForLockedApp
import com.anu.launcher.shell.runWithAppUnlock
import com.anu.launcher.shell.runWithPackageUnlock
import com.anu.launcher.shell.shouldRedactPackageNotification
import com.anu.launcher.shell.snoozeNotificationWithRecord

@Composable
internal fun LauncherNotificationsAndRulesDialogsHost(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    hasNotificationAccess: Boolean,
    callbacks: LauncherActivityCallbacks
) {
    val hasOwnDialog by remember(ui) {
        derivedStateOf {
            ui.activeDialogs.any {
                it is LauncherDialog.AppNotifications ||
                    it is LauncherDialog.AllNotifications ||
                    it is LauncherDialog.NotificationHistory ||
                    it is LauncherDialog.LogViewer ||
                    it is LauncherDialog.NotificationRules ||
                    it is LauncherDialog.NotificationRuleEditor ||
                    it is LauncherDialog.SnoozedQueue
            }
        }
    }
    if (!hasOwnDialog) return
    val appNotifDialog = ui.findDialog<LauncherDialog.AppNotifications>()
    val allNotifsOpen = ui.hasDialog<LauncherDialog.AllNotifications>()
    val notifHistoryOpen = ui.hasDialog<LauncherDialog.NotificationHistory>()
    val logViewerOpen = ui.hasDialog<LauncherDialog.LogViewer>()
    val notifRulesOpen = ui.hasDialog<LauncherDialog.NotificationRules>()
    val ruleEditorDialog = ui.findDialog<LauncherDialog.NotificationRuleEditor>()
    val snoozedQueueOpen = ui.hasDialog<LauncherDialog.SnoozedQueue>()
    val needsLiveNotificationsForDialog = appNotifDialog != null || allNotifsOpen || ruleEditorDialog != null
    DisposableEffect(needsLiveNotificationsForDialog) {
        if (needsLiveNotificationsForDialog) {
            NotificationHub.acquireTemporaryConsumer()
        }
        onDispose {
            if (needsLiveNotificationsForDialog) {
                NotificationHub.releaseTemporaryConsumer()
            }
        }
    }
    val context = LocalContext.current
    val launcherState = stateHolder.state
    val notificationFeed = LocalNotificationLiveFeed.current
    val handleSnoozeNotification: (String, Int) -> Unit = { key, mins ->
        snoozeNotificationWithRecord(
            context = context,
            key = key,
            minutes = mins,
            targetNotification = notificationFeed.activeNotifications.firstOrNull { it.key == key },
            onShowToast = callbacks.onShowToast
        )
    }
    val openAppPackageRespectingLock: (pkg: String, showNotInstalledToast: Boolean) -> Unit = { pkg, showNotInstalledToast ->
        val app = appsByKey.values.firstOrNull { it.packageName == pkg && it.isPersonalProfile }
            ?: appsByKey.values.firstOrNull { it.packageName == pkg }
        if (app != null) {
            callbacks.onLaunchApp(app)
        } else {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                val label = runCatching {
                    val pm = context.packageManager
                    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                }.getOrDefault(pkg)
                stateHolder.runWithPackageUnlock(
                    packageName = pkg,
                    title = "Unlock $label",
                    subtitle = "Verify identity to open $label",
                    callbacks = callbacks
                ) {
                    runQuietly { context.startActivity(launchIntent) }
                }
            } else if (showNotInstalledToast) {
                callbacks.onShowToast("App not installed")
            }
        }
    }

    val notifRowConfig = remember(launcherState.settings) {
        NotificationRowDisplayConfig.fromSettings(launcherState.settings)
    }

    appNotifDialog?.app?.let { targetApp ->
        val visibleNotifications = notificationFeed.visibleNotifications
        val appNotifications = remember(visibleNotifications, targetApp.notificationBadgeKey) {
            visibleNotifications.filter { it.notificationBadgeKey == targetApp.notificationBadgeKey }
        }
        AppNotificationsPreviewDialog(
            app = targetApp,
            notifications = appNotifications,
            iconShape = launcherState.settings.iconShape,
            rowConfig = notifRowConfig,
            onDismiss = {
                NotificationUiRuntimeStore.markNotificationsSeen(appNotifications)
                ui.closeDialog<LauncherDialog.AppNotifications>()
            },
            onLaunchApp = {
                ui.closeDialog<LauncherDialog.AppNotifications>()
                ui.openFolderTarget = null
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                ui.drawerSearchQuery = ""
                callbacks.onLaunchApp(targetApp)
            },
            onOpenNotification = { notif ->
                ui.closeDialog<LauncherDialog.AppNotifications>()
                ui.openFolderTarget = null
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                callbacks.onOpenNotification(notif)
            },
            onSnoozeNotification = handleSnoozeNotification,
            onClearAllForApp = {
                appNotifications
                    .filter { it.isClearable && !it.isMedia && !it.isOngoing }
                    .forEach { NotificationHub.dismiss(it.key) }
            }
        )
    }

    if (allNotifsOpen) {
        val visibleNotifications = notificationFeed.visibleNotifications
        AllNotificationsSheetDialog(
            notifications = visibleNotifications,
            hasNotificationAccess = hasNotificationAccess,
            rowConfig = notifRowConfig,
            onDismiss = {
                NotificationUiRuntimeStore.markNotificationsSeen(visibleNotifications)
                ui.closeDialog<LauncherDialog.AllNotifications>()
            },
            onOpenNotification = { notif ->
                NotificationUiRuntimeStore.markNotificationsSeen(listOf(notif))
                ui.closeDialog<LauncherDialog.AllNotifications>()
                ui.openFolderTarget = null
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                callbacks.onOpenNotification(notif)
            },
            onSnoozeNotification = handleSnoozeNotification
        )
    }

    if (notifHistoryOpen) {
        SharedNotificationHistoryDialog(
            context = context,
            stateHolder = stateHolder,
            appIconByPackage = appIconByPackage,
            onOpenEntry = { entry: NotificationHistoryEntry ->
                val pkg = entry.packageName
                val serial = entry.userSerialNumber
                val matchingApp = appsByKey.values.firstOrNull { app ->
                    app.packageName == pkg &&
                        if (serial >= 0L) app.userSerialNumber == serial else app.isPersonalProfile
                } ?: appsByKey.values.firstOrNull { it.packageName == pkg }
                val executeOpen: () -> Unit = {
                    val pending = NotificationHistoryStore.resolveContentIntent(entry)
                    val sentDirect = if (pending != null) {
                        try {
                            PendingIntentCompat.send(pending, context)
                            true
                        } catch (err: Throwable) {
                            if (err is kotlin.coroutines.cancellation.CancellationException) throw err
                            LauncherLogger.d(
                                "NotificationHistory",
                                "History contentIntent expired/cancelled for $pkg; falling back to app launch (${err::class.simpleName})"
                            )
                            NotificationHistoryStore.removeContentIntent(entry.id)
                            false
                        }
                    } else {
                        false
                    }
                    if (!sentDirect) {
                        if (matchingApp != null) {
                            stateHolder.recordAppLaunch(matchingApp.key)
                            LauncherSystemIntentHelper.launchAppDirect(context, matchingApp, callbacks.onShowToast)
                        } else {
                            val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
                            if (launchIntent != null) {
                                runQuietly { context.startActivity(launchIntent) }
                            } else {
                                callbacks.onShowToast("App not installed")
                            }
                        }
                    }
                }
                if (matchingApp != null && stateHolder.state.isAppLocked(matchingApp.key)) {
                    stateHolder.runWithAppUnlock(
                        app = matchingApp,
                        subtitle = "Verify identity to open ${matchingApp.label}",
                        callbacks = callbacks,
                        onUnlocked = executeOpen
                    )
                } else {
                    val label = matchingApp?.label ?: entry.appName.ifBlank { pkg }
                    stateHolder.runWithPackageUnlock(
                        packageName = pkg,
                        title = "Unlock $label",
                        subtitle = "Verify identity to open $label",
                        callbacks = callbacks,
                        userSerialNumber = serial,
                        onUnlocked = executeOpen
                    )
                }
            },
            onCreateRuleFromEntry = { entry ->
                ui.closeDialog<LauncherDialog.NotificationHistory>()
                ui.openDialog(LauncherDialog.NotificationRuleEditor(RuleEditorSheetSeed(fromHistoryEntry = entry)))
            },
            onShowToast = callbacks.onShowToast,
            onDismiss = { ui.closeDialog<LauncherDialog.NotificationHistory>() }
        )
    }

    if (logViewerOpen) {
        LauncherLogViewerDialog(
            verboseLoggingEnabled = launcherState.settings.enableDebugLogging,
            onExportDebugLogs = callbacks.onExportDebugLogs,
            onShowToast = callbacks.onShowToast,
            onDismiss = { ui.closeDialog<LauncherDialog.LogViewer>() }
        )
    }

    if (notifRulesOpen) {
        SharedNotificationRulesDialog(
            stateHolder = stateHolder,
            onCreateRule = {
                ui.openDialog(LauncherDialog.NotificationRuleEditor(RuleEditorSheetSeed()))
            },
            onEditRule = { rule ->
                ui.openDialog(LauncherDialog.NotificationRuleEditor(RuleEditorSheetSeed(existingRule = rule)))
            },
            onShowToast = callbacks.onShowToast,
            onDismiss = { ui.closeDialog<LauncherDialog.NotificationRules>() }
        )
    }

    ruleEditorDialog?.seed?.let { seed ->
        SharedNotificationRuleEditorDialog(
            seed = seed,
            stateHolder = stateHolder,
            allApps = ui.allApps,
            activeNotifications = notificationFeed.visibleNotifications,
            onShowToast = callbacks.onShowToast,
            onDismiss = { ui.closeDialog<LauncherDialog.NotificationRuleEditor>() }
        )
    }

    if (snoozedQueueOpen) {
        LaunchedEffect(Unit) {
            NotificationSnoozeStore.ensureLoadedAsync(context.applicationContext)
        }
        val appLockSessionTick by AppLockSessionStore.sessionVersion.collectAsStateWithLifecycle()
        val rawSnoozed by NotificationSnoozeStore.entriesFlow.collectAsStateWithLifecycle()
        val privacySafeSnoozed = remember(
            rawSnoozed,
            launcherState.settings.redactLockedAppNotifications,
            launcherState.settings.appLockTimeoutSeconds,
            launcherState.lockedAppKeys,
            appLockSessionTick
        ) {
            if (!launcherState.settings.redactLockedAppNotifications || launcherState.lockedAppKeys.isEmpty()) {
                rawSnoozed
            } else {
                rawSnoozed.map { entry ->
                    if (launcherState.shouldRedactPackageNotification(entry.packageName)) {
                        entry.redactedForLockedApp()
                    } else {
                        entry
                    }
                }
            }
        }
        SnoozedNotificationsSheetDialog(
            entries = privacySafeSnoozed,
            appIconByPackage = appIconByPackage,
            onDismiss = { ui.closeDialog<LauncherDialog.SnoozedQueue>() },
            onRestoreNow = { entry ->
                val ok = NotificationHub.unsnoozeNow(entry.key)
                NotificationSnoozeStore.removeByKey(entry.key, context)
                callbacks.onShowToast(
                    if (ok) "Restoring '${entry.appName}' notification"
                    else "Removed from snoozed queue"
                )
            },
            onOpenAppPackage = { pkg -> openAppPackageRespectingLock(pkg, false) },
            onRemoveEntry = { key ->
                NotificationSnoozeStore.removeByKey(key, context)
            }
        )
    }
}

@Composable
internal fun LauncherWidgetEditorsDialogsHost(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    hasLockAccessibility: Boolean = false,
    callbacks: LauncherActivityCallbacks
) {
    val hasOwnDialog by remember(ui) {
        derivedStateOf {
            ui.activeDialogs.any {
                it is LauncherDialog.WeatherCalendarSectionSettings ||
                    it is LauncherDialog.NotificationsSectionSettings ||
                    it is LauncherDialog.ItemsWidgetEditor ||
                    it is LauncherDialog.DockEditor ||
                    it is LauncherDialog.DrawerBarEditor
            }
        }
    }
    if (!hasOwnDialog) return
    val wcSectionOpen = ui.hasDialog<LauncherDialog.WeatherCalendarSectionSettings>()
    val notifSectionOpen = ui.hasDialog<LauncherDialog.NotificationsSectionSettings>()
    val itemsEditorDialog = ui.findDialog<LauncherDialog.ItemsWidgetEditor>()
    val dockEditorOpen = ui.hasDialog<LauncherDialog.DockEditor>()
    val drawerBarEditorOpen = ui.hasDialog<LauncherDialog.DrawerBarEditor>()
    val dispatch = LocalLauncherDispatch.current
    val launcherState = stateHolder.state

    if (wcSectionOpen) {
        WeatherCalendarWidgetSettingsDialog(
            stateHolder = stateHolder,
            onDismiss = { ui.closeDialog<LauncherDialog.WeatherCalendarSectionSettings>() },
            onConfigureWeatherClick = { ui.openDialog(LauncherDialog.WeatherConfig) }
        )
    }

    if (notifSectionOpen) {
        NotificationsWidgetSettingsDialog(
            stateHolder = stateHolder,
            allApps = ui.allApps,
            onDismiss = { ui.closeDialog<LauncherDialog.NotificationsSectionSettings>() },
            onOpenNotificationHistory = { ui.openDialog(LauncherDialog.NotificationHistory) },
            onOpenNotificationRules = { ui.openDialog(LauncherDialog.NotificationRules) }
        )
    }

    itemsEditorDialog?.let { editorDlg ->
        ItemsWidgetEditorDialog(
            existing = editorDlg.existing,
            launcherState = stateHolder.stateWithUsage,
            allApps = ui.allApps,
            appsByKey = appsByKey,
            appIconByPackage = appIconByPackage,
            shortcutIcons = ui.shortcutIcons,
            cachedContactPhotos = ui.cachedContactPhotos,
            onDismiss = { ui.closeDialog<LauncherDialog.ItemsWidgetEditor>() },
            onSave = { saved ->
                if (editorDlg.editingItemId != null) {
                    stateHolder.updateBuiltinItemsWidgetConfig(editorDlg.editingItemId, saved)
                    callbacks.onShowToast("Updated '${saved.title}'")
                } else {
                    stateHolder.addBuiltinWidgetToHome(
                        type = BuiltinWidgetType.ITEMS,
                        pageIndex = editorDlg.pageIndex,
                        itemsConfig = saved
                    )
                    callbacks.onShowToast("Added '${saved.title}' to Page ${editorDlg.pageIndex + 1}")
                }
                ui.closeDialog<LauncherDialog.ItemsWidgetEditor>()
            }
        )
    }

    if (dockEditorOpen) {
        DockEditorDialog(
            stateHolder = stateHolder,
            allApps = ui.allApps,
            appsByKey = appsByKey,
            appIconByPackage = appIconByPackage,
            shortcutIcons = ui.shortcutIcons,
            cachedContactPhotos = ui.cachedContactPhotos,
            hasLockAccessibility = hasLockAccessibility,
            onOpenAccessibilitySettings = { dispatch(LauncherCommand.OpenAccessibilitySettings) },
            onShowToast = callbacks.onShowToast,
            onDismiss = { ui.closeDialog<LauncherDialog.DockEditor>() }
        )
    }

    if (drawerBarEditorOpen) {
        DrawerBarEditorDialog(
            stateHolder = stateHolder,
            hasLockAccessibility = hasLockAccessibility,
            onOpenAccessibilitySettings = { dispatch(LauncherCommand.OpenAccessibilitySettings) },
            onShowToast = callbacks.onShowToast,
            onDismiss = { ui.closeDialog<LauncherDialog.DrawerBarEditor>() }
        )
    }
}
