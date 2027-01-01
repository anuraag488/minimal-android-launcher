package com.anu.launcher
import com.anu.launcher.core.runQuietly

import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.net.Uri
import android.os.Build
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import com.anu.launcher.data.ContactsRepository
import com.anu.launcher.core.LauncherLogger
import com.anu.launcher.data.UpcomingCalendarEvent
import com.anu.launcher.data.UserProfileRepository
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.CachedContact

/**
 * Stateless Android system/app/contact/calendar intent helpers extracted from [MainActivity].
 */
internal object LauncherSystemIntentHelper {

    private const val TAG = "LauncherIntents"

    fun applyEdgeToEdgeSystemBars(
        activity: ComponentActivity,
        lightStatusBarIcons: Boolean,
        lightNavBarIcons: Boolean,
        transparentStatusBar: Boolean = true,
        transparentNavBar: Boolean = true
    ) {
        val effectiveLightStatusIcons = transparentStatusBar && lightStatusBarIcons
        val effectiveLightNavIcons = transparentNavBar && lightNavBarIcons
        val statusStyle = when {
            !transparentStatusBar -> SystemBarStyle.dark(android.graphics.Color.BLACK)
            effectiveLightStatusIcons -> SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
            else -> SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        }
        val navStyle = when {
            !transparentNavBar -> SystemBarStyle.dark(android.graphics.Color.BLACK)
            effectiveLightNavIcons -> SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
            else -> SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        }
        activity.enableEdgeToEdge(
            statusBarStyle = statusStyle,
            navigationBarStyle = navStyle
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            activity.window.isNavigationBarContrastEnforced = false
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                @Suppress("DEPRECATION")
                activity.window.isStatusBarContrastEnforced = false
            }
        }
        WindowCompat.getInsetsController(activity.window, activity.window.decorView).apply {
            isAppearanceLightStatusBars = effectiveLightStatusIcons
            isAppearanceLightNavigationBars = effectiveLightNavIcons
        }
    }

    fun launchAppDirect(
        context: Context,
        app: AppInfo,
        onShowToast: (String) -> Unit
    ) {
        if (app.isProfilePaused) {
            onShowToast("Work profile is paused — turn on Work apps to open ${app.label}")
            return
        }
        if (!app.isPersonalProfile && app.userSerialNumber >= 0L) {
            val launcherApps = context.getSystemService(LauncherApps::class.java)
            val userHandle = UserProfileRepository.resolveUserHandle(context, app.userSerialNumber)
            val component = ComponentName(app.packageName, app.activityName)
            val started = runCatching {
                launcherApps?.startMainActivity(component, userHandle, null, null)
                launcherApps != null
            }.onFailure { err ->
                LauncherLogger.e(TAG, "Failed to launch profile app ${app.key}", err)
            }.getOrDefault(false)
            if (!started) {
                onShowToast("Unable to open ${app.label}")
            }
            return
        }
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = ComponentName(app.packageName, app.activityName)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        }
        try { context.startActivity(intent) } catch (err: Throwable) {
            if (err is kotlin.coroutines.cancellation.CancellationException) throw err
            LauncherLogger.e(TAG, "Failed to launch app ${app.packageName}/${app.activityName}", err)
            onShowToast("Unable to open ${app.label}")
        }
    }

    fun openAppInfo(context: Context, app: AppInfo) {
        if (!app.isPersonalProfile && app.userSerialNumber >= 0L) {
            val launcherApps = context.getSystemService(LauncherApps::class.java)
            val userHandle = UserProfileRepository.resolveUserHandle(context, app.userSerialNumber)
            val opened = runCatching {
                launcherApps?.startAppDetailsActivity(
                    ComponentName(app.packageName, app.activityName),
                    userHandle,
                    null,
                    null
                )
                launcherApps != null
            }.getOrDefault(false)
            if (opened) return
        }
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", app.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runQuietly { context.startActivity(intent) }
    }

    fun openInAppStore(
        context: Context,
        app: AppInfo,
        onShowToast: (String) -> Unit
    ) {
        val pkg = app.packageName.trim()
        if (pkg.isEmpty()) return
        val encodedPkg = Uri.encode(pkg)
        val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$encodedPkg")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val pm = context.packageManager
        val marketHandlers = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    marketIntent,
                    android.content.pm.PackageManager.ResolveInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(marketIntent, 0)
            }
        }.getOrDefault(emptyList())

        val launchedMarket = when {
            marketHandlers.size > 1 -> runCatching {
                val chooser = Intent.createChooser(marketIntent, "Open ${app.label} in store").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
                true
            }.getOrDefault(false)
            marketHandlers.size == 1 -> runCatching {
                context.startActivity(marketIntent)
                true
            }.getOrDefault(false)
            else -> false
        }
        if (launchedMarket) return

        val webIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://play.google.com/store/apps/details?id=$encodedPkg")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(webIntent) }.isFailure) {
            onShowToast("No app store or browser available")
        }
    }

    fun uninstallApp(
        context: Context,
        app: AppInfo,
        onShowToast: (String) -> Unit
    ) {
        val pkgUri = Uri.fromParts("package", app.packageName, null)
        if (!app.isPersonalProfile && app.userSerialNumber >= 0L) {
            val userHandle = UserProfileRepository.resolveUserHandle(context, app.userSerialNumber)
            if (userHandle == android.os.Process.myUserHandle()) {
                onShowToast("Opening App Info to uninstall")
                openAppInfo(context, app)
                return
            }
            val deleteIntent = Intent(Intent.ACTION_DELETE, pkgUri).apply {
                putExtra(Intent.EXTRA_USER, userHandle)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(deleteIntent) }.isFailure) {
                onShowToast("Opening App Info to uninstall")
                openAppInfo(context, app)
            }
            return
        }
        val appFlags = runCatching {
            context.packageManager.getApplicationInfo(app.packageName, 0).flags
        }.getOrDefault(0)
        val isNonUpdatedSystemApp = (appFlags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
            (appFlags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
        if (isNonUpdatedSystemApp) {
            onShowToast("System app cannot be uninstalled — opening App Info")
            openAppInfo(context, app)
            return
        }
        val deleteIntent = Intent(Intent.ACTION_DELETE, pkgUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(deleteIntent) }.isFailure) {
            onShowToast("Opening App Info to uninstall")
            openAppInfo(context, app)
        }
    }

    fun openWallpaperPicker(context: Context, onShowToast: (String) -> Unit) {
        val intent = Intent(Intent.ACTION_SET_WALLPAPER)
        try {
            val chooser = Intent.createChooser(intent, "Select Wallpaper").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (t: Throwable) {
            if (t is kotlin.coroutines.cancellation.CancellationException) throw t
            onShowToast("No wallpaper picker found")
        }
    }

    fun openDefaultHomeSettings(context: Context) {
        val intent = Intent(Settings.ACTION_HOME_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try { context.startActivity(intent) } catch (t: Throwable) {
            if (t is kotlin.coroutines.cancellation.CancellationException) throw t
            runQuietly {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    fun openCalendarEvent(
        context: Context,
        event: UpcomingCalendarEvent,
        onShowToast: (String) -> Unit
    ) {
        val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, event.eventId)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            data = uri
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.beginMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.endMillis)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try { context.startActivity(intent) } catch (t: Throwable) { if (t is kotlin.coroutines.cancellation.CancellationException) throw t; openCalendarApp(context, onShowToast) }
    }

    fun openCalendarApp(context: Context, onShowToast: (String) -> Unit) {
        val uri = CalendarContract.CONTENT_URI.buildUpon()
            .appendPath("time")
            .appendPath(System.currentTimeMillis().toString())
            .build()
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try { context.startActivity(intent) } catch (t: Throwable) {
            if (t is kotlin.coroutines.cancellation.CancellationException) throw t
            onShowToast("No calendar app found")
        }
    }

    fun openContactCard(
        context: Context,
        contact: CachedContact,
        directCallContacts: Boolean,
        onShowToast: (String) -> Unit
    ) {
        val uri = ContactsContract.Contacts.getLookupUri(contact.contactId, contact.lookupKey)
            ?: ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contact.contactId)
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try { context.startActivity(intent) } catch (t: Throwable) {
            if (t is kotlin.coroutines.cancellation.CancellationException) throw t
            val phone = contact.primaryPhone?.takeIf { it.isNotBlank() }
            if (phone != null) {
                dialPhoneNumber(context, phone, directCallContacts, onShowToast)
            } else {
                onShowToast("Unable to open contact")
            }
        }
    }

    fun dialPhoneNumber(
        context: Context,
        phoneNumber: String,
        directCallContacts: Boolean,
        onShowToast: (String) -> Unit
    ) {
        val cleaned = phoneNumber.trim()
        if (cleaned.isEmpty()) return
        val telUri = Uri.parse("tel:${Uri.encode(cleaned)}")
        if (directCallContacts && ContactsRepository.hasCallPhonePermission(context)) {
            val callIntent = Intent(Intent.ACTION_CALL, telUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(callIntent) }.isSuccess) {
                return
            }
        }
        val intent = Intent(Intent.ACTION_DIAL, telUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try { context.startActivity(intent) } catch (t: Throwable) {
            if (t is kotlin.coroutines.cancellation.CancellationException) throw t
            onShowToast("No phone app found")
        }
    }

    fun messagePhoneNumber(
        context: Context,
        phoneNumber: String,
        onShowToast: (String) -> Unit
    ) {
        val cleaned = phoneNumber.trim()
        if (cleaned.isEmpty()) return
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(cleaned)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try { context.startActivity(intent) } catch (t: Throwable) {
            if (t is kotlin.coroutines.cancellation.CancellationException) throw t
            onShowToast("No messaging app found")
        }
    }

    fun emailContactAddress(
        context: Context,
        emailAddress: String,
        onShowToast: (String) -> Unit
    ) {
        val cleaned = emailAddress.trim()
        if (cleaned.isEmpty()) return
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${Uri.encode(cleaned)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try { context.startActivity(intent) } catch (t: Throwable) {
            if (t is kotlin.coroutines.cancellation.CancellationException) throw t
            onShowToast("No email app found")
        }
    }

    private val KNOWN_WEATHER_PACKAGES = listOf(
        "com.coloros.weather2",
        "com.oneplus.weather",
        "com.oplus.weather",
        "com.google.android.apps.weather",
        "org.breezyweather",
        "wangdaye.com.geometricweather",
        "com.sec.android.daemonapp",
        "com.miui.weather2",
        "com.weawow",
        "widget.dd.com.overdrop.free",
        "mobi.lockdown.weather",
        "no.nrk.yr",
        "com.windyty.android",
        "com.weather.Weather",
        "com.accuweather.android",
        "com.samruston.weather",
        "com.handmark.expressweather",
        "com.wunderground.android.weather",
        "com.yahoo.mobile.client.android.weather"
    )

    fun openWeatherDetails(
        context: Context,
        locationName: String?,
        onShowToast: (String) -> Unit,
        latitude: Double? = null,
        longitude: Double? = null
    ) {
        val uri = if (latitude != null && longitude != null && latitude.isFinite() && longitude.isFinite()) {
            val coords = String.format(java.util.Locale.US, "%.4f,%.4f", latitude, longitude)
            Uri.parse("https://weather.com/weather/today/l/$coords")
        } else {
            val query = if (!locationName.isNullOrBlank() && locationName != "Local Weather") {
                "weather $locationName"
            } else {
                "weather"
            }
            Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}")
        }
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try { context.startActivity(intent) } catch (t: Throwable) {
            if (t is kotlin.coroutines.cancellation.CancellationException) throw t
            onShowToast("Unable to open weather forecast")
        }
    }

    fun openWeatherApp(
        context: Context,
        configuredAppKey: String,
        allApps: List<AppInfo>,
        onLaunchApp: (AppInfo) -> Unit,
        onFallback: () -> Unit,
        onShowToast: (String) -> Unit
    ) {
        val trimmedKey = configuredAppKey.trim()
        if (trimmedKey.isNotEmpty()) {
            val exact = allApps.firstOrNull { it.key == trimmedKey }
            if (exact != null) {
                onLaunchApp(exact)
                return
            }
            val pkg = trimmedKey.substringBefore('/')
            val launchByPkg = runCatching {
                context.packageManager.getLaunchIntentForPackage(pkg)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }.getOrNull()
            if (launchByPkg != null) {
                try {
                    context.startActivity(launchByPkg)
                    return
                } catch (t: Throwable) {
                    if (t is kotlin.coroutines.cancellation.CancellationException) throw t
                }
            }
        }

        val appsByPkg = allApps.associateBy { it.packageName }
        for (pkg in KNOWN_WEATHER_PACKAGES) {
            val installed = appsByPkg[pkg]
            if (installed != null) {
                onLaunchApp(installed)
                return
            }
            val pmIntent = runCatching {
                context.packageManager.getLaunchIntentForPackage(pkg)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }.getOrNull()
            if (pmIntent != null) {
                try {
                    context.startActivity(pmIntent)
                    return
                } catch (t: Throwable) {
                    if (t is kotlin.coroutines.cancellation.CancellationException) throw t
                }
            }
        }

        val byName = allApps.firstOrNull { app ->
            app.packageName != context.packageName && (
                app.label.contains("weather", ignoreCase = true) ||
                    app.packageName.contains("weather", ignoreCase = true)
                )
        }
        if (byName != null) {
            onLaunchApp(byName)
            return
        }

        val googleFrog = Intent(Intent.ACTION_VIEW, Uri.parse("dynact://velour/weather/ProxyActivity")).apply {
            setPackage("com.google.android.googlequicksearchbox")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launchedFrog = runCatching {
            if (googleFrog.resolveActivity(context.packageManager) != null) {
                context.startActivity(googleFrog)
                true
            } else {
                false
            }
        }.getOrDefault(false)
        if (launchedFrog) return

        onShowToast("No weather app found — opening forecast")
        onFallback()
    }

    fun openNotificationAccessSettings(context: Context, onShowToast: (String) -> Unit) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try { context.startActivity(intent) } catch (t: Throwable) {
            if (t is kotlin.coroutines.cancellation.CancellationException) throw t
            onShowToast("Unable to open Notification Access settings")
        }
    }

    fun openAccessibilitySettings(context: Context, onShowToast: (String) -> Unit) {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try { context.startActivity(intent) } catch (t: Throwable) {
            if (t is kotlin.coroutines.cancellation.CancellationException) throw t
            onShowToast("Unable to open Accessibility settings")
        }
    }

    fun openAllFilesAccessSettings(context: Context, onShowToast: (String) -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val pkgIntent = Intent(
            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try { context.startActivity(pkgIntent) } catch (t: Throwable) {
            if (t is kotlin.coroutines.cancellation.CancellationException) throw t
            val fallback = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try { context.startActivity(fallback) } catch (t: Throwable) {
                if (t is kotlin.coroutines.cancellation.CancellationException) throw t
                onShowToast("Enable All Files Access in App Settings for wallpaper blur")
            }
        }
    }
}
