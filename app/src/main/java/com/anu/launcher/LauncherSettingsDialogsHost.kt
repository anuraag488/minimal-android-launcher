package com.anu.launcher

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anu.launcher.core.runQuietly
import com.anu.launcher.core.ui.BackupExportConfirmDialog
import com.anu.launcher.core.ui.ReorderPinnedDrawerItemsDialog
import com.anu.launcher.core.ui.ShortcutPickerDialog
import com.anu.launcher.data.AppLockSessionStore
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.NotificationHistoryStore
import com.anu.launcher.data.addOrUpdateNotificationRule
import com.anu.launcher.data.assignPinnedShortcutToGesture
import com.anu.launcher.data.deleteNotificationRule
import com.anu.launcher.data.hydrateShortcutIconAsync
import com.anu.launcher.data.setAppLocked
import com.anu.launcher.data.setPinnedDrawerItemOrder
import com.anu.launcher.data.setWeatherConfig
import com.anu.launcher.data.toggleNotificationRuleEnabled
import com.anu.launcher.data.togglePinAppInDrawer
import com.anu.launcher.data.togglePinContactInDrawer
import com.anu.launcher.data.togglePinShortcutInDrawer
import com.anu.launcher.feature.drawer.DrawerBarEditorDialog
import com.anu.launcher.feature.home.NotificationsWidgetSettingsDialog
import com.anu.launcher.feature.home.WeatherCalendarWidgetSettingsDialog
import com.anu.launcher.feature.notifications.NotificationHistoryDialog
import com.anu.launcher.feature.notifications.NotificationRuleEditorSheetDialog
import com.anu.launcher.feature.notifications.NotificationRulesSheetDialog
import com.anu.launcher.feature.notifications.RuleEditorSheetSeed
import com.anu.launcher.feature.settings.LauncherLogViewerDialog
import com.anu.launcher.feature.settings.ManageLockedAppsDialog
import com.anu.launcher.feature.weather.WeatherConfigDialog
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.CreateShortcutActivityItem
import com.anu.launcher.model.DrawerPinnedItemKeys
import com.anu.launcher.model.HomeGestureSlot
import com.anu.launcher.service.NotificationHub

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
        ManageLockedAppsDialog(
            allApps = allApps,
            lockedAppKeys = stateHolder.appLockSlice.lockedAppKeys,
            iconShape = iconStyle.iconShape,
            onToggleAppLocked = { app, nextLocked ->
                if (nextLocked) {
                    if (!AppLockSessionStore.isDeviceSecure(context)) {
                        onShowToast("Set up a device screen lock in Android Settings first")
                    } else {
                        stateHolder.setAppLocked(app.key, true)
                    }
                } else {
                    onAuthenticateUser(
                        "Unlock ${app.label}",
                        "Verify identity to remove app lock"
                    ) {
                        stateHolder.setAppLocked(app.key, false)
                    }
                }
            },
            onLockAllSessionsNow = {
                AppLockSessionStore.lockAllNow()
                onShowToast("All locked apps & hidden vault re-locked")
            },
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
        WeatherConfigDialog(
            currentProvider = launcherState.settings.weatherProvider,
            currentApiKey = launcherState.settings.weatherApiKey,
            currentOpenWeatherApiKey = launcherState.settings.openWeatherApiKey,
            currentManualLocation = launcherState.settings.weatherManualLocation,
            currentUseFahrenheit = launcherState.settings.weatherUseFahrenheit,
            currentUpdateIntervalMinutes = launcherState.settings.weatherUpdateIntervalMinutes,
            currentShowFeelsLike = launcherState.settings.weatherShowFeelsLike,
            currentShowHighLow = launcherState.settings.weatherShowHighLow,
            currentShowHumidity = launcherState.settings.weatherShowHumidity,
            currentShowPrecipitation = launcherState.settings.weatherShowPrecipitation,
            currentShowWind = launcherState.settings.weatherShowWind,
            currentShowSunrise = launcherState.settings.weatherShowSunrise,
            currentShowSunset = launcherState.settings.weatherShowSunset,
            currentIconStyle = launcherState.settings.weatherIconStyle,
            currentTapAction = launcherState.settings.weatherTapAction,
            currentTapAppKey = launcherState.settings.weatherTapAppKey,
            allApps = allApps,
            hasLocationPermission = hasLocationPermission,
            onDismiss = { dialogs.showWeatherConfig = false },
            onRequestLocationPermission = onRequestLocationPermission,
            onSave = { provider, googleKey, owmKey, location, fahrenheit, intervalMinutes, showFeelsLike, showHighLow, showHumidity, showPrecipitation, showWind, showSunrise, showSunset, iconStyleOption, tapAction, tapAppKey ->
                stateHolder.setWeatherConfig(
                    provider = provider,
                    apiKey = googleKey,
                    openWeatherApiKey = owmKey,
                    manualLocation = location,
                    useFahrenheit = fahrenheit,
                    updateIntervalMinutes = intervalMinutes,
                    showFeelsLike = showFeelsLike,
                    showHighLow = showHighLow,
                    showHumidity = showHumidity,
                    showPrecipitation = showPrecipitation,
                    showWind = showWind,
                    showSunrise = showSunrise,
                    showSunset = showSunset,
                    iconStyle = iconStyleOption,
                    tapAction = tapAction,
                    tapAppKey = tapAppKey
                )
                onShowToast("Weather settings saved")
            }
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
        NotificationRulesSheetDialog(
            rules = launcherState.notificationRules,
            onDismiss = { dialogs.showNotificationRules = false },
            onCreateRule = { dialogs.ruleEditorSeed = RuleEditorSheetSeed() },
            onEditRule = { rule -> dialogs.ruleEditorSeed = RuleEditorSheetSeed(existingRule = rule) },
            onToggleRule = { id, enabled -> stateHolder.toggleNotificationRuleEnabled(id, enabled) },
            onDeleteRule = { id ->
                stateHolder.deleteNotificationRule(id)
                onShowToast("Rule deleted")
            }
        )
    }

    dialogs.ruleEditorSeed?.let { seed ->
        val rawActiveNotifs by NotificationHub.notifications.collectAsStateWithLifecycle()
        val appLockSessionTick by AppLockSessionStore.sessionVersion.collectAsStateWithLifecycle()
        val liveRuleTestNotifs = remember(
            rawActiveNotifs,
            launcherState.settings.redactLockedAppNotifications,
            launcherState.settings.appLockTimeoutSeconds,
            launcherState.lockedAppKeys,
            appLockSessionTick
        ) {
            if (!launcherState.settings.redactLockedAppNotifications || launcherState.lockedAppKeys.isEmpty()) {
                rawActiveNotifs
            } else {
                rawActiveNotifs.map { item ->
                    if (launcherState.shouldRedactPackageNotification(item.packageName)) {
                        item.copy(
                            title = item.appName.ifBlank { "Locked app" },
                            text = "Content hidden — unlock app to view",
                            messages = emptyList(),
                            actions = emptyList()
                        )
                    } else {
                        item
                    }
                }
            }
        }
        NotificationRuleEditorSheetDialog(
            seed = seed,
            allApps = allApps,
            activeNotifications = liveRuleTestNotifs,
            onDismiss = { dialogs.ruleEditorSeed = null },
            onSave = { savedRule ->
                stateHolder.addOrUpdateNotificationRule(savedRule)
                dialogs.ruleEditorSeed = null
                onShowToast("Saved rule '${savedRule.name}'")
            }
        )
    }

    if (dialogs.showNotificationHistory) {
        LaunchedEffect(Unit) {
            NotificationHistoryStore.ensureLoadedAsync(appCtx)
        }
        val historyEntries by NotificationHistoryStore.entries.collectAsStateWithLifecycle()
        val appLockSessionTick by AppLockSessionStore.sessionVersion.collectAsStateWithLifecycle()
        val privacySafeHistory = remember(
            historyEntries,
            launcherState.settings.redactLockedAppNotifications,
            launcherState.settings.appLockTimeoutSeconds,
            launcherState.lockedAppKeys,
            appLockSessionTick
        ) {
            if (!launcherState.settings.redactLockedAppNotifications || launcherState.lockedAppKeys.isEmpty()) {
                historyEntries
            } else {
                historyEntries.map { entry ->
                    if (launcherState.shouldRedactPackageNotification(entry.packageName)) {
                        entry.copy(
                            title = entry.appName.ifBlank { "Locked app" },
                            text = "Content hidden — unlock app to view",
                            matchedRuleName = null,
                            matchedRuleActions = null
                        )
                    } else {
                        entry
                    }
                }
            }
        }
        NotificationHistoryDialog(
            entries = privacySafeHistory,
            historyEnabled = launcherState.settings.notificationHistoryEnabled,
            appIconByPackage = appIconByPackage,
            onDismiss = { dialogs.showNotificationHistory = false },
            onOpenAppPackage = { pkg ->
                val launchDirect = {
                    val launch = context.packageManager.getLaunchIntentForPackage(pkg)
                    if (launch != null) runQuietly { context.startActivity(launch) } else onShowToast("App not installed")
                }
                val live = stateHolder.state
                val lockedKey = live.lockedAppKeys.firstOrNull { it.startsWith("$pkg/") }
                val timeoutSec = live.settings.appLockTimeoutSeconds
                if (lockedKey != null && !AppLockSessionStore.isPackageUnlocked(pkg, timeoutSec)) {
                    val appLabel = allApps.firstOrNull { it.packageName == pkg }?.label ?: pkg
                    onAuthenticateUser(
                        "Unlock $appLabel",
                        "Verify identity to open $appLabel"
                    ) {
                        AppLockSessionStore.markAppUnlocked(
                            appKey = lockedKey,
                            packageName = pkg,
                            timeoutSeconds = stateHolder.state.settings.appLockTimeoutSeconds
                        )
                        launchDirect()
                    }
                } else {
                    launchDirect()
                }
            },
            onCreateRuleFromEntry = { entry ->
                dialogs.showNotificationHistory = false
                dialogs.ruleEditorSeed = RuleEditorSheetSeed(fromHistoryEntry = entry)
            },
            onDeleteEntry = { id -> NotificationHistoryStore.deleteEntry(appCtx, id) },
            onClearAll = {
                NotificationHistoryStore.clearAll(appCtx)
                onShowToast("Notification history cleared")
            },
            onCopiedToast = onShowToast
        )
    }

    if (dialogs.showReorderFavourites) {
        ReorderPinnedDrawerItemsDialog(
            orderedTokens = launcherState.orderedPinnedDrawerItemTokens(),
            appsByKey = appsByKey,
            appIconByPackage = appIconByPackage,
            pinnedShortcuts = launcherState.pinnedShortcuts,
            shortcutIcons = shortcutIcons,
            cachedContacts = launcherState.cachedContacts,
            cachedContactPhotos = cachedContactPhotos,
            iconShape = iconStyle.iconShape,
            onReorderTokens = { tokens -> stateHolder.setPinnedDrawerItemOrder(tokens) },
            onUnpinToken = { token ->
                val appKey = DrawerPinnedItemKeys.appKeyFrom(token)
                val scId = DrawerPinnedItemKeys.shortcutIdFrom(token)
                val lookupKey = DrawerPinnedItemKeys.contactLookupKeyFrom(token)
                when {
                    appKey != null -> stateHolder.togglePinAppInDrawer(appKey)
                    scId != null -> stateHolder.togglePinShortcutInDrawer(scId)
                    lookupKey != null -> stateHolder.togglePinContactInDrawer(lookupKey)
                }
            },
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
