package com.anu.launcher.dialogs

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import com.anu.launcher.core.runQuietly
import com.anu.launcher.core.ui.BackupExportConfirmDialog
import com.anu.launcher.core.ui.ShortcutPickerDialog
import com.anu.launcher.data.AppLockSessionStore
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.assignPinnedShortcutToGesture
import com.anu.launcher.data.hydrateShortcutIconAsync
import com.anu.launcher.feature.drawer.DrawerBarEditorDialog
import com.anu.launcher.feature.home.NotificationsWidgetSettingsDialog
import com.anu.launcher.feature.home.WeatherCalendarWidgetSettingsDialog
import com.anu.launcher.feature.notifications.RuleEditorSheetSeed
import com.anu.launcher.feature.settings.LauncherLogViewerDialog
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.CreateShortcutActivityItem
import com.anu.launcher.model.HomeGestureSlot
import com.anu.launcher.core.LauncherLogger
import com.anu.launcher.data.NotificationHistoryEntry
import com.anu.launcher.data.NotificationHistoryStore
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.service.PendingIntentCompat
import com.anu.launcher.system.LauncherSystemIntentHelper
import com.anu.launcher.shell.syncPinnedShortcutsForPkg

@Stable
internal class SettingsDialogsState {
    var showBackupExportConfirm by mutableStateOf(false)
    var showManageLockedApps by mutableStateOf(false)
    var showLogViewer by mutableStateOf(false)
    var showNotificationRules by mutableStateOf(false)
    var ruleEditorSeed by mutableStateOf<RuleEditorSheetSeed?>(null)
    var showNotificationHistory by mutableStateOf(false)
    var showNotificationsSectionSettings by mutableStateOf(false)
    var showWeatherCalendarSectionSettings by mutableStateOf(false)
    var showWeatherConfig by mutableStateOf(false)
    var showDrawerBarEditor by mutableStateOf(false)
    var showReorderFavourites by mutableStateOf(false)
    var gestureShortcutPickerSlot by mutableStateOf<HomeGestureSlot?>(null)

    fun dismissAll() {
        showBackupExportConfirm = false
        showManageLockedApps = false
        showLogViewer = false
        showNotificationRules = false
        ruleEditorSeed = null
        showNotificationHistory = false
        showNotificationsSectionSettings = false
        showWeatherCalendarSectionSettings = false
        showWeatherConfig = false
        showDrawerBarEditor = false
        showReorderFavourites = false
        gestureShortcutPickerSlot = null
    }
}

@Composable
internal fun LauncherSettingsDialogsHost(
    context: Context,
    dialogs: SettingsDialogsState,
    stateHolder: LauncherStateHolder,
    allApps: List<AppInfo>,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    availableAppShortcuts: List<AvailableAppShortcutItem>,
    availableCreateShortcuts: List<CreateShortcutActivityItem>,
    isLoadingShortcuts: Boolean,
    hasLockAccessibility: Boolean,
    hasLocationPermission: Boolean,
    hasShortcutPermission: Boolean,
    onAuthenticateUser: (title: String, subtitle: String, onSuccess: () -> Unit) -> Unit,
    onRequestLocationPermission: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onStartBackupExport: (includeApiKeys: Boolean) -> Unit,
    onStartDebugLogExport: () -> Unit,
    onLaunchGestureCreateShortcut: (CreateShortcutActivityItem, HomeGestureSlot) -> Unit,
    onShowToast: (String) -> Unit
) {
    val launcherState = stateHolder.state
    val iconStyle = stateHolder.iconStyleSlice
    val appCtx = context.applicationContext

    if (dialogs.showManageLockedApps) {
        SharedManageLockedAppsDialog(
            context = context,
            stateHolder = stateHolder,
            allApps = allApps,
            onAuthenticateUser = onAuthenticateUser,
            onShowToast = onShowToast,
            onDismiss = { dialogs.showManageLockedApps = false }
        )
    }

    if (dialogs.showLogViewer) {
        LauncherLogViewerDialog(
            verboseLoggingEnabled = launcherState.settings.enableDebugLogging,
            onExportDebugLogs = onStartDebugLogExport,
            onShowToast = onShowToast,
            onDismiss = { dialogs.showLogViewer = false }
        )
    }

    if (dialogs.showNotificationsSectionSettings) {
        NotificationsWidgetSettingsDialog(
            stateHolder = stateHolder,
            allApps = allApps,
            onDismiss = { dialogs.showNotificationsSectionSettings = false },
            onOpenNotificationHistory = { dialogs.showNotificationHistory = true },
            onOpenNotificationRules = { dialogs.showNotificationRules = true }
        )
    }

    if (dialogs.showWeatherCalendarSectionSettings) {
        WeatherCalendarWidgetSettingsDialog(
            stateHolder = stateHolder,
            onDismiss = { dialogs.showWeatherCalendarSectionSettings = false },
            onConfigureWeatherClick = { dialogs.showWeatherConfig = true }
        )
    }

    if (dialogs.showWeatherConfig) {
        SharedWeatherConfigDialog(
            stateHolder = stateHolder,
            allApps = allApps,
            hasLocationPermission = hasLocationPermission,
            onRequestLocationPermission = onRequestLocationPermission,
            onSaved = { onShowToast("Weather settings saved") },
            onDismiss = { dialogs.showWeatherConfig = false }
        )
    }

    if (dialogs.showDrawerBarEditor) {
        DrawerBarEditorDialog(
            stateHolder = stateHolder,
            hasLockAccessibility = hasLockAccessibility,
            onOpenAccessibilitySettings = onOpenAccessibilitySettings,
            onShowToast = onShowToast,
            onDismiss = { dialogs.showDrawerBarEditor = false }
        )
    }

    if (dialogs.showNotificationRules) {
        SharedNotificationRulesDialog(
            stateHolder = stateHolder,
            onCreateRule = { dialogs.ruleEditorSeed = RuleEditorSheetSeed() },
            onEditRule = { rule -> dialogs.ruleEditorSeed = RuleEditorSheetSeed(existingRule = rule) },
            onShowToast = onShowToast,
            onDismiss = { dialogs.showNotificationRules = false }
        )
    }

    dialogs.ruleEditorSeed?.let { seed ->
        DisposableEffect(Unit) {
            NotificationHub.acquireTemporaryConsumer()
            onDispose {
                NotificationHub.releaseTemporaryConsumer()
            }
        }
        SharedNotificationRuleEditorDialog(
            seed = seed,
            stateHolder = stateHolder,
            allApps = allApps,
            onShowToast = onShowToast,
            onDismiss = { dialogs.ruleEditorSeed = null }
        )
    }

    if (dialogs.showNotificationHistory) {
        SharedNotificationHistoryDialog(
            context = context,
            stateHolder = stateHolder,
            appIconByPackage = appIconByPackage,
            onOpenEntry = { entry: NotificationHistoryEntry ->
                val pkg = entry.packageName
                val serial = entry.userSerialNumber
                val matchingApp = allApps.firstOrNull { app ->
                    app.packageName == pkg &&
                        if (serial >= 0L) app.userSerialNumber == serial else app.isPersonalProfile
                } ?: allApps.firstOrNull { it.packageName == pkg }
                val executeOpen = {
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
                            LauncherSystemIntentHelper.launchAppDirect(context, matchingApp, onShowToast)
                        } else {
                            val launch = context.packageManager.getLaunchIntentForPackage(pkg)
                            if (launch != null) runQuietly { context.startActivity(launch) } else onShowToast("App not installed")
                        }
                    }
                }
                val live = stateHolder.state
                val timeoutSec = live.settings.appLockTimeoutSeconds
                val lockedByProfile = live.isPackageLocked(pkg, serial)
                if (lockedByProfile && !AppLockSessionStore.isPackageUnlocked(pkg, timeoutSec, serial)) {
                    val appLabel = matchingApp?.label ?: entry.appName.ifBlank { pkg }
                    val lockedKey = matchingApp?.key?.takeIf { live.isAppLocked(it) }
                    onAuthenticateUser(
                        "Unlock $appLabel",
                        "Verify identity to open $appLabel"
                    ) {
                        val latestTimeout = stateHolder.state.settings.appLockTimeoutSeconds
                        if (lockedKey != null) {
                            AppLockSessionStore.markAppUnlocked(
                                appKey = lockedKey,
                                packageName = pkg,
                                timeoutSeconds = latestTimeout
                            )
                        } else {
                            AppLockSessionStore.markPackageUnlocked(
                                packageName = pkg,
                                timeoutSeconds = latestTimeout,
                                userSerialNumber = serial
                            )
                        }
                        executeOpen()
                    }
                } else {
                    executeOpen()
                }
            },
            onCreateRuleFromEntry = { entry ->
                dialogs.showNotificationHistory = false
                dialogs.ruleEditorSeed = RuleEditorSheetSeed(fromHistoryEntry = entry)
            },
            onShowToast = onShowToast,
            onDismiss = { dialogs.showNotificationHistory = false }
        )
    }

    if (dialogs.showReorderFavourites) {
        SharedReorderFavouritesDialog(
            stateHolder = stateHolder,
            appsByKey = appsByKey,
            appIconByPackage = appIconByPackage,
            shortcutIcons = shortcutIcons,
            cachedContactPhotos = cachedContactPhotos,
            onDismiss = { dialogs.showReorderFavourites = false }
        )
    }

    dialogs.gestureShortcutPickerSlot?.let { slot ->
        ShortcutPickerDialog(
            title = "Shortcut for ${slot.label}",
            appShortcuts = availableAppShortcuts,
            createActivities = availableCreateShortcuts,
            appIconsByPackage = appIconByPackage,
            hasShortcutPermission = hasShortcutPermission,
            isLoading = isLoadingShortcuts,
            onDismiss = { dialogs.gestureShortcutPickerSlot = null },
            onSelectAppShortcut = { item ->
                dialogs.gestureShortcutPickerSlot = null
                val pinned = AppRepository.buildPinnedShortcutFromShortcutInfo(context, item.shortcutInfo)
                stateHolder.assignPinnedShortcutToGesture(slot, pinned)
                stateHolder.hydrateShortcutIconAsync(context, item.shortcutInfo)
                syncPinnedShortcutsForPkg(context, stateHolder, pinned.packageName, pinned.userSerialNumber)
                onShowToast("Shortcut '${pinned.label}' set for ${slot.label}")
            },
            onSelectCreateActivity = { item ->
                dialogs.gestureShortcutPickerSlot = null
                onLaunchGestureCreateShortcut(item, slot)
            }
        )
    }

    if (dialogs.showBackupExportConfirm) {
        BackupExportConfirmDialog(
            hasSavedWeatherKey = launcherState.settings.hasAnyWeatherApiKey,
            onDismiss = { dialogs.showBackupExportConfirm = false },
            onExport = { withKeys -> onStartBackupExport(withKeys) }
        )
    }
}
