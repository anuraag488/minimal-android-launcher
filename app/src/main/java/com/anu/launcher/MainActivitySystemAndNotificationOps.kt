package com.anu.launcher
import com.anu.launcher.core.runQuietly

import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.ContactsContract
import com.anu.launcher.data.ContactsRepository
import com.anu.launcher.core.LauncherLogger
import com.anu.launcher.data.UserProfileRepository
import com.anu.launcher.data.recordAppLaunch
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.ContactDynamicAction
import com.anu.launcher.model.PinDestination
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.data.AppLockSessionStore
import com.anu.launcher.service.LauncherAccessibilityService
import com.anu.launcher.service.LockScreenResult
import com.anu.launcher.service.NotificationActionItem
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.service.PendingIntentCompat
import com.anu.launcher.core.SharedMainHandler

internal fun MainActivity.launchApp(app: AppInfo) {
    val liveState = stateHolder.state
    val timeoutSec = liveState.settings.appLockTimeoutSeconds
    if (
        liveState.isAppLocked(app.key) &&
        !AppLockSessionStore.isAppUnlocked(app.key, timeoutSec)
    ) {
        authenticateDeviceUser(
            title = "Unlock ${app.label}",
            subtitle = "Verify identity to open ${app.label}"
        ) {
            AppLockSessionStore.markAppUnlocked(
                appKey = app.key,
                packageName = app.packageName,
                timeoutSeconds = stateHolder.state.settings.appLockTimeoutSeconds
            )
            stateHolder.recordAppLaunch(app.key)
            LauncherSystemIntentHelper.launchAppDirect(this, app, this::showToast)
        }
        return
    }
    stateHolder.recordAppLaunch(app.key)
    LauncherSystemIntentHelper.launchAppDirect(this, app, this::showToast)
}

internal fun MainActivity.toggleProfileQuietMode(serialNumber: Long, enableQuietMode: Boolean) {
    if (!UserProfileRepository.requestQuietMode(this, serialNumber, enableQuietMode)) {
        showToast(
            if (enableQuietMode) "Unable to pause or lock profile"
            else "Unable to unlock or resume profile"
        )
    }
}

internal fun MainActivity.openPrivateSpaceSettings() {
    if (!UserProfileRepository.openPrivateSpaceSettings(this)) {
        showToast("Unable to open Private Space settings")
    }
}

internal fun MainActivity.runIfPackageUnlocked(
    packageName: String,
    displayLabel: String,
    action: () -> Unit
) {
    val liveState = stateHolder.state
    val timeoutSec = liveState.settings.appLockTimeoutSeconds
    if (
        packageName.isNotBlank() &&
        liveState.isPackageLocked(packageName) &&
        !AppLockSessionStore.isPackageUnlocked(packageName, timeoutSec)
    ) {
        authenticateDeviceUser(
            title = "Unlock $displayLabel",
            subtitle = "Verify identity to open $displayLabel"
        ) {
            AppLockSessionStore.markPackageUnlocked(
                packageName = packageName,
                timeoutSeconds = stateHolder.state.settings.appLockTimeoutSeconds
            )
            action()
        }
        return
    }
    action()
}

internal fun MainActivity.authenticateDeviceUser(
    title: String,
    subtitle: String,
    onSuccess: () -> Unit
) = deviceAuthHelper.authenticate(title, subtitle, onSuccess)

internal fun MainActivity.launchCreateContact(destination: PinDestination?) {
    pendingCreateContactDestination = destination
    val intent = Intent(Intent.ACTION_INSERT, ContactsContract.Contacts.CONTENT_URI).apply {
        putExtra("finishActivityOnSaveCompleted", true)
    }
    try {
        createContactLauncher.launch(intent)
    } catch (t: Throwable) {
        if (t is kotlin.coroutines.cancellation.CancellationException) throw t
        pendingCreateContactDestination = null
        showToast("No contacts app found")
    }
}

internal fun MainActivity.launchContactDynamicAction(action: ContactDynamicAction) {
    runIfPackageUnlocked(action.packageName, action.appName.ifBlank { action.packageName }) {
        if (!ContactsRepository.launchContactDynamicAction(this, action)) {
            showToast("Unable to open ${action.appName}")
        }
    }
}



internal fun MainActivity.sendPendingIntentCompat(
    pendingIntent: PendingIntent,
    fillInIntent: Intent? = null
) {
    PendingIntentCompat.send(
        pendingIntent = pendingIntent,
        context = this,
        fillInIntent = fillInIntent
    )
}

internal fun MainActivity.openNotificationContent(item: ActiveNotificationItem) {
    runIfPackageUnlocked(item.packageName, item.appName.ifBlank { item.packageName }) {
        openNotificationContentDirect(item)
    }
}

internal fun MainActivity.openNotificationContentDirect(item: ActiveNotificationItem) {
    val pending = item.contentIntent
    if (pending != null) {
        try { sendPendingIntentCompat(pending) } catch (err: Throwable) {
            if (err is kotlin.coroutines.cancellation.CancellationException) throw err
            LauncherLogger.w(MainActivity.ERROR_TAG, "Notification contentIntent failed for ${item.packageName}; falling back to launch intent", err)
            val launch = packageManager.getLaunchIntentForPackage(item.packageName)
            if (launch != null) runQuietly { startActivity(launch) }
        }
    } else {
        val launch = packageManager.getLaunchIntentForPackage(item.packageName)
        if (launch != null) runQuietly { startActivity(launch) }
    }
}

internal fun MainActivity.triggerNotificationAction(
    item: ActiveNotificationItem,
    action: NotificationActionItem
) {
    if (action.hasRemoteInput) {
        openNotificationContent(item)
        return
    }
    runIfPackageUnlocked(item.packageName, item.appName.ifBlank { item.packageName }) {
        try {
            sendPendingIntentCompat(action.actionIntent)
            SharedMainHandler.postDelayed({ NotificationHub.refresh() }, 350L)
        } catch (err: Throwable) {
            if (err is kotlin.coroutines.cancellation.CancellationException) throw err
            LauncherLogger.w(MainActivity.ERROR_TAG, "Notification action '${action.title}' failed for ${item.packageName}", err)
            openNotificationContentDirect(item)
        }
    }
}

internal fun MainActivity.sendDirectReply(
    item: ActiveNotificationItem,
    action: NotificationActionItem,
    replyText: String,
    fromChoice: Boolean
) {
    val trimmed = replyText.trim()
    if (trimmed.isEmpty()) return
    if (action.remoteInputs.isEmpty()) {
        triggerNotificationAction(item, action)
        return
    }
    runIfPackageUnlocked(item.packageName, item.appName.ifBlank { item.packageName }) {
        val fillInIntent = Intent()
        val results = Bundle()
        action.remoteInputs.forEach { remoteInput ->
            results.putCharSequence(remoteInput.resultKey, trimmed)
        }
        RemoteInput.addResultsToIntent(action.remoteInputs.toTypedArray(), fillInIntent, results)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            RemoteInput.setResultsSource(
                fillInIntent,
                if (fromChoice) RemoteInput.SOURCE_CHOICE else RemoteInput.SOURCE_FREE_FORM_INPUT
            )
        }
        try {
            sendPendingIntentCompat(action.actionIntent, fillInIntent)
            showToast("Reply sent")
            SharedMainHandler.postDelayed({ NotificationHub.refresh() }, 450L)
        } catch (err: Throwable) {
            if (err is kotlin.coroutines.cancellation.CancellationException) throw err
            LauncherLogger.e(MainActivity.ERROR_TAG, "Direct reply failed for ${item.packageName}", err)
            showToast("Unable to send reply directly; opening app")
            openNotificationContentDirect(item)
        }
    }
}

internal fun MainActivity.handleAccessibilityActionResult(result: LockScreenResult, unsupportedMsg: String) {
    when (result) {
        LockScreenResult.LOCKED -> Unit
        LockScreenResult.NEEDS_PERMISSION -> {
            showToast("Enable 'Minimal Launcher' in Accessibility settings")
            LauncherSystemIntentHelper.openAccessibilitySettings(this, this::showToast)
        }
        LockScreenResult.UNSUPPORTED_ANDROID_VERSION -> {
            showToast(unsupportedMsg)
        }
    }
}

internal fun MainActivity.performLockScreen() {
    handleAccessibilityActionResult(
        LauncherAccessibilityService.lockScreen(),
        "Lock screen via Accessibility requires Android 9+"
    )
}

internal fun MainActivity.performPullNotifications() {
    handleAccessibilityActionResult(
        LauncherAccessibilityService.pullNotifications(),
        "Notification shade action unsupported on this Android version"
    )
}

internal fun MainActivity.performPullStatusBar() {
    handleAccessibilityActionResult(
        LauncherAccessibilityService.pullStatusBar(),
        "Quick Settings action unsupported on this Android version"
    )
}

internal fun MainActivity.performOpenRecents() {
    handleAccessibilityActionResult(
        LauncherAccessibilityService.openRecents(),
        "Recents action unsupported on this Android version"
    )
}
