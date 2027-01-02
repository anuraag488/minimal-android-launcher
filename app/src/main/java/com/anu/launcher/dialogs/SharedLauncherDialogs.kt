package com.anu.launcher.dialogs

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anu.launcher.data.AppLockSessionStore
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.NotificationHistoryEntry
import com.anu.launcher.data.NotificationHistoryStore
import com.anu.launcher.data.addOrUpdateNotificationRule
import com.anu.launcher.data.deleteNotificationRule
import com.anu.launcher.data.setAppLocked
import com.anu.launcher.data.setPinnedDrawerItemOrder
import com.anu.launcher.data.setWeatherConfig
import com.anu.launcher.data.toggleNotificationRuleEnabled
import com.anu.launcher.data.togglePinAppInDrawer
import com.anu.launcher.data.togglePinContactInDrawer
import com.anu.launcher.data.togglePinShortcutInDrawer
import com.anu.launcher.core.ui.ReorderPinnedDrawerItemsDialog
import com.anu.launcher.feature.notifications.NotificationHistoryDialog
import com.anu.launcher.feature.notifications.NotificationRuleEditorSheetDialog
import com.anu.launcher.feature.notifications.NotificationRulesSheetDialog
import com.anu.launcher.feature.notifications.RuleEditorSheetSeed
import com.anu.launcher.feature.settings.ManageLockedAppsDialog
import com.anu.launcher.feature.weather.WeatherConfigDialog
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.DrawerPinnedItemKeys
import com.anu.launcher.model.NotificationRule
import com.anu.launcher.model.weatherConfigSettings
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.shell.redactedForLockedApp
import com.anu.launcher.shell.shouldRedactPackageNotification

/**
 * Shared dialog wrappers used by both Home ([LauncherDialogsHost] / [LauncherNotificationDialogsHost])
 * and Settings ([LauncherSettingsDialogsHost]) so dialog state wiring stays in one place.
 */

@Composable
internal fun SharedManageLockedAppsDialog(
    context: Context,
    stateHolder: LauncherStateHolder,
    allApps: List<AppInfo>,
    onAuthenticateUser: (title: String, subtitle: String, onSuccess: () -> Unit) -> Unit,
    onShowToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val appLockSlice = stateHolder.appLockSlice
    val iconShape = stateHolder.iconStyleSlice.iconShape
    ManageLockedAppsDialog(
        allApps = allApps,
        lockedAppKeys = appLockSlice.lockedAppKeys,
        iconShape = iconShape,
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
        onDismiss = onDismiss
    )
}

@Composable
internal fun SharedWeatherConfigDialog(
    stateHolder: LauncherStateHolder,
    allApps: List<AppInfo>,
    hasLocationPermission: Boolean,
    onRequestLocationPermission: () -> Unit,
    onSaved: () -> Unit,
    onDismiss: () -> Unit
) {
    WeatherConfigDialog(
        currentConfig = stateHolder.state.settings.weatherConfigSettings,
        allApps = allApps,
        hasLocationPermission = hasLocationPermission,
        onDismiss = onDismiss,
        onRequestLocationPermission = onRequestLocationPermission,
        onSave = { updated ->
            stateHolder.setWeatherConfig(updated)
            onSaved()
        }
    )
}

@Composable
internal fun SharedReorderFavouritesDialog(
    stateHolder: LauncherStateHolder,
    appsByKey: Map<String, AppInfo>,
    appIconByPackage: Map<String, ImageBitmap?>,
    shortcutIcons: Map<String, ImageBitmap?>,
    cachedContactPhotos: Map<String, ImageBitmap?>,
    onDismiss: () -> Unit
) {
    val launcherState = stateHolder.state
    ReorderPinnedDrawerItemsDialog(
        orderedTokens = launcherState.orderedPinnedDrawerItemTokens(),
        appsByKey = appsByKey,
        appIconByPackage = appIconByPackage,
        pinnedShortcuts = launcherState.pinnedShortcuts,
        shortcutIcons = shortcutIcons,
        cachedContacts = launcherState.cachedContacts,
        cachedContactPhotos = cachedContactPhotos,
        iconShape = stateHolder.iconStyleSlice.iconShape,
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
        onDismiss = onDismiss
    )
}

@Composable
internal fun SharedNotificationRulesDialog(
    stateHolder: LauncherStateHolder,
    onCreateRule: () -> Unit,
    onEditRule: (NotificationRule) -> Unit,
    onShowToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    NotificationRulesSheetDialog(
        rules = stateHolder.state.notificationRules,
        onDismiss = onDismiss,
        onCreateRule = onCreateRule,
        onEditRule = onEditRule,
        onToggleRule = { ruleId, enabled -> stateHolder.toggleNotificationRuleEnabled(ruleId, enabled) },
        onDeleteRule = { ruleId ->
            stateHolder.deleteNotificationRule(ruleId)
            onShowToast("Rule deleted")
        }
    )
}

@Composable
internal fun SharedNotificationRuleEditorDialog(
    seed: RuleEditorSheetSeed,
    stateHolder: LauncherStateHolder,
    allApps: List<AppInfo>,
    activeNotifications: List<ActiveNotificationItem>? = null,
    onShowToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val resolvedNotifications = if (activeNotifications != null) {
        activeNotifications
    } else {
        val launcherState = stateHolder.state
        val rawActiveNotifs by NotificationHub.notifications.collectAsStateWithLifecycle()
        val appLockSessionTick by AppLockSessionStore.sessionVersion.collectAsStateWithLifecycle()
        remember(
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
                    if (launcherState.shouldRedactPackageNotification(item.packageName, item.userSerialNumber)) {
                        item.redactedForLockedApp("Content hidden — unlock app to view")
                    } else {
                        item
                    }
                }
            }
        }
    }
    NotificationRuleEditorSheetDialog(
        seed = seed,
        allApps = allApps,
        activeNotifications = resolvedNotifications,
        onDismiss = onDismiss,
        onSave = { savedRule ->
            stateHolder.addOrUpdateNotificationRule(savedRule)
            onDismiss()
            onShowToast("Saved rule '${savedRule.name}'")
        }
    )
}

@Composable
internal fun SharedNotificationHistoryDialog(
    context: Context,
    stateHolder: LauncherStateHolder,
    appIconByPackage: Map<String, ImageBitmap?>,
    onOpenEntry: (NotificationHistoryEntry) -> Unit,
    onCreateRuleFromEntry: (NotificationHistoryEntry) -> Unit,
    onShowToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val appCtx = remember(context) { context.applicationContext }
    val launcherState = stateHolder.state
    LaunchedEffect(appCtx) {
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
                if (launcherState.shouldRedactPackageNotification(entry.packageName, entry.userSerialNumber)) {
                    entry.redactedForLockedApp()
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
        onDismiss = onDismiss,
        onOpenEntry = onOpenEntry,
        onCreateRuleFromEntry = onCreateRuleFromEntry,
        onDeleteEntry = { entryId -> NotificationHistoryStore.deleteEntry(appCtx, entryId) },
        onClearAll = {
            NotificationHistoryStore.clearAll(appCtx)
            onShowToast("Notification history cleared")
        },
        onCopiedToast = onShowToast
    )
}
