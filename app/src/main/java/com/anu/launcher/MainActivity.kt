package com.anu.launcher

import android.Manifest
import android.app.KeyguardManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.BroadcastReceiver
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.ContactsRepository
import com.anu.launcher.data.DebugLogExporter
import com.anu.launcher.data.LauncherLogger
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.WeatherRepository
import com.anu.launcher.data.addContactToDrawer
import com.anu.launcher.data.addContactToFolder
import com.anu.launcher.data.addContactToHome
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.PinDestination
import com.anu.launcher.model.WidgetDestination
import com.anu.launcher.data.recordShortcutLaunch
import com.anu.launcher.data.recordAppShortcutLaunch
import com.anu.launcher.data.hydrateShortcutIconAsync
import com.anu.launcher.service.AppLockSessionStore
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.ui.components.NotificationUiRuntimeStore
import com.anu.launcher.ui.theme.MinimalLauncherTheme
import com.anu.launcher.ui.theme.WallpaperBlurRepository
import com.anu.launcher.widget.LauncherAppWidgetHost
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {

    internal lateinit var appWidgetManager: AppWidgetManager
    internal lateinit var appWidgetHost: LauncherAppWidgetHost
    internal lateinit var stateHolder: LauncherStateHolder

    internal var pendingWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID
    internal var pendingWidgetHeightDp: Int = 180
    internal var pendingWidgetColSpan: Int = 4
    internal var pendingWidgetRowSpan: Int = 2
    internal var pendingWidgetDestination: WidgetDestination = WidgetDestination.HomePageTarget(0)
    internal var pendingProviderInfo: AppWidgetProviderInfo? = null
    internal var pendingCreateShortcutDestination: PinDestination = PinDestination.HomePageTarget(0)
    internal var pendingCreateShortcutPackage: String = ""
    internal var pendingCreateContactDestination: PinDestination? = null
    internal var pendingSystemPinRequest by mutableStateOf<LauncherApps.PinItemRequest?>(null)
    internal var pendingBackupIncludeApiKeys: Boolean = false
    internal var pendingLogExportErrorsOnly: Boolean = false
    internal var themeConfigTick by mutableIntStateOf(0)

    private var pendingCreatedContactResult by mutableStateOf<Pair<Uri, PinDestination>?>(null)
    private var resumeTick by mutableIntStateOf(0)
    private var lastNightMode: Int = Configuration.UI_MODE_NIGHT_UNDEFINED
    private var permissionTick by mutableIntStateOf(0)
    private var homeButtonPressTick by mutableIntStateOf(0)
    private var returnToLauncherTick by mutableIntStateOf(0)
    private var systemTimeChangeTick by mutableIntStateOf(0)
    private var hasStoppedSinceLaunch: Boolean = false
    private var isActivityStarted by mutableStateOf(false)
    private var lastAppliedWindowBlurPx: Int = -1
    private var lastRequestedWindowBlurPx: Int = 0
    private val activityIoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var screenOffReceiverRegistered: Boolean = false
    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> AppLockSessionStore.lockAllNow()
                Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> {
                    systemTimeChangeTick++
                }
                Intent.ACTION_TIME_CHANGED -> {
                    systemTimeChangeTick++
                    themeConfigTick++
                }
            }
        }
    }

    internal fun runIoTask(task: suspend () -> Unit) {
        activityIoScope.launch {
            try {
                task()
            } catch (ce: CancellationException) {
                throw ce
            } catch (err: Throwable) {
                LauncherLogger.e(ERROR_TAG, "IO task failed", err)
            }
        }
    }

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionTick++
        if (!granted) {
            showToast("Location denied — you can enter a city in Weather settings")
        }
    }

    private val calendarPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionTick++
        if (!granted) {
            showToast("Calendar permission denied")
        }
    }

    private val contactsPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionTick++
        if (!granted) {
            showToast("Contacts permission denied")
        }
    }

    private val deviceCredentialLauncher: ActivityResultLauncher<Intent> = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        deviceAuthHelper.onDeviceCredentialResult(result.resultCode)
    }

    internal val deviceAuthHelper: DeviceAuthHelper by lazy {
        DeviceAuthHelper(
            activity = this,
            launchCredentialIntent = { intent -> deviceCredentialLauncher.launch(intent) },
            onShowToast = ::showToast
        )
    }



    internal val createContactLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val dest = pendingCreateContactDestination
        pendingCreateContactDestination = null
        val contactUri = result.data?.data
        if (result.resultCode == RESULT_OK && contactUri != null && dest != null) {
            pendingCreatedContactResult = contactUri to dest
        }
    }

    internal val createShortcutLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        handleCreateShortcutResult(result.resultCode, result.data)
    }

    internal val bindWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        handleBindWidgetResult(result.resultCode, result.data)
    }

    internal val backupDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        handleBackupDocumentResult(uri)
    }

    internal val restoreDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        handleRestoreDocumentResult(uri)
    }

    internal val exportLogsDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        handleExportLogsDocumentResult(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        LauncherLogger.init(this)
        DebugLogExporter.installCrashHandler(this)
        val cleanRestart = clearSavedStateOnNextCreate
        clearSavedStateOnNextCreate = false
        super.onCreate(if (cleanRestart) null else savedInstanceState)
        lastNightMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        val appCtx = applicationContext
        val createMsg = "onCreate@${System.identityHashCode(this)} cleanRestart=$cleanRestart savedState=${savedInstanceState != null} orient=${resources.configuration.orientation}"
        val (sharedHolder, sharedHost, sharedManager) = LauncherAppSession.getOrCreate(appCtx) {
            LauncherLogger.i(LIFECYCLE_TAG, createMsg)
        }
        stateHolder = sharedHolder
        appWidgetHost = sharedHost
        appWidgetManager = sharedManager
        runIoTask { NotificationUiRuntimeStore.preloadFromBackground(appCtx) }
        screenOffReceiverRegistered = runCatching {
            ContextCompat.registerReceiver(
                this,
                screenOffReceiver,
                IntentFilter().apply {
                    addAction(Intent.ACTION_SCREEN_OFF)
                    addAction(Intent.ACTION_DATE_CHANGED)
                    addAction(Intent.ACTION_TIME_CHANGED)
                    addAction(Intent.ACTION_TIMEZONE_CHANGED)
                },
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            true
        }.getOrDefault(false)

        handleIncomingPinIntent(intent)

        setContent {
            if (!stateHolder.isStateLoaded) {
                Box(modifier = Modifier.fillMaxSize())
                return@setContent
            }
            LaunchedEffect(Unit) {
                withFrameNanos { }
                runQuietly { reportFullyDrawn() }
            }
            val themeSlice = stateHolder.themeSlice
            MinimalLauncherTheme(
                themeMode = themeSlice.themeMode,
                transparentSurfaces = themeSlice.transparentSurfaces,
                useAmoledInDarkMode = themeSlice.useAmoledInDarkMode,
                themeAccent = themeSlice.themeAccent,
                themeSchemeStyle = themeSlice.themeSchemeStyle,
                customAccentColorArgb = themeSlice.customAccentColorArgb,
                wallpaperSwatchIndex = themeSlice.wallpaperSwatchIndex,
                themeContrast = themeSlice.themeContrast,
                themeSurfaceTint = themeSlice.themeSurfaceTint,
                themeMotionStyle = themeSlice.themeMotionStyle,
                transitionDurationMs = themeSlice.transitionDurationMs,
                themeFontStyle = themeSlice.themeFontStyle,
                themeTextScalePercent = themeSlice.themeTextScalePercent,
                surfaceOpacityPercent = themeSlice.surfaceOpacityPercent,
                widgetBlurEnabled = themeSlice.widgetBlurEnabled,
                widgetBlurRadiusDp = themeSlice.widgetBlurRadiusDp,
                widgetBlurVibrancyPercent = themeSlice.widgetBlurVibrancyPercent,
                widgetBlurGrainEnabled = themeSlice.widgetBlurGrainEnabled,
                cornerRadiusDp = themeSlice.cardCornerRadiusDp,
                iconShape = themeSlice.iconShape,
                surfaceColorOverrides = themeSlice.surfaceColorOverrides,
                lightThemeAdjustments = themeSlice.lightThemeAdjustments,
                darkThemeAdjustments = themeSlice.darkThemeAdjustments,
                themeRefreshTick = themeConfigTick + permissionTick,
                resumeTick = resumeTick
            ) {
                LaunchedEffect(pendingCreatedContactResult) {
                    val pending = pendingCreatedContactResult ?: return@LaunchedEffect
                    pendingCreatedContactResult = null
                    val (contactUri, dest) = pending
                    val created = ContactsRepository.loadContactByUri(this@MainActivity, contactUri)
                    if (created != null) {
                        when (dest) {
                            is PinDestination.HomePageTarget -> {
                                stateHolder.addContactToHome(created, dest.pageIndex)
                                showToast("Contact '${created.displayName}' added to Home")
                            }
                            is PinDestination.FolderTarget -> {
                                stateHolder.addContactToFolder(created, dest.folderId)
                                val fName = stateHolder.state.folders[dest.folderId]?.name ?: "folder"
                                showToast("Contact '${created.displayName}' added to $fName")
                            }
                            PinDestination.DrawerTarget -> {
                                val added = stateHolder.addContactToDrawer(created)
                                showToast(
                                    if (added) "Contact '${created.displayName}' added to App Drawer"
                                    else "'${created.displayName}' is already in App Drawer"
                                )
                            }
                            is PinDestination.GestureTarget -> Unit
                        }
                    }
                }
                val activityCallbacks = remember {
                    LauncherActivityCallbacks(
                        widgets = LauncherWidgetCallbacks(
                            onRequestAddWidget = this@MainActivity::startWidgetBindFlow,
                            onRequestCreateShortcutActivity = this@MainActivity::launchCreateShortcutActivity,
                            onRequestRebindWidget = this@MainActivity::startSavedWidgetRebind,
                            onOpenWidgetSettings = this@MainActivity::reconfigureWidget
                        ),
                        systemUi = LauncherSystemUiCallbacks(
                            onUpdateSystemBarAppearance = ::updateSystemBarAppearance,
                            onUpdateWindowBackdropBlur = ::updateWindowBackdropBlur,
                            onChangeWallpaper = { LauncherSystemIntentHelper.openWallpaperPicker(this@MainActivity, ::showToast) },
                            onBackupLayout = this@MainActivity::startBackupExport,
                            onRestoreLayout = this@MainActivity::startBackupImport,
                            onExportDebugLogs = this@MainActivity::startDebugLogExport
                        ),
                        apps = LauncherAppCallbacks(
                            onLaunchApp = this@MainActivity::launchApp,
                            onLaunchShortcut = { shortcut ->
                                val pkg = shortcut.shortcutInfo.`package`
                                val launchBlock = {
                                    val cachedShortcut = AppRepository.buildPinnedShortcutFromShortcutInfo(this@MainActivity, shortcut.shortcutInfo)
                                    stateHolder.recordAppShortcutLaunch(cachedShortcut)
                                    stateHolder.hydrateShortcutIconAsync(this@MainActivity, shortcut.shortcutInfo)
                                    if (!AppRepository.launchShortcut(this@MainActivity, shortcut)) {
                                        showToast("Unable to open shortcut")
                                    }
                                }
                                runIfPackageUnlocked(pkg, shortcut.label, launchBlock)
                            },
                            onLaunchPinnedShortcut = { pinned ->
                                if (!LauncherBuiltinShortcuts.isBuiltin(pinned)) {
                                    val launchBlock = {
                                        stateHolder.recordShortcutLaunch(pinned.id)
                                        if (!AppRepository.launchPinnedShortcut(this@MainActivity, pinned)) {
                                            showToast("Unable to open shortcut")
                                        }
                                    }
                                    val resolvedPkg = pinned.packageName.ifBlank {
                                        pinned.intentUri?.let { uriStr ->
                                            runCatching {
                                                val parsed = android.content.Intent.parseUri(uriStr, android.content.Intent.URI_INTENT_SCHEME)
                                                parsed.component?.packageName
                                                    ?: parsed.`package`
                                                    ?: packageManager.resolveActivity(parsed, 0)?.activityInfo?.packageName
                                            }.getOrNull()
                                        }.orEmpty()
                                    }
                                    runIfPackageUnlocked(resolvedPkg, pinned.label, launchBlock)
                                }
                            },
                            onDismissSystemPinRequest = { pendingSystemPinRequest = null },
                            onAcceptSystemPinRequest = this@MainActivity::acceptSystemPinRequest,
                            onOpenAppInfo = { LauncherSystemIntentHelper.openAppInfo(this@MainActivity, it) },
                            onOpenInStore = { LauncherSystemIntentHelper.openInAppStore(this@MainActivity, it, ::showToast) },
                            onUninstallApp = { LauncherSystemIntentHelper.uninstallApp(this@MainActivity, it, ::showToast) }
                        ),
                        contactsAndFeeds = LauncherContactAndFeedCallbacks(
                            onRequestLocationPermission = {
                                locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                            },
                            onRequestCalendarPermission = {
                                calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                            },
                            onRequestContactsPermission = {
                                contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                            },
                            onRequestCreateContact = this@MainActivity::launchCreateContact,
                            onOpenContact = {
                                LauncherSystemIntentHelper.openContactCard(
                                    context = this@MainActivity,
                                    contact = it,
                                    directCallContacts = stateHolder.state.settings.directCallContacts,
                                    onShowToast = ::showToast
                                )
                            },
                            onDialContact = {
                                LauncherSystemIntentHelper.dialPhoneNumber(
                                    context = this@MainActivity,
                                    phoneNumber = it,
                                    directCallContacts = stateHolder.state.settings.directCallContacts,
                                    onShowToast = ::showToast
                                )
                            },
                            onMessageContact = { LauncherSystemIntentHelper.messagePhoneNumber(this@MainActivity, it, ::showToast) },
                            onEmailContact = { LauncherSystemIntentHelper.emailContactAddress(this@MainActivity, it, ::showToast) },
                            onLaunchContactDynamicAction = this@MainActivity::launchContactDynamicAction,
                            onOpenCalendarEvent = { LauncherSystemIntentHelper.openCalendarEvent(this@MainActivity, it, ::showToast) },
                            onOpenCalendarApp = { LauncherSystemIntentHelper.openCalendarApp(this@MainActivity, ::showToast) },
                            onOpenWeatherDetails = { LauncherSystemIntentHelper.openWeatherDetails(this@MainActivity, it, ::showToast) }
                        ),
                        notifications = LauncherNotificationCallbacks(
                            onOpenNotificationAccessSettings = { LauncherSystemIntentHelper.openNotificationAccessSettings(this@MainActivity, ::showToast) },
                            onOpenAccessibilitySettings = { LauncherSystemIntentHelper.openAccessibilitySettings(this@MainActivity, ::showToast) },
                            onOpenNotification = this@MainActivity::openNotificationContent,
                            onTriggerNotificationAction = this@MainActivity::triggerNotificationAction,
                            onSendDirectReply = this@MainActivity::sendDirectReply
                        ),
                        securityAndGestures = LauncherSecurityAndGestureCallbacks(
                            onLockScreen = this@MainActivity::performLockScreen,
                            onPullNotifications = this@MainActivity::performPullNotifications,
                            onPullStatusBar = this@MainActivity::performPullStatusBar,
                            onOpenRecents = this@MainActivity::performOpenRecents,
                            onAuthenticateUser = this@MainActivity::authenticateDeviceUser,
                            onToggleProfileQuietMode = this@MainActivity::toggleProfileQuietMode,
                            onOpenPrivateSpaceSettings = this@MainActivity::openPrivateSpaceSettings,
                            onShowToast = ::showToast
                        )
                    )
                }
                LauncherRoot(
                    stateHolder = stateHolder,
                    appWidgetHost = appWidgetHost,
                    appWidgetManager = appWidgetManager,
                    callbacks = activityCallbacks,
                    pendingSystemPinRequest = pendingSystemPinRequest,
                    resumeTick = resumeTick,
                    themeConfigTick = themeConfigTick,
                    isActivityStarted = isActivityStarted,
                    permissionTick = permissionTick,
                    homeButtonPressTick = homeButtonPressTick,
                    returnToLauncherTick = returnToLauncherTick,
                    systemTimeChangeTick = systemTimeChangeTick
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        isActivityStarted = true
        if (hasStoppedSinceLaunch) {
            hasStoppedSinceLaunch = false
            val awaitingPickerOrPinResult =
                pendingWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID ||
                    pendingSystemPinRequest != null ||
                    pendingCreateContactDestination != null ||
                    pendingCreatedContactResult != null ||
                    pendingCreateShortcutPackage.isNotEmpty()
            if (!awaitingPickerOrPinResult) {
                returnToLauncherTick++
            }
        }
        try { appWidgetHost.startListening() } catch (err: Throwable) {
            if (err is kotlin.coroutines.cancellation.CancellationException) throw err
            LauncherLogger.e(ERROR_TAG, "appWidgetHost.startListening() failed", err)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingPinIntent(intent)
        if (
            isActivityStarted &&
            intent.action == Intent.ACTION_MAIN &&
            intent.hasCategory(Intent.CATEGORY_HOME)
        ) {
            homeButtonPressTick++
        }
    }

    override fun onResume() {
        super.onResume()
        val curNightMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        if (curNightMode != lastNightMode) {
            lastNightMode = curNightMode
            themeConfigTick++
        }
        if (LauncherAppSession.consumePendingLauncherRestart()) {
            restartLauncher()
            return
        }
        lastAppliedWindowBlurPx = -1
        if (lastRequestedWindowBlurPx > 0) {
            updateWindowBackdropBlur(lastRequestedWindowBlurPx)
        }
        resumeTick++
        NotificationHub.refreshIfNeeded()
    }

    override fun onPause() {
        stateHolder.flushPendingSave()
        super.onPause()
    }

    override fun onStop() {
        isActivityStarted = false
        hasStoppedSinceLaunch = true
        stateHolder.flushPendingSave()
        val pm = applicationContext.getSystemService(PowerManager::class.java)
        val km = applicationContext.getSystemService(KeyguardManager::class.java)
        if (pm?.isInteractive == false || km?.isKeyguardLocked == true) {
            AppLockSessionStore.lockAllNow()
        }
        super.onStop()
        runQuietly { appWidgetHost.stopListening() }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        com.anu.launcher.ui.components.SystemIconMaskUnitCache.invalidate()
        super.onConfigurationChanged(newConfig)
        val newNightMode = newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val nightChanged = newNightMode != lastNightMode
        lastNightMode = newNightMode
        if (nightChanged) {
            themeConfigTick++
        }
        val cfgMsg = "onConfigurationChanged@${System.identityHashCode(this)} orient=${newConfig.orientation} size=${newConfig.screenWidthDp}x${newConfig.screenHeightDp}dp nightChanged=$nightChanged"
        LauncherLogger.d(LIFECYCLE_TAG, cfgMsg)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            WallpaperBlurRepository.clearPreviewThumbnailCache()
        }
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            ContactsRepository.clearMemoryCaches()
            WeatherRepository.clearMemoryCaches()
            AppRepository.invalidateShortcutSearchCache()
            WallpaperBlurRepository.invalidateCache()
            AppRepository.clearRenderedIconCache()
            LauncherAppSession.cachedInstalledApps = emptyList()
        }
    }

    override fun onDestroy() {
        val destroyMsg = "onDestroy@${System.identityHashCode(this)} finishing=$isFinishing changingConfigs=$isChangingConfigurations"
        LauncherLogger.i(LIFECYCLE_TAG, destroyMsg)
        if (screenOffReceiverRegistered) {
            screenOffReceiverRegistered = false
            runQuietly { unregisterReceiver(screenOffReceiver) }
        }
        if (isFinishing) {
            WeatherRepository.cancelInFlightFetches()
            com.anu.launcher.data.WeatherForecastRepository.cancelInFlightFetches()
            cleanupPendingWidget()
        }
        deviceAuthHelper.cancelAndClear()
        runQuietly { appWidgetHost.clearCachedViews() }
        stateHolder.flushPendingSave()
        activityIoScope.cancel()
        super.onDestroy()
    }

    @Deprecated("Required for AppWidgetHost.startAppWidgetConfigureActivityForResult")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CONFIGURE_WIDGET) {
            handleWidgetConfigureActivityResult(resultCode, data)
        }
    }

    private fun updateSystemBarAppearance(
        lightStatusBarIcons: Boolean,
        lightNavBarIcons: Boolean
    ) {
        val statusStyle = if (lightStatusBarIcons) {
            SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        } else {
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        }
        val navStyle = if (lightNavBarIcons) {
            SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        } else {
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        }
        enableEdgeToEdge(
            statusBarStyle = statusStyle,
            navigationBarStyle = navStyle
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                @Suppress("DEPRECATION")
                window.isStatusBarContrastEnforced = false
            }
        }
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = lightStatusBarIcons
            isAppearanceLightNavigationBars = lightNavBarIcons
        }
    }

    private fun updateWindowBackdropBlur(blurRadiusPx: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val clamped = blurRadiusPx.coerceIn(0, 120)
        lastRequestedWindowBlurPx = clamped
        runQuietly {
            val effective = if (windowManager.isCrossWindowBlurEnabled) clamped else 0
            if (effective == lastAppliedWindowBlurPx) return
            lastAppliedWindowBlurPx = effective
            if (effective > 0) {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            }
            window.setBackgroundBlurRadius(effective)
            val lp = window.attributes
            if (lp.blurBehindRadius != effective) {
                lp.blurBehindRadius = effective
                window.attributes = lp
            }
        }
    }

    private fun restartLauncher() {
        LauncherLogger.i(ERROR_TAG, "User triggered launcher restart")
        clearSavedStateOnNextCreate = true
        showToast("Restarting launcher…")
        NotificationHub.refresh()
        window.decorView.post {
            if (!isDestroyed && !isFinishing) {
                recreate()
            }
        }
    }

    internal fun showToast(message: String) {
        Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val LIFECYCLE_TAG = "LauncherLifecycle"
        internal const val ERROR_TAG = "MainActivity"
        internal const val MAX_BACKUP_FILE_BYTES = 16 * 1024 * 1024
        internal const val REQUEST_CONFIGURE_WIDGET = 4001
        internal const val REQUEST_RECONFIGURE_WIDGET = 4002
        internal val BACKUP_STAMP_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")
        internal val LOG_STAMP_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")

        @Volatile
        private var clearSavedStateOnNextCreate: Boolean = false
    }
}
