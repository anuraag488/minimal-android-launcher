package com.anu.launcher.shell

import com.anu.launcher.model.NotificationWidgetConfig

import android.content.Context
import androidx.compose.ui.geometry.Offset
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.UserProfileRepository
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.hydrateShortcutIconAsync
import com.anu.launcher.data.recordAppShortcutLaunch
import com.anu.launcher.model.ActiveDrag
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AppProfileType
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.DragPayload
import com.anu.launcher.model.LauncherState
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.data.AppLockSessionStore
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.data.NotificationHistoryEntry
import com.anu.launcher.data.NotificationSnoozeStore
import com.anu.launcher.data.SnoozedNotificationEntry

/**
 * Runs [onUnlocked] immediately if [packageName] is not locked or is within its active unlock
 * grace window; otherwise authenticates via [callbacks.onAuthenticateUser], marks the package
 * unlocked, and then executes [onUnlocked].
 */
internal fun LauncherStateHolder.runWithPackageUnlock(
    packageName: String,
    title: String,
    subtitle: String,
    callbacks: LauncherActivityCallbacks,
    userSerialNumber: Long = -1L,
    onUnlocked: () -> Unit
) {
    val live = state
    val timeoutSec = live.settings.appLockTimeoutSeconds
    if (
        packageName.isNotBlank() &&
        live.isPackageLocked(packageName, userSerialNumber) &&
        !AppLockSessionStore.isPackageUnlocked(packageName, timeoutSec, userSerialNumber)
    ) {
        callbacks.onAuthenticateUser(title, subtitle) {
            AppLockSessionStore.markPackageUnlocked(
                packageName = packageName,
                timeoutSeconds = state.settings.appLockTimeoutSeconds,
                userSerialNumber = userSerialNumber
            )
            onUnlocked()
        }
    } else {
        onUnlocked()
    }
}

/**
 * Runs [onUnlocked] immediately if [app] is not locked or is within its active unlock grace
 * window; otherwise authenticates, marks [app] unlocked, and executes [onUnlocked].
 */
internal fun LauncherStateHolder.runWithAppUnlock(
    app: AppInfo,
    subtitle: String,
    callbacks: LauncherActivityCallbacks,
    onUnlocked: () -> Unit
) {
    val live = state
    val timeoutSec = live.settings.appLockTimeoutSeconds
    val needsUnlock = live.isAppLocked(app.key) &&
        !AppLockSessionStore.isAppUnlocked(app.key, timeoutSec)
    if (needsUnlock) {
        callbacks.onAuthenticateUser("Unlock ${app.label}", subtitle) {
            AppLockSessionStore.markAppUnlocked(
                appKey = app.key,
                packageName = app.packageName,
                timeoutSeconds = state.settings.appLockTimeoutSeconds
            )
            onUnlocked()
        }
    } else {
        onUnlocked()
    }
}

/**
 * Runs [onUnlocked] after verifying the Hidden Items Vault lock when enabled and not already
 * unlocked within the grace period.
 */
internal fun LauncherStateHolder.runWithHiddenVaultUnlock(
    callbacks: LauncherActivityCallbacks,
    onUnlocked: () -> Unit
) {
    val s = state.settings
    if (
        s.lockHiddenItemsVault &&
        !AppLockSessionStore.isHiddenVaultUnlocked(s.appLockTimeoutSeconds)
    ) {
        callbacks.onAuthenticateUser(
            "Unlock Hidden Vault",
            "Verify identity to view hidden items"
        ) {
            AppLockSessionStore.markHiddenVaultUnlocked(state.settings.appLockTimeoutSeconds)
            onUnlocked()
        }
    } else {
        onUnlocked()
    }
}

/**
 * Returns true if notifications/history/snoozed items belonging to [packageName] should have
 * their sensitive content redacted until the app is unlocked.
 */
internal fun LauncherState.shouldRedactPackageNotification(
    packageName: String,
    userSerialNumber: Long = -1L
): Boolean {
    if (!settings.redactLockedAppNotifications || lockedAppKeys.isEmpty()) return false
    return isPackageLocked(packageName, userSerialNumber) &&
        !AppLockSessionStore.isPackageUnlocked(packageName, settings.appLockTimeoutSeconds, userSerialNumber)
}

/**
 * Unified notification snooze helper shared by notification dialogs and built-in widgets cards.
 */
internal fun snoozeNotificationWithRecord(
    context: Context,
    key: String,
    minutes: Int,
    targetNotification: ActiveNotificationItem?,
    onShowToast: (String) -> Unit
) {
    val ok = NotificationHub.snooze(key, minutes.toLong() * 60_000L)
    if (ok) {
        if (targetNotification != null && targetNotification.profileType != AppProfileType.PRIVATE) {
            NotificationSnoozeStore.recordSnooze(targetNotification, minutes, context)
        }
        onShowToast("Snoozed for ${NotificationWidgetConfig.formatSnoozeLabel(minutes)}")
    } else {
        onShowToast("Unable to snooze notification")
    }
}

/**
 * Shared dynamic/search app-shortcut launcher used by both Full App Drawer and Embedded App
 * Drawer widgets.
 */
internal fun launchAvailableShortcutRespectingLock(
    context: Context,
    item: AvailableAppShortcutItem,
    stateHolder: LauncherStateHolder,
    callbacks: LauncherActivityCallbacks,
    beforeLaunch: () -> Unit = {}
) {
    val shortcutSerial = UserProfileRepository.resolveProfileSerialNumber(context, item.shortcutInfo.userHandle)
    stateHolder.runWithPackageUnlock(
        packageName = item.packageName,
        title = "Unlock ${item.appName.ifBlank { item.label }}",
        subtitle = "Verify identity to open ${item.label}",
        callbacks = callbacks,
        userSerialNumber = shortcutSerial
    ) {
        val result = AppRepository.launchShortcutInfoDetailed(context, item.shortcutInfo)
        if (result.isSuccess) {
            val cached = AppRepository.buildPinnedShortcutFromShortcutInfo(context, item.shortcutInfo)
            stateHolder.recordAppShortcutLaunch(cached)
            stateHolder.hydrateShortcutIconAsync(context, item.shortcutInfo)
            beforeLaunch()
        } else {
            callbacks.onShowToast(result.userMessage())
        }
    }
}

internal fun handleDrawerDragStart(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    appsByKey: Map<String, AppInfo>,
    payload: DragPayload,
    startPos: Offset,
    isEditLocked: Boolean,
    resolveDragThresholdPx: (DragPayload) -> Float
) {
    val rootStart = ui.layout.lastTouchRootPos ?: startPos
    if (!isEditLocked) {
        ui.activeDrag = ActiveDrag(
            payload = payload,
            currentPosition = rootStart,
            startPosition = rootStart,
            dragThresholdPx = resolveDragThresholdPx(payload)
        )
    }
    if (payload !is DragPayload.SearchAppShortcut || isEditLocked) {
        ui.showImmediateLongPressOverlay(payload, stateHolder, appsByKey, rootStart)
    }
}

internal fun ActiveNotificationItem.redactedForLockedApp(
    hiddenText: String = "Content hidden — tap to unlock"
): ActiveNotificationItem = copy(
    subText = "Locked",
    title = appName.ifBlank { "Locked app" },
    text = hiddenText,
    largeIcon = null,
    actions = emptyList(),
    isGroupConversation = false,
    conversationAvatar = null,
    bigPicture = null,
    bigPictureDescription = null,
    messages = emptyList(),
    chronometer = null,
    callInfo = null,
    progress = null,
    mediaProgress = null,
    customContentView = null,
    customBigContentView = null
)

internal fun NotificationHistoryEntry.redactedForLockedApp(): NotificationHistoryEntry = copy(
    title = appName.ifBlank { "Locked app" },
    text = "Content hidden — unlock app to view",
    matchedRuleName = null,
    matchedRuleActions = null
)

internal fun SnoozedNotificationEntry.redactedForLockedApp(): SnoozedNotificationEntry = copy(
    title = appName.ifBlank { "Locked app" },
    text = "Content hidden — unlock app to view"
)
