package com.anu.launcher

import android.Manifest
import android.app.PendingIntent
import android.app.RemoteInput
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentCallbacks2
import android.content.ComponentName
import android.content.Intent
import android.content.res.Configuration
import android.content.pm.LauncherApps
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.ContactsContract
import android.util.DisplayMetrics
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.ContactsRepository
import com.anu.launcher.data.DebugLogExporter
import com.anu.launcher.data.LauncherLogger
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.LauncherStorage
import com.anu.launcher.data.WeatherRepository
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.CreateShortcutActivityItem
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.PinDestination
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.WidgetDestination
import com.anu.launcher.model.WidgetProviderItem
import com.anu.launcher.service.ActiveNotificationItem
import com.anu.launcher.service.LauncherAccessibilityService
import com.anu.launcher.service.LockScreenResult
import com.anu.launcher.service.NotificationActionItem
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.service.PendingIntentCompat
import com.anu.launcher.ui.components.NotificationUiRuntimeStore
import com.anu.launcher.ui.theme.MinimalLauncherTheme
import com.anu.launcher.ui.theme.WallpaperBlurRepository
import com.anu.launcher.widget.LauncherAppWidgetHost
import com.anu.launcher.widget.WidgetRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import com.anu.launcher.data.addContactToDrawer
import com.anu.launcher.data.addContactToFolder
import com.anu.launcher.data.addContactToHome
import com.anu.launcher.data.addDirectWidgetToSmartHub
import com.anu.launcher.data.addPinnedShortcutToDrawer
import com.anu.launcher.data.addPinnedShortcutToFolder
import com.anu.launcher.data.addPinnedShortcutToHome
import com.anu.launcher.data.addWidgetSlotToSmartHubContainer
import com.anu.launcher.data.addWidgetToFolder
import com.anu.launcher.data.addWidgetToHome
import com.anu.launcher.data.assignPinnedShortcutToGesture
import com.anu.launcher.data.updateBoundFolderWidgetId
import com.anu.launcher.data.updateBoundHomeWidgetId
import com.anu.launcher.data.updateBoundPopupWidgetShortcutId
import com.anu.launcher.data.updateBoundSmartHubWidgetSlotId
import com.anu.launcher.model.ContactDynamicAction
import androidx.compose.runtime.withFrameNanos
import com.anu.launcher.data.setDirectCallContacts
import android.app.KeyguardManager
import android.os.PowerManager
import com.anu.launcher.service.AppLockSessionStore
import com.anu.launcher.data.UserProfileRepository
import androidx.activity.result.ActivityResultLauncher
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import com.anu.launcher.data.hydrateShortcutIconAsync

class MainActivity : ComponentActivity() {

    private lateinit var appWidgetManager: AppWidgetManager
    private lateinit var appWidgetHost: LauncherAppWidgetHost
    private lateinit var stateHolder: LauncherStateHolder

    private var pendingWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID
    private var pendingWidgetHeightDp: Int = 180
    private var pendingWidgetColSpan: Int = 4
    private var pendingWidgetRowSpan: Int = 2
    private var pendingWidgetDestination: WidgetDestination = WidgetDestination.HomePageTarget(0)
    private var pendingProviderInfo: AppWidgetProviderInfo? = null
    private var pendingCreateShortcutDestination: PinDestination = PinDestination.HomePageTarget(0)
    private var pendingCreateShortcutPackage: String = ""
    private var pendingCreateContactDestination: PinDestination? = null
    private var pendingCreatedContactResult by mutableStateOf<Pair<Uri, PinDestination>?>(null)
    private var resumeTick by mutableIntStateOf(0)
    private var themeConfigTick by mutableIntStateOf(0)
    private var lastNightMode: Int = Configuration.UI_MODE_NIGHT_UNDEFINED
    private var permissionTick by mutableIntStateOf(0)
    private var homeButtonPressTick by mutableIntStateOf(0)
    private var isActivityStarted by mutableStateOf(false)
    private var lastAppliedWindowBlurPx: Int = -1
    private var lastRequestedWindowBlurPx: Int = 0
    private val activityIoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var screenOffReceiverRegistered: Boolean = false
    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                AppLockSessionStore.lockAllNow()
            }
        }
    }

    private fun runIoTask(task: suspend () -> Unit) {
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

    private fun readUriTextBounded(uri: Uri, maxBytes: Int): String {
        val stream = contentResolver.openInputStream(uri)
            ?: error("Could not read selected file")
        return stream.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = input.read(buf)
                if (read < 0) break
                total += read
                if (total > maxBytes) {
                    throw IllegalArgumentException("Backup file is too large (max ${maxBytes / (1024 * 1024)} MB)")
                }
                out.write(buf, 0, read)
            }
            out.toString(Charsets.UTF_8.name())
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

    private val deviceAuthHelper: DeviceAuthHelper by lazy {
        DeviceAuthHelper(
            activity = this,
            launchCredentialIntent = { intent -> deviceCredentialLauncher.launch(intent) },
            onShowToast = ::showToast
        )
    }

    private val callPhonePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionTick++
        if (granted) {
            stateHolder.setDirectCallContacts(true)
            showToast("Direct dial enabled")
        } else {
            stateHolder.setDirectCallContacts(false)
            showToast("Phone permission denied — using dialer keypad")
        }
    }

    private val storagePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionTick++
        themeConfigTick++
        if (!granted) {
            showToast("Storage permission needed to blur system wallpaper")
        }
    }

    private val createContactLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val dest = pendingCreateContactDestination
        pendingCreateContactDestination = null
        val contactUri = result.data?.data
        if (result.resultCode == RESULT_OK && contactUri != null && dest != null) {
            pendingCreatedContactResult = contactUri to dest
        }
    }
    private var pendingSystemPinRequest by mutableStateOf<LauncherApps.PinItemRequest?>(null)

    private val createShortcutLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val fallbackPackage = pendingCreateShortcutPackage
        val destination = pendingCreateShortcutDestination
        pendingCreateShortcutPackage = ""
        pendingCreateShortcutDestination = PinDestination.DrawerTarget
        val data = result.data
        if (result.resultCode == RESULT_OK && data != null) {
            val pinned = AppRepository.buildPinnedShortcutFromCreateResult(
                context = this,
                resultData = data,
                fallbackPackage = fallbackPackage
            )
            if (pinned != null) {
                commitPinnedShortcut(pinned, destination)
            } else {
                showToast("No shortcut returned")
            }
        }
    }

    private val bindWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val widgetId = pendingWidgetId
        val provider = pendingProviderInfo
        if (result.resultCode == RESULT_OK && widgetId != AppWidgetManager.INVALID_APPWIDGET_ID && provider != null) {
            configureOrCompleteWidget(
                widgetId = widgetId,
                providerInfo = provider,
                heightDp = pendingWidgetHeightDp,
                colSpan = pendingWidgetColSpan,
                rowSpan = pendingWidgetRowSpan,
                destination = pendingWidgetDestination
            )
        } else {
            val extraWidgetId = result.data?.getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID
            ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
            cleanupPendingWidget()
            if (extraWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID && extraWidgetId != widgetId) {
                runCatching { appWidgetHost.deleteAppWidgetId(extraWidgetId) }
            }
        }
    }

    private var pendingBackupIncludeApiKeys: Boolean = false

    private val backupDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val includeApiKeys = pendingBackupIncludeApiKeys
        pendingBackupIncludeApiKeys = false
        if (uri == null) return@registerForActivityResult
        showToast("Saving backup…")
        runIoTask {
            val stateSnapshot = stateHolder.awaitLoadedSnapshot()
            val exportResult = runCatching {
                val json = stateHolder.exportBackupJsonSnapshot(
                    snapshot = stateSnapshot,
                    resolveProvider = { widgetId ->
                        appWidgetManager.getAppWidgetInfo(widgetId)?.provider?.flattenToString()
                    },
                    includeApiKeys = includeApiKeys
                )
                contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                    out.flush()
                } ?: error("Could not open destination file")
                json.length
            }
            runOnUiThread {
                if (isDestroyed || isFinishing) return@runOnUiThread
                exportResult.onSuccess { charCount ->
                    LauncherLogger.i(ERROR_TAG, "Backup exported ($charCount chars, includeApiKeys=$includeApiKeys)")
                    showToast(
                        if (includeApiKeys) "Backup saved (API keys included)"
                        else "Backup saved (API keys excluded)"
                    )
                }.onFailure { err ->
                    LauncherLogger.e(ERROR_TAG, "Backup export failed", err)
                    showToast("Backup failed: ${err.localizedMessage ?: "unknown error"}")
                }
            }
        }
    }

    private val restoreDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        showToast("Restoring backup…")
        runIoTask {
            val currentSnapshot = stateHolder.awaitLoadedSnapshot()
            val prepareResult = runCatching {
                val rawJson = readUriTextBounded(uri, MAX_BACKUP_FILE_BYTES)
                val installedProviders = runCatching {
                    appWidgetManager.installedProviders
                        .map { it.provider.flattenToString() }
                        .toSet()
                }.getOrDefault(emptySet())
                stateHolder.prepareBackupRestore(
                    rawJson = rawJson,
                    currentSnapshot = currentSnapshot,
                    isWidgetBound = { widgetId -> appWidgetManager.getAppWidgetInfo(widgetId) != null },
                    isProviderInstalled = { comp -> comp in installedProviders }
                ).getOrThrow()
            }
            runOnUiThread {
                if (isDestroyed || isFinishing) return@runOnUiThread
                prepareResult.onSuccess { prepared ->
                    val summary = stateHolder.applyPreparedRestore(prepared)
                    LauncherLogger.i(
                        ERROR_TAG,
                        "Backup restored: pages=${summary.pageCount} folders=${summary.folderCount} needRebind=${summary.widgetsNeedRebind} skipped=${summary.skippedUnavailableWidgets}"
                    )
                    val notes = buildList {
                        if (summary.widgetsNeedRebind > 0) {
                            add("${summary.widgetsNeedRebind} widget(s) ready to tap-to-restore")
                        }
                        if (summary.skippedUnavailableWidgets > 0) {
                            add("${summary.skippedUnavailableWidgets} unavailable widget(s) skipped")
                        }
                    }
                    val suffix = if (notes.isEmpty()) "" else " (${notes.joinToString(", ")})"
                    showToast("Restored ${summary.pageCount} page(s), ${summary.folderCount} folder(s)$suffix")
                }.onFailure { err ->
                    LauncherLogger.e(ERROR_TAG, "Backup restore failed", err)
                    showToast("Restore failed: ${err.localizedMessage ?: "invalid backup"}")
                }
            }
        }
    }

    private var pendingLogExportErrorsOnly: Boolean = false

    private val exportLogsDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        val errorsOnly = pendingLogExportErrorsOnly
        pendingLogExportErrorsOnly = false
        if (uri == null) return@registerForActivityResult
        showToast(if (errorsOnly) "Exporting error logs…" else "Exporting debug logs…")
        runIoTask {
            val stateSnapshot = stateHolder.awaitLoadedSnapshot()
            val result = runCatching {
                val report = DebugLogExporter.buildDebugReport(
                    context = this,
                    state = stateSnapshot,
                    appWidgetManager = appWidgetManager,
                    errorsOnly = errorsOnly
                )
                contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(report.toByteArray(Charsets.UTF_8))
                    out.flush()
                } ?: error("Could not open destination file")
            }
            runOnUiThread {
                if (isDestroyed || isFinishing) return@runOnUiThread
                result.onSuccess {
                    showToast(if (errorsOnly) "Error logs saved" else "Debug logs saved")
                }.onFailure { err ->
                    LauncherLogger.e(ERROR_TAG, "Log export failed (errorsOnly=$errorsOnly)", err)
                    showToast("Log export failed: ${err.localizedMessage ?: "unknown error"}")
                }
            }
        }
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

        val createMsg = "onCreate@${System.identityHashCode(this)} cleanRestart=$cleanRestart savedState=${savedInstanceState != null} orient=${resources.configuration.orientation}"
        appWidgetManager = AppWidgetManager.getInstance(this)
        appWidgetHost = LauncherAppWidgetHost(this, LauncherAppWidgetHost.HOST_ID)
        stateHolder = LauncherStateHolder(
            storage = LauncherStorage(this),
            onDeleteWidgetId = { widgetId ->
                runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
            },
            loadAsync = true,
            onInitialStateLoaded = {
                LauncherLogger.i(LIFECYCLE_TAG, createMsg)
            }
        )
        val appCtx = applicationContext
        runIoTask { NotificationUiRuntimeStore.preloadFromBackground(appCtx) }
        screenOffReceiverRegistered = runCatching {
            ContextCompat.registerReceiver(
                this,
                screenOffReceiver,
                IntentFilter(Intent.ACTION_SCREEN_OFF),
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
                runCatching { reportFullyDrawn() }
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
                themeFontStyle = themeSlice.themeFontStyle,
                surfaceOpacityPercent = themeSlice.surfaceOpacityPercent,
                widgetBlurEnabled = themeSlice.widgetBlurEnabled,
                widgetBlurRadiusDp = themeSlice.widgetBlurRadiusDp,
                widgetBlurVibrancyPercent = themeSlice.widgetBlurVibrancyPercent,
                widgetBlurGrainEnabled = themeSlice.widgetBlurGrainEnabled,
                cornerRadiusDp = themeSlice.cardCornerRadiusDp,
                iconShape = themeSlice.iconShape,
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
                            onRequestAddWidget = ::startWidgetBindFlow,
                            onRequestCreateShortcutActivity = ::launchCreateShortcutActivity,
                            onRequestRebindWidget = ::startSavedWidgetRebind,
                            onOpenWidgetSettings = ::reconfigureWidget
                        ),
                        systemUi = LauncherSystemUiCallbacks(
                            onUpdateSystemBarAppearance = ::updateSystemBarAppearance,
                            onUpdateWindowBackdropBlur = ::updateWindowBackdropBlur,
                            onChangeWallpaper = { LauncherSystemIntentHelper.openWallpaperPicker(this@MainActivity, ::showToast) },
                            onOpenDefaultHomeSettings = { LauncherSystemIntentHelper.openDefaultHomeSettings(this@MainActivity) },
                            onRestartLauncher = ::restartLauncher,
                            onBackupLayout = ::startBackupExport,
                            onRestoreLayout = ::startBackupImport,
                            onExportDebugLogs = ::startDebugLogExport,
                            onExportErrorLogs = ::startErrorLogExport,
                            onClearCrashLog = ::clearSavedCrashLog
                        ),
                        apps = LauncherAppCallbacks(
                            onLaunchApp = ::launchApp,
                            onLaunchShortcut = { shortcut ->
                                val pkg = shortcut.shortcutInfo.`package`
                                val launchBlock = {
                                    if (!AppRepository.launchShortcut(this@MainActivity, shortcut)) {
                                        showToast("Unable to open shortcut")
                                    }
                                }
                                runIfPackageUnlocked(pkg, shortcut.label, launchBlock)
                            },
                            onLaunchPinnedShortcut = { pinned ->
                                if (!LauncherBuiltinShortcuts.isBuiltin(pinned)) {
                                    val launchBlock = {
                                        if (!AppRepository.launchPinnedShortcut(this@MainActivity, pinned)) {
                                            showToast("Unable to open shortcut")
                                        }
                                    }
                                    runIfPackageUnlocked(pinned.packageName, pinned.label, launchBlock)
                                }
                            },
                            onDismissSystemPinRequest = { pendingSystemPinRequest = null },
                            onAcceptSystemPinRequest = ::acceptSystemPinRequest,
                            onOpenAppInfo = { LauncherSystemIntentHelper.openAppInfo(this@MainActivity, it) },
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
                            onRequestCallPhonePermission = {
                                callPhonePermissionLauncher.launch(Manifest.permission.CALL_PHONE)
                            },
                            onRequestCreateContact = ::launchCreateContact,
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
                            onLaunchContactDynamicAction = ::launchContactDynamicAction,
                            onOpenCalendarEvent = { LauncherSystemIntentHelper.openCalendarEvent(this@MainActivity, it, ::showToast) },
                            onOpenCalendarApp = { LauncherSystemIntentHelper.openCalendarApp(this@MainActivity, ::showToast) },
                            onOpenWeatherDetails = { LauncherSystemIntentHelper.openWeatherDetails(this@MainActivity, it, ::showToast) }
                        ),
                        notifications = LauncherNotificationCallbacks(
                            onOpenNotificationAccessSettings = { LauncherSystemIntentHelper.openNotificationAccessSettings(this@MainActivity, ::showToast) },
                            onOpenAccessibilitySettings = { LauncherSystemIntentHelper.openAccessibilitySettings(this@MainActivity, ::showToast) },
                            onRequestWallpaperBlurPermission = ::openWallpaperBlurPermissionSettings,
                            onOpenNotification = ::openNotificationContent,
                            onTriggerNotificationAction = ::triggerNotificationAction,
                            onSendDirectReply = ::sendDirectReply
                        ),
                        securityAndGestures = LauncherSecurityAndGestureCallbacks(
                            onLockScreen = ::performLockScreen,
                            onPullNotifications = ::performPullNotifications,
                            onPullStatusBar = ::performPullStatusBar,
                            onOpenRecents = ::performOpenRecents,
                            onAuthenticateUser = ::authenticateDeviceUser,
                            onToggleProfileQuietMode = ::toggleProfileQuietMode,
                            onOpenPrivateSpaceSettings = ::openPrivateSpaceSettings,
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
                    homeButtonPressTick = homeButtonPressTick
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        isActivityStarted = true
        runCatching { appWidgetHost.startListening() }.onFailure { err ->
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
        ContactsRepository.invalidateSearchCache()
        stateHolder.reloadFromStorage()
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
        stateHolder.flushPendingSave()
        val pm = getSystemService(PowerManager::class.java)
        val km = getSystemService(KeyguardManager::class.java)
        if (pm?.isInteractive == false || km?.isKeyguardLocked == true) {
            AppLockSessionStore.lockAllNow()
        }
        super.onStop()
        runCatching { appWidgetHost.stopListening() }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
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
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            ContactsRepository.clearMemoryCaches()
            WeatherRepository.clearMemoryCaches()
            AppRepository.invalidateShortcutSearchCache()
        }
        if (level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE) {
            WallpaperBlurRepository.invalidateCache()
            AppRepository.clearRenderedIconCache()
        }
    }

    override fun onDestroy() {
        val destroyMsg = "onDestroy@${System.identityHashCode(this)} finishing=$isFinishing changingConfigs=$isChangingConfigurations"
        LauncherLogger.i(LIFECYCLE_TAG, destroyMsg)
        if (screenOffReceiverRegistered) {
            screenOffReceiverRegistered = false
            runCatching { unregisterReceiver(screenOffReceiver) }
        }
        if (isFinishing) {
            WeatherRepository.cancelInFlightFetches()
        }
        deviceAuthHelper.cancelAndClear()
        cleanupPendingWidget()
        stateHolder.shutdown()
        activityIoScope.cancel()
        super.onDestroy()
    }

    private fun handleIncomingPinIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action
        if (
            action != LauncherApps.ACTION_CONFIRM_PIN_SHORTCUT &&
            action != LauncherApps.ACTION_CONFIRM_PIN_APPWIDGET
        ) {
            return
        }
        val launcherApps = getSystemService(LauncherApps::class.java) ?: return
        val request = runCatching { launcherApps.getPinItemRequest(intent) }.getOrNull() ?: return
        if (request.isValid) {
            pendingSystemPinRequest = request
        }
    }

    private fun acceptSystemPinRequest(
        request: LauncherApps.PinItemRequest,
        destination: PinDestination
    ) {
        pendingSystemPinRequest = null
        if (!request.isValid) {
            showToast("Pin request expired")
            return
        }

        when (request.requestType) {
            LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT -> {
                val info = request.shortcutInfo ?: return
                val accepted = runCatching { request.accept() }.onFailure { err ->
                    LauncherLogger.e(ERROR_TAG, "PinItemRequest.accept() failed for shortcut ${info.`package`}/${info.id}", err)
                }.getOrDefault(false)
                if (!accepted) {
                    showToast("Unable to pin shortcut")
                    return
                }
                val pinned = AppRepository.buildPinnedShortcutFromShortcutInfo(this, info)
                commitPinnedShortcut(pinned, destination)
                stateHolder.hydrateShortcutIconAsync(this, info)
                val appCtx = applicationContext
                val pkg = pinned.packageName
                val ids = stateHolder.referencedLauncherShortcutIdsForPackage(pkg)
                runIoTask {
                    AppRepository.syncSystemPinnedShortcutsForPackage(appCtx, pkg, ids)
                }
            }

            LauncherApps.PinItemRequest.REQUEST_TYPE_APPWIDGET -> {
                val providerInfo = request.getAppWidgetProviderInfo(this) ?: return
                val widgetId = appWidgetHost.allocateAppWidgetId()
                val extras = Bundle().apply {
                    putInt(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                }
                val accepted = runCatching { request.accept(extras) }.onFailure { err ->
                    LauncherLogger.e(ERROR_TAG, "PinItemRequest.accept() failed for widget ${providerInfo.provider}", err)
                }.getOrDefault(false)
                if (!accepted) {
                    runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
                    showToast("Unable to add widget")
                    return
                }
                val metrics = WidgetRepository.computeDefaultMetrics(
                    info = providerInfo,
                    density = resources.displayMetrics.density
                )
                val providerComp = providerInfo.provider.flattenToString()
                val widgetDest = when (destination) {
                    is PinDestination.HomePageTarget -> WidgetDestination.HomePageTarget(destination.pageIndex)
                    is PinDestination.FolderTarget -> WidgetDestination.FolderTarget(destination.folderId)
                    PinDestination.DrawerTarget,
                    is PinDestination.GestureTarget -> WidgetDestination.HomePageTarget(stateHolder.state.safePrimaryPageIndex)
                }
                commitWidget(
                    widgetId = widgetId,
                    heightDp = metrics.defaultHeightDp,
                    colSpan = metrics.defaultColSpan,
                    rowSpan = metrics.defaultRowSpan,
                    destination = widgetDest,
                    providerComponent = providerComp
                )
            }
        }
    }

    @Deprecated("Required for AppWidgetHost.startAppWidgetConfigureActivityForResult")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CONFIGURE_WIDGET) {
            val resultWidgetId = data?.getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID
            ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
            val hadPendingMeta = pendingWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID
            val widgetId = if (hadPendingMeta) pendingWidgetId else resultWidgetId
            val heightDp = pendingWidgetHeightDp
            val colSpan = pendingWidgetColSpan
            val rowSpan = pendingWidgetRowSpan
            val destination = pendingWidgetDestination
            val providerComp = pendingProviderInfo?.provider?.flattenToString()
            clearPendingReferences()
            if (resultCode == RESULT_OK && hadPendingMeta && widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                commitWidget(widgetId, heightDp, colSpan, rowSpan, destination, providerComp)
            } else if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
            }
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
            window.isStatusBarContrastEnforced = false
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
        runCatching {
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

    private fun reconfigureWidget(appWidgetId: Int) {
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
        val info = appWidgetManager.getAppWidgetInfo(appWidgetId)
        if (info?.configure == null) {
            showToast("This widget has no settings")
            return
        }
        runCatching {
            appWidgetHost.startAppWidgetConfigureActivityForResult(
                this,
                appWidgetId,
                0,
                REQUEST_RECONFIGURE_WIDGET,
                PendingIntentCompat.buildBackgroundStartOptions()
            )
        }.onFailure { err ->
            LauncherLogger.e(ERROR_TAG, "Failed to open widget settings for widgetId=$appWidgetId", err)
            showToast("Unable to open widget settings")
        }
    }

    private fun startSavedWidgetRebind(providerComponent: String, destination: WidgetDestination) {
        val targetComp = ComponentName.unflattenFromString(providerComponent)
        val info = appWidgetManager.installedProviders.firstOrNull { it.provider == targetComp }
        if (info == null) {
            showToast("Widget app is not installed on this device")
            return
        }
        val metrics = WidgetRepository.computeDefaultMetrics(
            info = info,
            density = resources.displayMetrics.density
        )
        val item = WidgetProviderItem(
            providerInfo = info,
            label = info.loadLabel(packageManager),
            appName = info.provider.packageName,
            defaultHeightDp = metrics.defaultHeightDp,
            defaultColSpan = metrics.defaultColSpan,
            defaultRowSpan = metrics.defaultRowSpan,
            preview = null
        )
        startWidgetBindFlow(item, destination)
    }

    private fun startWidgetBindFlow(item: WidgetProviderItem, destination: WidgetDestination) {
        cleanupPendingWidget()
        val widgetId = appWidgetHost.allocateAppWidgetId()
        pendingWidgetId = widgetId
        pendingProviderInfo = item.providerInfo
        pendingWidgetHeightDp = item.defaultHeightDp
        pendingWidgetColSpan = item.defaultColSpan
        pendingWidgetRowSpan = item.defaultRowSpan
        pendingWidgetDestination = destination

        val allowed = appWidgetManager.bindAppWidgetIdIfAllowed(
            widgetId,
            item.providerInfo.provider
        )
        if (allowed) {
            configureOrCompleteWidget(
                widgetId = widgetId,
                providerInfo = item.providerInfo,
                heightDp = item.defaultHeightDp,
                colSpan = item.defaultColSpan,
                rowSpan = item.defaultRowSpan,
                destination = destination
            )
        } else {
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, item.providerInfo.provider)
            }
            runCatching {
                bindWidgetLauncher.launch(intent)
            }.onFailure { err ->
                LauncherLogger.e(ERROR_TAG, "Failed to launch ACTION_APPWIDGET_BIND for ${item.providerInfo.provider}", err)
                cleanupPendingWidget()
                showToast("Unable to bind widget")
            }
        }
    }

    private fun configureOrCompleteWidget(
        widgetId: Int,
        providerInfo: AppWidgetProviderInfo,
        heightDp: Int,
        colSpan: Int,
        rowSpan: Int,
        destination: WidgetDestination
    ) {
        val isConfigOptional = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            (providerInfo.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL) != 0
        } else {
            false
        }
        val providerComp = providerInfo.provider.flattenToString()

        if (providerInfo.configure != null && !isConfigOptional) {
            runCatching {
                appWidgetHost.startAppWidgetConfigureActivityForResult(
                    this,
                    widgetId,
                    0,
                    REQUEST_CONFIGURE_WIDGET,
                    PendingIntentCompat.buildBackgroundStartOptions()
                )
            }.onFailure { err ->
                LauncherLogger.w(ERROR_TAG, "Widget configure activity failed for $providerComp; committing widget anyway", err)
                clearPendingReferences()
                commitWidget(widgetId, heightDp, colSpan, rowSpan, destination, providerComp)
            }
        } else {
            clearPendingReferences()
            commitWidget(widgetId, heightDp, colSpan, rowSpan, destination, providerComp)
        }
    }

    private fun commitWidget(
        widgetId: Int,
        heightDp: Int,
        colSpan: Int,
        rowSpan: Int,
        destination: WidgetDestination,
        providerComponent: String?
    ) {
        LauncherLogger.i(
            ERROR_TAG,
            "commitWidget id=$widgetId dest=${destination::class.simpleName} span=${colSpan}x${rowSpan} h=${heightDp}dp provider=${providerComponent ?: "unknown"}"
        )
        when (destination) {
            is WidgetDestination.HomePageTarget -> {
                stateHolder.addWidgetToHome(
                    appWidgetId = widgetId,
                    colSpanFullCells = colSpan,
                    rowSpanFullCells = rowSpan,
                    pageIndex = destination.pageIndex,
                    providerComponent = providerComponent
                )
                showToast("Widget added to Home")
            }
            is WidgetDestination.FolderTarget -> {
                val added = stateHolder.addWidgetToFolder(
                    folderId = destination.folderId,
                    appWidgetId = widgetId,
                    heightDp = heightDp,
                    providerComponent = providerComponent
                )
                if (!added) {
                    runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
                } else {
                    val folderName = stateHolder.state.folders[destination.folderId]?.name ?: "folder"
                    showToast("Widget added to $folderName")
                }
            }
            is WidgetDestination.RebindHomeWidget -> {
                val rebound = stateHolder.updateBoundHomeWidgetId(
                    itemId = destination.itemId,
                    newAppWidgetId = widgetId,
                    providerComponent = providerComponent
                )
                if (!rebound) {
                    runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
                } else {
                    showToast("Widget restored")
                }
            }

            is WidgetDestination.SmartHubContainerTarget -> {
                val info = appWidgetManager.getAppWidgetInfo(widgetId)
                val widgetLabel = runCatching { info?.loadLabel(packageManager)?.trim() }.getOrNull()
                    ?.takeIf { it.isNotEmpty() }
                    ?: providerComponent?.substringAfterLast('/')?.substringAfterLast('.')
                    ?: "Widget"
                val added = stateHolder.addWidgetSlotToSmartHubContainer(
                    containerId = destination.containerId,
                    label = widgetLabel,
                    appWidgetId = widgetId,
                    heightDp = heightDp,
                    providerComponent = providerComponent
                )
                if (!added) {
                    runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
                } else {
                    val containerTitle = stateHolder.state.smartHubWidgets
                        .firstOrNull { it.id == destination.containerId }?.title ?: "widget container"
                    showToast("Added '$widgetLabel' to $containerTitle")
                }
            }
            is WidgetDestination.SmartHubDirectWidgetTarget -> {
                val info = appWidgetManager.getAppWidgetInfo(widgetId)
                val widgetLabel = runCatching { info?.loadLabel(packageManager)?.trim() }.getOrNull()
                    ?.takeIf { it.isNotEmpty() }
                    ?: providerComponent?.substringAfterLast('/')?.substringAfterLast('.')
                    ?: "Widget"
                val created = stateHolder.addDirectWidgetToSmartHub(
                    label = widgetLabel,
                    appWidgetId = widgetId,
                    heightDp = heightDp,
                    providerComponent = providerComponent,
                    targetHubId = destination.targetHubId
                )
                if (created == null) {
                    runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
                } else {
                    showToast("Added '${created.title}' to Smart Hub")
                }
            }
            is WidgetDestination.RebindFolderWidget -> {
                val rebound = stateHolder.updateBoundFolderWidgetId(
                    folderId = destination.folderId,
                    folderWidgetId = destination.folderWidgetId,
                    newAppWidgetId = widgetId,
                    providerComponent = providerComponent
                )
                if (!rebound) {
                    runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
                } else {
                    showToast("Folder widget restored")
                }
            }
            is WidgetDestination.RebindSmartHubWidget -> {
                val rebound = stateHolder.updateBoundSmartHubWidgetSlotId(
                    hubWidgetId = destination.hubWidgetId,
                    slotId = destination.slotId,
                    newAppWidgetId = widgetId,
                    providerComponent = providerComponent
                )
                if (!rebound) {
                    runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
                } else {
                    showToast("Smart Hub widget restored")
                }
            }
            is WidgetDestination.PopupWidgetShortcutTarget -> {
                val info = appWidgetManager.getAppWidgetInfo(widgetId)
                val widgetLabel = runCatching { info?.loadLabel(packageManager)?.trim() }.getOrNull()
                    ?.takeIf { it.isNotEmpty() }
                    ?: providerComponent?.substringAfterLast('/')?.substringAfterLast('.')
                    ?: "Popup Widget"
                val pkg = info?.provider?.packageName
                    ?: providerComponent?.substringBefore('/')
                val iconDrawable = runCatching {
                    info?.loadIcon(this, DisplayMetrics.DENSITY_HIGH)
                }.getOrNull() ?: pkg?.let { p ->
                    runCatching { packageManager.getApplicationIcon(p) }.getOrNull()
                }
                val iconBase64 = iconDrawable?.let { AppRepository.drawableToBase64Png(it, 144) }
                val popupSc = LauncherBuiltinShortcuts.popupWidgetShortcut(
                    label = widgetLabel,
                    appWidgetId = widgetId,
                    providerComponent = providerComponent,
                    heightDp = heightDp.coerceIn(
                        LauncherBuiltinShortcuts.MIN_POPUP_WIDGET_HEIGHT_DP,
                        LauncherBuiltinShortcuts.MAX_POPUP_WIDGET_HEIGHT_DP
                    ),
                    iconBase64 = iconBase64
                )
                if (!commitPinnedShortcut(popupSc, destination.pinDestination, itemKind = "Popup widget")) {
                    runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
                }
            }
            is WidgetDestination.RebindPopupWidgetShortcut -> {
                val rebound = stateHolder.updateBoundPopupWidgetShortcutId(
                    shortcutId = destination.shortcutId,
                    newAppWidgetId = widgetId,
                    providerComponent = providerComponent
                )
                if (!rebound) {
                    runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
                } else {
                    showToast("Popup widget restored")
                }
            }
        }
    }

    private fun commitPinnedShortcut(
        shortcut: PinnedShortcut,
        destination: PinDestination,
        itemKind: String = "Shortcut"
    ): Boolean = when (destination) {
        is PinDestination.HomePageTarget -> {
            stateHolder.addPinnedShortcutToHome(shortcut, destination.pageIndex)
            showToast("$itemKind '${shortcut.label}' added to Page ${destination.pageIndex + 1}")
            true
        }
        is PinDestination.FolderTarget -> {
            val ok = stateHolder.addPinnedShortcutToFolder(shortcut, destination.folderId)
            if (ok) {
                val fName = stateHolder.state.folders[destination.folderId]?.name ?: "folder"
                showToast("$itemKind '${shortcut.label}' added to $fName")
            }
            ok
        }
        PinDestination.DrawerTarget -> {
            val added = stateHolder.addPinnedShortcutToDrawer(shortcut)
            showToast(
                if (added) "$itemKind '${shortcut.label}' added to App Drawer"
                else "'${shortcut.label}' is already in App Drawer"
            )
            true
        }
        is PinDestination.GestureTarget -> {
            stateHolder.assignPinnedShortcutToGesture(destination.slot, shortcut)
            showToast("$itemKind '${shortcut.label}' set for ${destination.slot.label}")
            true
        }
    }

    private fun cleanupPendingWidget() {
        val widgetId = pendingWidgetId
        clearPendingReferences()
        if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
        }
    }

    private fun clearPendingReferences() {
        pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
        pendingProviderInfo = null
    }

    private fun launchCreateShortcutActivity(
        item: CreateShortcutActivityItem,
        destination: PinDestination
    ) {
        pendingCreateShortcutDestination = destination
        pendingCreateShortcutPackage = item.packageName
        val intent = Intent(Intent.ACTION_CREATE_SHORTCUT).apply {
            component = ComponentName(item.packageName, item.activityName)
        }
        runCatching {
            createShortcutLauncher.launch(intent)
        }.onFailure { err ->
            LauncherLogger.e(ERROR_TAG, "Failed to open shortcut creator ${item.packageName}/${item.activityName}", err)
            showToast("Unable to open shortcut creator")
        }
    }

    private fun launchApp(app: AppInfo) {
        val liveState = stateHolder.state
        val timeoutSec = liveState.settings.appLockTimeoutSeconds
        if (
            liveState.isAppLocked(app.key) &&
            !AppLockSessionStore.isAppUnlocked(app.key, timeoutSec) &&
            !AppLockSessionStore.isPackageUnlocked(app.packageName, timeoutSec)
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
                LauncherSystemIntentHelper.launchAppDirect(this, app, ::showToast)
            }
            return
        }
        LauncherSystemIntentHelper.launchAppDirect(this, app, ::showToast)
    }

    private fun toggleProfileQuietMode(serialNumber: Long, enableQuietMode: Boolean) {
        if (!UserProfileRepository.requestQuietMode(this, serialNumber, enableQuietMode)) {
            showToast(
                if (enableQuietMode) "Unable to pause or lock profile"
                else "Unable to unlock or resume profile"
            )
        }
    }

    private fun openPrivateSpaceSettings() {
        if (!UserProfileRepository.openPrivateSpaceSettings(this)) {
            showToast("Unable to open Private Space settings")
        }
    }

    private fun runIfPackageUnlocked(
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

    private fun authenticateDeviceUser(
        title: String,
        subtitle: String,
        onSuccess: () -> Unit
    ) = deviceAuthHelper.authenticate(title, subtitle, onSuccess)

    private fun restartLauncher() {
        LauncherLogger.i(ERROR_TAG, "User triggered launcher restart")
        clearSavedStateOnNextCreate = true
        showToast("Restarting launcher…")
        NotificationHub.refresh()
        window.decorView.post {
            recreate()
        }
    }

    private fun startBackupExport(includeApiKeys: Boolean = false) {
        pendingBackupIncludeApiKeys = includeApiKeys
        val stamp = BACKUP_STAMP_FORMATTER.format(LocalDateTime.now())
        runCatching {
            backupDocumentLauncher.launch("minimal-launcher-backup-$stamp.json")
        }.onFailure {
            pendingBackupIncludeApiKeys = false
            showToast("Unable to open file picker")
        }
    }

    private fun startBackupImport() {
        val launchPicker = {
            runCatching {
                restoreDocumentLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            }.onFailure {
                showToast("Unable to open file picker")
            }
            Unit
        }
        val live = stateHolder.state
        if (live.lockedAppKeys.isNotEmpty() || live.settings.lockHiddenItemsVault) {
            authenticateDeviceUser(
                title = "Verify to Restore Backup",
                subtitle = "Confirm identity before replacing locked app and vault settings",
                onSuccess = launchPicker
            )
        } else {
            launchPicker()
        }
    }

    private fun startDebugLogExport() {
        pendingLogExportErrorsOnly = false
        val stamp = LOG_STAMP_FORMATTER.format(LocalDateTime.now())
        runCatching {
            exportLogsDocumentLauncher.launch("minimal-launcher-logs-$stamp.txt")
        }.onFailure {
            showToast("Unable to open file picker")
        }
    }

    private fun startErrorLogExport() {
        pendingLogExportErrorsOnly = true
        val stamp = LOG_STAMP_FORMATTER.format(LocalDateTime.now())
        runCatching {
            exportLogsDocumentLauncher.launch("minimal-launcher-errors-$stamp.txt")
        }.onFailure {
            pendingLogExportErrorsOnly = false
            showToast("Unable to open file picker")
        }
    }

    private fun clearSavedCrashLog() {
        val appCtx = applicationContext
        runIoTask {
            val (crashCleared, logsCleared) = DebugLogExporter.clearSavedCrashAndErrorLogs(appCtx)
            val msg = when {
                crashCleared && logsCleared -> "Saved crash & launcher logs cleared"
                crashCleared -> "Saved crash log cleared"
                logsCleared -> "Saved launcher logs cleared"
                else -> "No saved logs to clear"
            }
            runOnUiThread {
                if (!isDestroyed && !isFinishing) {
                    showToast(msg)
                }
            }
        }
    }

    private fun launchCreateContact(destination: PinDestination?) {
        pendingCreateContactDestination = destination
        val intent = Intent(Intent.ACTION_INSERT, ContactsContract.Contacts.CONTENT_URI).apply {
            putExtra("finishActivityOnSaveCompleted", true)
        }
        runCatching {
            createContactLauncher.launch(intent)
        }.onFailure {
            pendingCreateContactDestination = null
            showToast("No contacts app found")
        }
    }

    private fun launchContactDynamicAction(action: ContactDynamicAction) {
        runIfPackageUnlocked(action.packageName, action.appName.ifBlank { action.packageName }) {
            if (!ContactsRepository.launchContactDynamicAction(this, action)) {
                showToast("Unable to open ${action.appName}")
            }
        }
    }

    private fun openWallpaperBlurPermissionSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (Environment.isExternalStorageManager()) {
                themeConfigTick++
                return
            }
            LauncherSystemIntentHelper.openAllFilesAccessSettings(this, ::showToast)
        } else {
            storagePermissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    private fun sendPendingIntentCompat(
        pendingIntent: PendingIntent,
        fillInIntent: Intent? = null
    ) {
        PendingIntentCompat.send(
            pendingIntent = pendingIntent,
            context = this,
            fillInIntent = fillInIntent
        )
    }

    private fun openNotificationContent(item: ActiveNotificationItem) {
        runIfPackageUnlocked(item.packageName, item.appName.ifBlank { item.packageName }) {
            openNotificationContentDirect(item)
        }
    }

    private fun openNotificationContentDirect(item: ActiveNotificationItem) {
        val pending = item.contentIntent
        if (pending != null) {
            runCatching { sendPendingIntentCompat(pending) }.onFailure { err ->
                LauncherLogger.w(ERROR_TAG, "Notification contentIntent failed for ${item.packageName}; falling back to launch intent", err)
                val launch = packageManager.getLaunchIntentForPackage(item.packageName)
                if (launch != null) runCatching { startActivity(launch) }
            }
        } else {
            val launch = packageManager.getLaunchIntentForPackage(item.packageName)
            if (launch != null) runCatching { startActivity(launch) }
        }
    }

    private fun triggerNotificationAction(
        item: ActiveNotificationItem,
        action: NotificationActionItem
    ) {
        if (action.hasRemoteInput) {
            openNotificationContent(item)
            return
        }
        runIfPackageUnlocked(item.packageName, item.appName.ifBlank { item.packageName }) {
            runCatching {
                sendPendingIntentCompat(action.actionIntent)
            }.onSuccess {
                window.decorView.postDelayed({ NotificationHub.refresh() }, 350L)
            }.onFailure { err ->
                LauncherLogger.w(ERROR_TAG, "Notification action '${action.title}' failed for ${item.packageName}", err)
                openNotificationContentDirect(item)
            }
        }
    }

    private fun sendDirectReply(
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
            runCatching {
                sendPendingIntentCompat(action.actionIntent, fillInIntent)
            }.onSuccess {
                showToast("Reply sent")
                window.decorView.postDelayed({ NotificationHub.refresh() }, 450L)
            }.onFailure { err ->
                LauncherLogger.e(ERROR_TAG, "Direct reply failed for ${item.packageName}", err)
                showToast("Unable to send reply directly; opening app")
                openNotificationContentDirect(item)
            }
        }
    }

    private fun handleAccessibilityActionResult(result: LockScreenResult, unsupportedMsg: String) {
        when (result) {
            LockScreenResult.LOCKED -> Unit
            LockScreenResult.NEEDS_PERMISSION -> {
                showToast("Enable 'Minimal Launcher' in Accessibility settings")
                LauncherSystemIntentHelper.openAccessibilitySettings(this, ::showToast)
            }
            LockScreenResult.UNSUPPORTED_ANDROID_VERSION -> {
                showToast(unsupportedMsg)
            }
        }
    }

    private fun performLockScreen() {
        handleAccessibilityActionResult(
            LauncherAccessibilityService.lockScreen(),
            "Lock screen via Accessibility requires Android 9+"
        )
    }

    private fun performPullNotifications() {
        handleAccessibilityActionResult(
            LauncherAccessibilityService.pullNotifications(),
            "Notification shade action unsupported on this Android version"
        )
    }

    private fun performPullStatusBar() {
        handleAccessibilityActionResult(
            LauncherAccessibilityService.pullStatusBar(),
            "Quick Settings action unsupported on this Android version"
        )
    }

    private fun performOpenRecents() {
        handleAccessibilityActionResult(
            LauncherAccessibilityService.openRecents(),
            "Recents action unsupported on this Android version"
        )
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val LIFECYCLE_TAG = "LauncherLifecycle"
        private const val ERROR_TAG = "MainActivity"
        private const val MAX_BACKUP_FILE_BYTES = 16 * 1024 * 1024
        private const val REQUEST_CONFIGURE_WIDGET = 4001
        private const val REQUEST_RECONFIGURE_WIDGET = 4002
        private val BACKUP_STAMP_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")
        private val LOG_STAMP_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")

        @Volatile
        private var clearSavedStateOnNextCreate: Boolean = false
    }
}
