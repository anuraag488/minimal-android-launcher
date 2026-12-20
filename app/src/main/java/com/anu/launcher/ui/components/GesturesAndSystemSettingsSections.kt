package com.anu.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.HomeGestureAction
import com.anu.launcher.ui.theme.LocalLauncherPalette
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AppSearchMatcher
import com.anu.launcher.model.HomeGestureSlot
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.data.resetGesturesToDefaults
import com.anu.launcher.data.setHomeGesture
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.data.setDirectCallContacts
import androidx.compose.ui.platform.LocalContext
import com.anu.launcher.data.setAppLockTimeoutSeconds
import com.anu.launcher.data.setLockHiddenItemsVault
import com.anu.launcher.service.AppLockConfig
import com.anu.launcher.service.AppLockSessionStore
import com.anu.launcher.data.setHidePrivateSpaceInDrawer
import com.anu.launcher.data.setRedactLockedAppNotifications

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

    val usesAccessibilityGesture = settings.doubleTapHomeAction.needsAccessibility ||
        settings.swipeUpHomeAction.needsAccessibility ||
        settings.swipeDownHomeAction.needsAccessibility
    val usesNotificationGesture = settings.doubleTapHomeAction.needsNotificationAccess ||
        settings.swipeUpHomeAction.needsNotificationAccess ||
        settings.swipeDownHomeAction.needsNotificationAccess
    val isCustomGestures = settings.doubleTapHomeAction != HomeGestureAction.LOCK_SCREEN ||
        settings.doubleTapHomeTarget.isNotEmpty() ||
        settings.swipeUpHomeAction != HomeGestureAction.OPEN_DRAWER ||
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
        GestureActionPickerSection(
            title = "Double-tap empty area",
            subtitle = "Action when double-tapping empty wallpaper on any Home page",
            selectedAction = settings.doubleTapHomeAction,
            currentValueLabel = formatHomeGestureLabel(
                settings.doubleTapHomeAction,
                settings.doubleTapHomeTarget,
                appsByKey,
                launcherState.pinnedShortcuts
            ),
            launcherActions = launcherOnlyActions,
            onSelectOff = { stateHolder.setHomeGesture(HomeGestureSlot.DOUBLE_TAP, HomeGestureAction.NONE) },
            onPickApp = { pickingAppForSlot = HomeGestureSlot.DOUBLE_TAP },
            onPickShortcut = { onPickShortcutForSlot(HomeGestureSlot.DOUBLE_TAP) },
            onSelectLauncherAction = { stateHolder.setHomeGesture(HomeGestureSlot.DOUBLE_TAP, it) }
        )

        Spacer(modifier = Modifier.height(10.dp))

        GestureActionPickerSection(
            title = "Swipe up on Home",
            subtitle = "Action when swiping upward on the Home Screen",
            selectedAction = settings.swipeUpHomeAction,
            currentValueLabel = formatHomeGestureLabel(
                settings.swipeUpHomeAction,
                settings.swipeUpHomeTarget,
                appsByKey,
                launcherState.pinnedShortcuts
            ),
            launcherActions = launcherOnlyActions,
            onSelectOff = { stateHolder.setHomeGesture(HomeGestureSlot.SWIPE_UP, HomeGestureAction.NONE) },
            onPickApp = { pickingAppForSlot = HomeGestureSlot.SWIPE_UP },
            onPickShortcut = { onPickShortcutForSlot(HomeGestureSlot.SWIPE_UP) },
            onSelectLauncherAction = { stateHolder.setHomeGesture(HomeGestureSlot.SWIPE_UP, it) }
        )

        Spacer(modifier = Modifier.height(10.dp))

        GestureActionPickerSection(
            title = "Swipe down on Home",
            subtitle = "Action when swiping downward on the Home Screen",
            selectedAction = settings.swipeDownHomeAction,
            currentValueLabel = formatHomeGestureLabel(
                settings.swipeDownHomeAction,
                settings.swipeDownHomeTarget,
                appsByKey,
                launcherState.pinnedShortcuts
            ),
            launcherActions = launcherOnlyActions,
            onSelectOff = { stateHolder.setHomeGesture(HomeGestureSlot.SWIPE_DOWN, HomeGestureAction.NONE) },
            onPickApp = { pickingAppForSlot = HomeGestureSlot.SWIPE_DOWN },
            onPickShortcut = { onPickShortcutForSlot(HomeGestureSlot.SWIPE_DOWN) },
            onSelectLauncherAction = { stateHolder.setHomeGesture(HomeGestureSlot.SWIPE_DOWN, it) }
        )

        if (usesAccessibilityGesture) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (hasLockAccessibility) palette.cardSurfaceElevated else palette.warningContainer)
                    .border(
                        width = 0.75.dp,
                        color = if (hasLockAccessibility) palette.borderSubtle else palette.warning.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .clickable {
                        onDismiss()
                        uiCallbacks.onOpenAccessibilitySettings()
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(if (hasLockAccessibility) R.drawable.ic_check else R.drawable.ic_lock),
                    contentDescription = null,
                    tint = if (hasLockAccessibility) palette.secondary else palette.onWarningContainer,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (hasLockAccessibility) {
                        "Accessibility service is enabled for Lock / Shade / Recents gestures"
                    } else {
                        "Tap to enable Accessibility service (required for Lock, Shade & Recents)"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hasLockAccessibility) palette.textSecondary else palette.onWarningContainer,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (usesNotificationGesture && !hasNotificationAccess) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.warningContainer)
                    .border(0.75.dp, palette.warning.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    .clickable {
                        onDismiss()
                        uiCallbacks.onOpenNotificationAccessSettings()
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_notifications),
                    contentDescription = null,
                    tint = palette.onWarningContainer,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Tap to enable Notification Access for the Notifications gesture",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.onWarningContainer,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        SettingsGroupSubheader("App Drawer Gesture")
        SettingToggleRow(
            title = "Swipe down to close App Drawer",
            subtitle = "Pull down from the top handle or top of the app grid to close the App Drawer",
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
        GestureAppPickerDialog(
            title = "App for ${slot.label}",
            allApps = allApps,
            iconShape = settings.iconShape,
            onDismiss = { pickingAppForSlot = null },
            onSelectApp = { app ->
                stateHolder.setHomeGesture(slot, HomeGestureAction.LAUNCH_APP, app.key)
                pickingAppForSlot = null
                uiCallbacks.onShowToast("${app.label} set for ${slot.label}")
            }
        )
    }

    pickingShortcutForSlot?.let { slot ->
        GestureSavedShortcutPickerDialog(
            title = "Shortcut for ${slot.label}",
            shortcuts = launcherState.pinnedShortcuts.values.sortedBy { it.label.lowercase() },
            shortcutIcons = shortcutIcons,
            appIconByPackage = appIconByPackage,
            iconShape = settings.iconShape,
            onBrowseAllShortcuts = {
                pickingShortcutForSlot = null
                uiCallbacks.onPickGestureShortcut(slot)
            },
            onDismiss = { pickingShortcutForSlot = null },
            onSelectShortcut = { sc ->
                stateHolder.setHomeGesture(slot, HomeGestureAction.LAUNCH_SHORTCUT, sc.id)
                pickingShortcutForSlot = null
                uiCallbacks.onShowToast("Shortcut '${sc.label}' set for ${slot.label}")
            }
        )
    }
}

@Composable
private fun GestureAppPickerDialog(
    title: String,
    allApps: List<AppInfo>,
    iconShape: IconShapeOption,
    onDismiss: () -> Unit,
    onSelectApp: (AppInfo) -> Unit
) {
    val palette = LocalLauncherPalette.current
    var query by remember { mutableStateOf("") }
    val filteredApps = remember(allApps, query) {
        val q = query.trim()
        if (q.isEmpty()) {
            allApps
        } else {
            allApps
                .mapNotNull { app ->
                    val rank = AppSearchMatcher.labelOrPackageMatchRank(app.label, app.packageName, q)
                    if (rank >= 0) rank to app else null
                }
                .sortedWith(compareBy<Pair<Int, AppInfo>> { it.first }.thenBy { it.second.label.lowercase() })
                .map { it.second }
        }
    }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.cancel),
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search apps…") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(filteredApps, key = { it.key }) { app ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectApp(app) }
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIconImage(app = app, size = 32.dp, iconShape = iconShape)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GestureSavedShortcutPickerDialog(
    title: String,
    shortcuts: List<PinnedShortcut>,
    shortcutIcons: Map<String, ImageBitmap?>,
    appIconByPackage: Map<String, ImageBitmap?>,
    iconShape: IconShapeOption,
    onBrowseAllShortcuts: () -> Unit,
    onDismiss: () -> Unit,
    onSelectShortcut: (PinnedShortcut) -> Unit
) {
    val palette = LocalLauncherPalette.current
    var query by remember { mutableStateOf("") }
    val filtered = remember(shortcuts, query) {
        val q = query.trim()
        if (q.isEmpty()) shortcuts
        else shortcuts.filter {
            it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true)
        }
    }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.cancel),
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            ActionMenuRow(
                iconRes = R.drawable.ic_add,
                label = "Pick or create new shortcut…",
                tint = palette.primary,
                onClick = onBrowseAllShortcuts
            )
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search saved shortcuts…") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(filtered, key = { it.id }) { sc ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectShortcut(sc) }
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PinnedShortcutIcon(
                            shortcut = sc,
                            icon = shortcutIcons[sc.id],
                            parentAppIcon = appIconByPackage[sc.packageName],
                            size = 32.dp,
                            iconShape = iconShape
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = sc.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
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
            label = if (hasNotificationAccess) {
                "Notification access (Enabled)"
            } else {
                "Notification access (Tap to enable)"
            }
        ) {
            onDismiss()
            uiCallbacks.onOpenNotificationAccessSettings()
        }

        ActionMenuRow(
            iconRes = R.drawable.ic_lock,
            label = if (hasLockAccessibility) {
                "Lock screen accessibility (Enabled)"
            } else {
                "Lock screen accessibility (Tap to enable)"
            }
        ) {
            onDismiss()
            uiCallbacks.onOpenAccessibilitySettings()
        }

        ActionMenuRow(
            iconRes = R.drawable.ic_person,
            label = if (hasContactsPermission) {
                "Contacts search access (Enabled)"
            } else {
                "Contacts search access (Tap to enable)"
            }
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
            uiCallbacks.onOpenManageLockedApps()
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AppLockConfig.TIMEOUT_OPTIONS.forEach { (sec, label) ->
                    val selected = settings.appLockTimeoutSeconds == sec
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) palette.primaryContainer else palette.cardSurfaceSubtle)
                            .border(
                                width = if (selected) 1.25.dp else 0.75.dp,
                                color = if (selected) palette.primary else palette.borderSubtle,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { stateHolder.setAppLockTimeoutSeconds(sec) }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) palette.onPrimaryContainer else palette.textSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        SettingToggleRow(
            title = "Hide locked app notification content",
            subtitle = "Redact notification text, images & quick actions for locked apps until unlocked",
            checked = settings.redactLockedAppNotifications,
            onCheckedChange = { stateHolder.setRedactLockedAppNotifications(it) }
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
            uiCallbacks.onBackupLayout()
        }

        ActionMenuRow(
            iconRes = R.drawable.ic_restore,
            label = stringResource(R.string.restore_layout)
        ) {
            onDismiss()
            uiCallbacks.onRestoreLayout()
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
            uiCallbacks.onOpenLogViewer()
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
