package com.anu.launcher.feature.settings
import com.anu.launcher.core.ui.SettingsGroupSubheader
import com.anu.launcher.shell.LauncherCommand
import com.anu.launcher.shell.LocalLauncherDispatch
import com.anu.launcher.core.ui.ActionMenuRow
import com.anu.launcher.core.ui.AppIconImage
import com.anu.launcher.core.ui.CollapsibleSettingsSection
import com.anu.launcher.core.ui.GestureActionPickerSection
import com.anu.launcher.core.ui.PinnedShortcutIcon
import com.anu.launcher.core.ui.SettingToggleRow
import com.anu.launcher.core.ui.SettingsChoiceChipRow
import com.anu.launcher.core.ui.SettingsSearchPickerDialog
import com.anu.launcher.core.ui.SettingsStatusBanner
import com.anu.launcher.core.ui.formatHomeGestureLabel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.resetGesturesToDefaults
import com.anu.launcher.data.setAppLockTimeoutSeconds
import com.anu.launcher.data.setDirectCallContacts
import com.anu.launcher.data.setHidePrivateSpaceInDrawer
import com.anu.launcher.data.setHomeGesture
import com.anu.launcher.data.setLockHiddenItemsVault
import com.anu.launcher.data.setRedactLockedAppNotifications
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AppSearchMatcher
import com.anu.launcher.model.HomeGestureAction
import com.anu.launcher.model.HomeGestureSlot
import com.anu.launcher.model.AppLockConfig
import com.anu.launcher.data.AppLockSessionStore
import com.anu.launcher.ui.theme.LocalLauncherPalette

private data class GestureSlotDescriptor(
    val slot: HomeGestureSlot,
    val title: String,
    val subtitle: String,
    val action: HomeGestureAction,
    val target: String
)

@Composable
internal fun GesturesSettingsSection(
    stateHolder: LauncherStateHolder,
    uiCallbacks: LauncherSettingsUiCallbacks,
    allApps: List<AppInfo> = emptyList(),
    appIconByPackage: Map<String, ImageBitmap?> = emptyMap(),
    shortcutIcons: Map<String, ImageBitmap?> = emptyMap(),
    hasLockAccessibility: Boolean,
    hasNotificationAccess: Boolean,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDismiss: () -> Unit
) {
    val launcherState = stateHolder.state
    val settings = launcherState.settings
    val palette = LocalLauncherPalette.current
    val dispatch = LocalLauncherDispatch.current
    val appsByKey = remember(allApps) { allApps.associateBy { it.key } }
    val launcherOnlyActions = remember {
        listOf(
            HomeGestureAction.LOCK_SCREEN,
            HomeGestureAction.OPEN_DRAWER,
            HomeGestureAction.OPEN_SEARCH,
            HomeGestureAction.OPEN_SETTINGS,
            HomeGestureAction.PULL_NOTIFICATIONS,
            HomeGestureAction.PULL_STATUS_BAR,
            HomeGestureAction.RECENTS,
            HomeGestureAction.NOTIFICATIONS,
            HomeGestureAction.LOCK_ALL_APPS
        )
    }
    var pickingAppForSlot by remember { mutableStateOf<HomeGestureSlot?>(null) }
    var pickingShortcutForSlot by remember { mutableStateOf<HomeGestureSlot?>(null) }

    val gestureSlots = listOf(
        GestureSlotDescriptor(
            slot = HomeGestureSlot.DOUBLE_TAP,
            title = "Double-tap empty area",
            subtitle = "Action when double-tapping empty wallpaper on any Home page",
            action = settings.doubleTapHomeAction,
            target = settings.doubleTapHomeTarget
        ),
        GestureSlotDescriptor(
            slot = HomeGestureSlot.SWIPE_UP,
            title = "Swipe up on Home",
            subtitle = "Action when swiping upward on the Home Screen",
            action = settings.swipeUpHomeAction,
            target = settings.swipeUpHomeTarget
        ),
        GestureSlotDescriptor(
            slot = HomeGestureSlot.SWIPE_DOWN,
            title = "Swipe down on Home",
            subtitle = "Action when swiping downward on the Home Screen",
            action = settings.swipeDownHomeAction,
            target = settings.swipeDownHomeTarget
        )
    )

    val usesAccessibilityGesture = gestureSlots.any { it.action.needsAccessibility }
    val usesNotificationGesture = gestureSlots.any { it.action.needsNotificationAccess }
    val isCustomGestures = settings.doubleTapHomeAction != HomeGestureAction.LOCK_SCREEN ||
        settings.doubleTapHomeTarget.isNotEmpty() ||
        settings.swipeUpHomeAction != HomeGestureAction.OPEN_SEARCH ||
        settings.swipeUpHomeTarget.isNotEmpty() ||
        settings.swipeDownHomeAction != HomeGestureAction.OPEN_SEARCH ||
        settings.swipeDownHomeTarget.isNotEmpty() ||
        !settings.drawerSwipeDownToClose

    fun onPickShortcutForSlot(slot: HomeGestureSlot) {
        if (launcherState.pinnedShortcuts.isEmpty()) {
            uiCallbacks.onPickGestureShortcut(slot)
        } else {
            pickingShortcutForSlot = slot
        }
    }

    CollapsibleSettingsSection(
        iconRes = R.drawable.ic_arrow_up,
        title = "Gestures",
        summary = summary,
        expanded = expanded,
        onToggle = onToggle
    ) {
        SettingsGroupSubheader("Home Screen Gestures", addTopDivider = false)
        gestureSlots.forEachIndexed { idx, spec ->
            if (idx > 0) Spacer(modifier = Modifier.height(10.dp))
            GestureActionPickerSection(
                title = spec.title,
                subtitle = spec.subtitle,
                selectedAction = spec.action,
                currentValueLabel = formatHomeGestureLabel(
                    spec.action,
                    spec.target,
                    appsByKey,
                    launcherState.pinnedShortcuts
                ),
                launcherActions = launcherOnlyActions,
                onSelectOff = { stateHolder.setHomeGesture(spec.slot, HomeGestureAction.NONE) },
                onPickApp = { pickingAppForSlot = spec.slot },
                onPickShortcut = { onPickShortcutForSlot(spec.slot) },
                onSelectLauncherAction = { stateHolder.setHomeGesture(spec.slot, it) }
            )
        }

        if (usesAccessibilityGesture) {
            Spacer(modifier = Modifier.height(8.dp))
            SettingsStatusBanner(
                iconRes = if (hasLockAccessibility) R.drawable.ic_check else R.drawable.ic_lock,
                text = if (hasLockAccessibility) {
                    "Accessibility service is enabled for Lock / Shade / Recents gestures"
                } else {
                    "Tap to enable Accessibility service (required for Lock, Shade & Recents)"
                },
                isWarning = !hasLockAccessibility,
                onClick = {
                    onDismiss()
                    uiCallbacks.onOpenAccessibilitySettings()
                }
            )
        }

        if (usesNotificationGesture && !hasNotificationAccess) {
            Spacer(modifier = Modifier.height(6.dp))
            SettingsStatusBanner(
                iconRes = R.drawable.ic_notifications,
                text = "Tap to enable Notification Access for the Notifications gesture",
                isWarning = true,
                onClick = {
                    onDismiss()
                    dispatch(LauncherCommand.RequestNotificationAccess)
                }
            )
        }

        SettingsGroupSubheader("Search Overlay Gesture")
        SettingToggleRow(
            title = "Swipe down to close Search",
            subtitle = "Pull down from the top of the search results to close Search",
            checked = settings.drawerSwipeDownToClose,
            onCheckedChange = { stateHolder.updateSettings { copy(drawerSwipeDownToClose = it) } }
        )

        if (isCustomGestures) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = {
                    stateHolder.resetGesturesToDefaults()
                    uiCallbacks.onShowToast("Gestures reset to defaults")
                }) {
                    Text("Reset gestures to defaults", color = palette.primary)
                }
            }
        }
    }

    pickingAppForSlot?.let { slot ->
        SettingsSearchPickerDialog(
            title = "App for ${slot.label}",
            searchPlaceholder = "Search apps…",
            items = allApps,
            keyOf = { it.key },
            filter = { list, query ->
                val q = query.trim()
                if (q.isEmpty()) list
                else list.mapNotNull { app ->
                    val rank = AppSearchMatcher.labelOrPackageMatchRank(app.label, app.packageName, q)
                    if (rank >= 0) rank to app else null
                }.sortedWith(compareBy<Pair<Int, AppInfo>> { it.first }.thenBy { it.second.label.lowercase() }).map { it.second }
            },
            itemIcon = { app -> AppIconImage(app = app, size = 32.dp, iconShape = settings.iconShape) },
            itemLabel = { it.label },
            onSelect = { app ->
                stateHolder.setHomeGesture(slot, HomeGestureAction.LAUNCH_APP, app.key)
                pickingAppForSlot = null
                uiCallbacks.onShowToast("${app.label} set for ${slot.label}")
            },
            onDismiss = { pickingAppForSlot = null }
        )
    }

    pickingShortcutForSlot?.let { slot ->
        val sortedShortcuts = remember(launcherState.pinnedShortcuts) {
            launcherState.pinnedShortcuts.values.sortedBy { it.label.lowercase() }
        }
        SettingsSearchPickerDialog(
            title = "Shortcut for ${slot.label}",
            searchPlaceholder = "Search saved shortcuts…",
            items = sortedShortcuts,
            keyOf = { it.id },
            filter = { list, query ->
                val q = query.trim()
                if (q.isEmpty()) list
                else list.filter { it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true) }
            },
            headerContent = {
                ActionMenuRow(
                    iconRes = R.drawable.ic_add,
                    label = "Pick or create new shortcut…",
                    tint = palette.primary
                ) {
                    pickingShortcutForSlot = null
                    uiCallbacks.onPickGestureShortcut(slot)
                }
            },
            itemIcon = { sc ->
                PinnedShortcutIcon(
                    shortcut = sc,
                    icon = shortcutIcons[sc.id],
                    parentAppIcon = appIconByPackage[sc.packageName],
                    size = 32.dp,
                    iconShape = settings.iconShape
                )
            },
            itemLabel = { it.label },
            onSelect = { sc ->
                stateHolder.setHomeGesture(slot, HomeGestureAction.LAUNCH_SHORTCUT, sc.id)
                pickingShortcutForSlot = null
                uiCallbacks.onShowToast("Shortcut '${sc.label}' set for ${slot.label}")
            },
            onDismiss = { pickingShortcutForSlot = null }
        )
    }
}

@Composable
internal fun SystemPermissionsSettingsSection(
    stateHolder: LauncherStateHolder,
    uiCallbacks: LauncherSettingsUiCallbacks,
    hasNotificationAccess: Boolean,
    hasLockAccessibility: Boolean,
    hasContactsPermission: Boolean,
    hasCallPhonePermission: Boolean = false,
    hasSavedCrashLog: Boolean,
    hasSavedErrorLog: Boolean,
    hasSavedDebugLog: Boolean = false,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDismiss: () -> Unit,
    onClearSavedLogs: () -> Unit,
    onRequestResetAllSettings: () -> Unit = {}
) {
    val settings = stateHolder.state.settings
    val palette = LocalLauncherPalette.current
    val dispatch = LocalLauncherDispatch.current

    CollapsibleSettingsSection(
        iconRes = R.drawable.ic_settings,
        title = "Permissions, Backup & System",
        summary = summary,
        expanded = expanded,
        onToggle = onToggle
    ) {
        SettingsGroupSubheader("Permissions", addTopDivider = false)
        ActionMenuRow(
            iconRes = R.drawable.ic_notifications,
            label = if (hasNotificationAccess) "Notification access (Enabled)" else "Notification access (Tap to enable)"
        ) {
            onDismiss()
            dispatch(LauncherCommand.RequestNotificationAccess)
        }

        ActionMenuRow(
            iconRes = R.drawable.ic_lock,
            label = if (hasLockAccessibility) "Lock screen accessibility (Enabled)" else "Lock screen accessibility (Tap to enable)"
        ) {
            onDismiss()
            uiCallbacks.onOpenAccessibilitySettings()
        }

        ActionMenuRow(
            iconRes = R.drawable.ic_person,
            label = if (hasContactsPermission) "Contacts search access (Enabled)" else "Contacts search access (Tap to enable)"
        ) {
            onDismiss()
            uiCallbacks.onRequestContactsPermission()
        }

        Spacer(modifier = Modifier.height(6.dp))
        SettingToggleRow(
            title = "Direct dial contacts",
            subtitle = when {
                settings.directCallContacts && hasCallPhonePermission ->
                    "Call actions place the call immediately without opening the dialer keypad"
                settings.directCallContacts ->
                    "Phone permission not granted — falls back to dialer keypad (toggle off & on to grant)"
                else ->
                    "Off — Call actions open the phone dialer keypad first"
            },
            checked = settings.directCallContacts && hasCallPhonePermission,
            onCheckedChange = { enabled ->
                if (enabled) {
                    if (hasCallPhonePermission) {
                        stateHolder.setDirectCallContacts(true)
                    } else {
                        onDismiss()
                        uiCallbacks.onRequestCallPhonePermission()
                    }
                } else {
                    stateHolder.setDirectCallContacts(false)
                }
            }
        )

        SettingsGroupSubheader("Privacy & App Lock")
        val lockContext = LocalContext.current
        val lockedAppsCount = stateHolder.state.lockedAppKeys.size
        ActionMenuRow(
            iconRes = R.drawable.ic_lock,
            label = if (lockedAppsCount > 0) "Locked apps ($lockedAppsCount)" else "Locked apps (None)",
            tint = if (lockedAppsCount > 0) palette.primary else palette.textPrimary
        ) {
            dispatch(LauncherCommand.OpenManageLockedApps)
        }

        Spacer(modifier = Modifier.height(4.dp))
        SettingToggleRow(
            title = "Lock Hidden Items vault",
            subtitle = "Require biometric or device PIN before opening the Hidden filter in App Drawer",
            checked = settings.lockHiddenItemsVault,
            onCheckedChange = { enabled ->
                if (enabled) {
                    if (!AppLockSessionStore.isDeviceSecure(lockContext)) {
                        uiCallbacks.onShowToast("Set up a device screen lock in Android Settings first")
                    } else {
                        stateHolder.setLockHiddenItemsVault(true)
                        uiCallbacks.onShowToast("Hidden Items vault locked")
                    }
                } else {
                    uiCallbacks.onAuthenticateUser(
                        "Unlock Hidden Vault",
                        "Verify identity to turn off Hidden Vault lock"
                    ) {
                        stateHolder.setLockHiddenItemsVault(false)
                        uiCallbacks.onShowToast("Hidden Items vault lock disabled")
                    }
                }
            }
        )

        if (lockedAppsCount > 0 || settings.lockHiddenItemsVault) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Re-lock grace period (${AppLockConfig.formatTimeoutLabel(settings.appLockTimeoutSeconds)})",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = palette.textSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            SettingsChoiceChipRow(
                options = AppLockConfig.TIMEOUT_OPTIONS,
                selected = AppLockConfig.TIMEOUT_OPTIONS.firstOrNull { it.first == settings.appLockTimeoutSeconds }
                    ?: AppLockConfig.TIMEOUT_OPTIONS.first(),
                labelOf = { it.second },
                onSelect = { (sec, _) ->
                    if (sec != settings.appLockTimeoutSeconds) {
                        uiCallbacks.onAuthenticateUser(
                            "Change App Lock timeout",
                            "Verify identity to change re-lock grace period"
                        ) {
                            stateHolder.setAppLockTimeoutSeconds(sec)
                        }
                    }
                },
                cornerRadiusDp = 10,
                compact = true
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        SettingToggleRow(
            title = "Hide locked app notification content",
            subtitle = "Redact notification text, images & quick actions for locked apps until unlocked",
            checked = settings.redactLockedAppNotifications,
            onCheckedChange = { enabled ->
                if (!enabled && lockedAppsCount > 0) {
                    uiCallbacks.onAuthenticateUser(
                        "Show locked notifications",
                        "Verify identity to show notification content for locked apps"
                    ) {
                        stateHolder.setRedactLockedAppNotifications(false)
                    }
                } else {
                    stateHolder.setRedactLockedAppNotifications(enabled)
                }
            }
        )

        Spacer(modifier = Modifier.height(6.dp))
        SettingToggleRow(
            title = "Hide Private Space in App Drawer",
            subtitle = "Hide the Private Space container from browsing (search 'private space' in App Drawer anytime to access it)",
            checked = settings.hidePrivateSpaceInDrawer,
            onCheckedChange = { stateHolder.setHidePrivateSpaceInDrawer(it) }
        )

        SettingsGroupSubheader("Backup & Diagnostics")
        ActionMenuRow(
            iconRes = R.drawable.ic_backup,
            label = stringResource(R.string.backup_layout)
        ) {
            onDismiss()
            dispatch(LauncherCommand.RequestBackupLayout)
        }

        ActionMenuRow(
            iconRes = R.drawable.ic_restore,
            label = stringResource(R.string.restore_layout)
        ) {
            onDismiss()
            dispatch(LauncherCommand.RequestRestoreLayout)
        }

        Spacer(modifier = Modifier.height(6.dp))
        SettingToggleRow(
            title = "Enable verbose debug logging",
            subtitle = "Persist debug & info events in a rolling log file across restarts and Android Logcat (warnings, errors & crashes are always saved)",
            checked = settings.enableDebugLogging,
            onCheckedChange = { stateHolder.setEnableDebugLogging(it) }
        )
        Spacer(modifier = Modifier.height(4.dp))

        val logBadgeSuffix = when {
            hasSavedCrashLog && hasSavedErrorLog -> " (crash & errors captured)"
            hasSavedCrashLog -> " (crash log captured)"
            hasSavedErrorLog -> " (errors captured)"
            hasSavedDebugLog -> " (debug logs saved)"
            else -> ""
        }

        ActionMenuRow(
            iconRes = R.drawable.ic_info,
            label = "View logs$logBadgeSuffix",
            tint = if (hasSavedCrashLog) palette.warning else palette.primary
        ) {
            onDismiss()
            dispatch(LauncherCommand.OpenLogViewer)
        }

        ActionMenuRow(
            iconRes = R.drawable.ic_info,
            label = "Export debug logs$logBadgeSuffix",
            tint = if (hasSavedCrashLog) palette.warning else palette.textPrimary
        ) {
            onDismiss()
            uiCallbacks.onExportDebugLogs()
        }

        ActionMenuRow(
            iconRes = R.drawable.ic_info,
            label = "Export error logs only$logBadgeSuffix",
            tint = if (hasSavedCrashLog || hasSavedErrorLog) palette.warning else palette.textPrimary
        ) {
            onDismiss()
            uiCallbacks.onExportErrorLogs()
        }

        if (hasSavedCrashLog || hasSavedErrorLog || hasSavedDebugLog) {
            val clearLabel = when {
                hasSavedCrashLog && (hasSavedErrorLog || hasSavedDebugLog) -> "Clear saved crash & launcher logs"
                hasSavedCrashLog -> "Clear saved crash log"
                hasSavedErrorLog -> "Clear saved error logs"
                else -> "Clear saved debug logs"
            }
            ActionMenuRow(
                iconRes = R.drawable.ic_delete,
                label = clearLabel,
                tint = palette.danger
            ) {
                onClearSavedLogs()
            }
        }

        ActionMenuRow(
            iconRes = R.drawable.ic_refresh,
            label = "Reset all settings to defaults",
            tint = palette.danger
        ) {
            onRequestResetAllSettings()
        }

        SettingsGroupSubheader("System")
        ActionMenuRow(
            iconRes = R.drawable.ic_home,
            label = "Default Home app settings"
        ) {
            onDismiss()
            uiCallbacks.onOpenDefaultHomeSettings()
        }

        ActionMenuRow(
            iconRes = R.drawable.ic_refresh,
            label = "Restart launcher"
        ) {
            onDismiss()
            uiCallbacks.onRestartLauncher()
        }
    }
}
