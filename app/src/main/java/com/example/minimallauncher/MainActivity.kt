package com.example.minimallauncher

import android.Manifest
import android.app.ActivityOptions
import android.app.PendingIntent
import android.app.RemoteInput
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.util.Base64
import android.util.DisplayMetrics
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.example.minimallauncher.data.AppRepository
import com.example.minimallauncher.data.CalendarRepository
import com.example.minimallauncher.data.ContactsRepository
import com.example.minimallauncher.data.UpcomingCalendarEvent
import com.example.minimallauncher.data.WeatherRepository
import com.example.minimallauncher.data.WeatherUiState
import com.example.minimallauncher.data.LauncherStateHolder
import com.example.minimallauncher.data.LauncherStorage
import com.example.minimallauncher.data.toImageBitmap
import com.example.minimallauncher.data.toShapedIconBitmap
import com.example.minimallauncher.model.ActiveDrag
import com.example.minimallauncher.model.AppInfo
import com.example.minimallauncher.model.AppShortcutItem
import com.example.minimallauncher.model.CachedContact
import com.example.minimallauncher.model.ContactInfo
import com.example.minimallauncher.model.AvailableAppShortcutItem
import com.example.minimallauncher.model.CreateShortcutActivityItem
import com.example.minimallauncher.model.DragPayload
import com.example.minimallauncher.model.FolderLocation
import com.example.minimallauncher.model.FolderWidget
import com.example.minimallauncher.model.GridCell
import com.example.minimallauncher.model.GridRect
import com.example.minimallauncher.model.HomeGridConfig
import com.example.minimallauncher.model.HomeItem
import com.example.minimallauncher.model.HoverTarget
import com.example.minimallauncher.model.LauncherState
import com.example.minimallauncher.model.MostUsedKeys
import com.example.minimallauncher.model.PinDestination
import com.example.minimallauncher.model.PinnedShortcut
import com.example.minimallauncher.model.RecentSearchItem
import com.example.minimallauncher.model.SmartFolders
import com.example.minimallauncher.model.WidgetDestination
import com.example.minimallauncher.model.WidgetProviderItem
import com.example.minimallauncher.ui.components.AppLongPressMenuOverlay
import com.example.minimallauncher.ui.components.ConfirmExternalPinDialog
import com.example.minimallauncher.ui.components.ContactOptionsOverlay
import com.example.minimallauncher.ui.components.ContactPickerDialog
import com.example.minimallauncher.ui.components.CreateOrEditFolderAppsDialog
import com.example.minimallauncher.ui.components.DragFloatingPreview
import com.example.minimallauncher.ui.components.FolderOpenOverlay
import com.example.minimallauncher.ui.components.FolderOptionsOverlay
import com.example.minimallauncher.ui.components.HomeBackgroundMenuDialog
import com.example.minimallauncher.service.ActiveNotificationItem
import com.example.minimallauncher.service.LauncherAccessibilityService
import com.example.minimallauncher.service.LegacyPinShortcutHub
import com.example.minimallauncher.service.LegacyShortcutRequest
import com.example.minimallauncher.service.LockScreenResult
import com.example.minimallauncher.service.NotificationActionItem
import com.example.minimallauncher.service.NotificationHub
import com.example.minimallauncher.service.NotificationRuleEngine
import com.example.minimallauncher.ui.components.LauncherSettingsDialog
import com.example.minimallauncher.ui.components.NotificationRuleEditorDialog
import com.example.minimallauncher.ui.components.NotificationRuleEditorSeed
import com.example.minimallauncher.ui.components.NotificationRulesDialog
import com.example.minimallauncher.ui.components.LockShortcutOptionsOverlay
import com.example.minimallauncher.ui.components.PinnedShortcutOptionsOverlay
import com.example.minimallauncher.ui.components.PickFolderForWidgetDialog
import com.example.minimallauncher.ui.components.RenameFolderDialog
import com.example.minimallauncher.ui.components.ShortcutPickerDialog
import com.example.minimallauncher.ui.components.WeatherConfigDialog
import com.example.minimallauncher.ui.components.WidgetPickerDialog
import com.example.minimallauncher.ui.screens.AppDrawerOverlay
import com.example.minimallauncher.ui.screens.HomeScreen
import com.example.minimallauncher.ui.theme.LocalLauncherPalette
import com.example.minimallauncher.ui.theme.MinimalLauncherTheme
import com.example.minimallauncher.widget.LauncherAppWidgetHost
import com.example.minimallauncher.widget.WidgetRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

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
    private var permissionTick by mutableIntStateOf(0)
    private var isActivityStarted by mutableStateOf(false)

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
        val data = result.data
        if (result.resultCode == RESULT_OK && data != null) {
            val pinned = AppRepository.buildPinnedShortcutFromCreateResult(
                context = this,
                resultData = data,
                fallbackPackage = pendingCreateShortcutPackage
            )
            if (pinned != null) {
                when (val dest = pendingCreateShortcutDestination) {
                    is PinDestination.HomePageTarget -> {
                        stateHolder.addPinnedShortcutToHome(pinned, dest.pageIndex)
                        showToast("Shortcut '${pinned.label}' added to Home")
                    }
                    is PinDestination.FolderTarget -> {
                        stateHolder.addPinnedShortcutToFolder(pinned, dest.folderId)
                        val fName = stateHolder.state.folders[dest.folderId]?.name ?: "folder"
                        showToast("Shortcut '${pinned.label}' added to $fName")
                    }
                    PinDestination.DrawerTarget -> {
                        stateHolder.addPinnedShortcutToDrawer(pinned)
                        showToast("Shortcut '${pinned.label}' added to App Drawer")
                    }
                }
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
            cleanupPendingWidget()
        }
    }

    private val backupDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        runCatching {
            val json = stateHolder.exportBackupJson { widgetId ->
                appWidgetManager.getAppWidgetInfo(widgetId)?.provider?.flattenToString()
            }
            contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Could not open destination file")
        }.onSuccess {
            showToast("Backup saved")
        }.onFailure { err ->
            showToast("Backup failed: ${err.localizedMessage ?: "unknown error"}")
        }
    }

    private val restoreDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        runCatching {
            contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: error("Could not read selected file")
        }.onSuccess { rawJson ->
            val installedProviders = appWidgetManager.installedProviders
                .map { it.provider.flattenToString() }
                .toSet()
            stateHolder.restoreFromBackupJson(
                rawJson = rawJson,
                isWidgetBound = { widgetId -> appWidgetManager.getAppWidgetInfo(widgetId) != null },
                isProviderInstalled = { comp -> comp in installedProviders }
            ).onSuccess { summary ->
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
                showToast("Restore failed: ${err.localizedMessage ?: "invalid backup"}")
            }
        }.onFailure { err ->
            showToast("Restore failed: ${err.localizedMessage ?: "unable to open file"}")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val cleanRestart = clearSavedStateOnNextCreate
        clearSavedStateOnNextCreate = false
        super.onCreate(if (cleanRestart) null else savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        appWidgetManager = AppWidgetManager.getInstance(this)
        appWidgetHost = LauncherAppWidgetHost(this, LauncherAppWidgetHost.HOST_ID)
        stateHolder = LauncherStateHolder(
            storage = LauncherStorage(this),
            onDeleteWidgetId = { widgetId ->
                runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
            }
        )

        handleIncomingPinIntent(intent)

        setContent {
            val currentSettings = stateHolder.state.settings
            MinimalLauncherTheme(
                themeMode = currentSettings.themeMode,
                wallpaperVariant = currentSettings.wallpaperThemeVariant,
                wallpaperColorSource = currentSettings.wallpaperColorSource,
                themeAccent = currentSettings.themeAccent,
                surfaceOpacityPercent = currentSettings.surfaceOpacityPercent,
                refreshTick = resumeTick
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
                                stateHolder.addContactToDrawer(created)
                                showToast("Contact '${created.displayName}' added to App Drawer")
                            }
                        }
                    }
                }
                val activityCallbacks = remember {
                    LauncherActivityCallbacks(
                        onRequestAddWidget = ::startWidgetBindFlow,
                        onRequestCreateShortcutActivity = ::launchCreateShortcutActivity,
                        onRequestRebindWidget = ::startSavedWidgetRebind,
                        onOpenWidgetSettings = ::reconfigureWidget,
                        onUpdateSystemBarAppearance = ::updateSystemBarAppearance,
                        onLaunchApp = ::launchApp,
                        onLaunchShortcut = { shortcut ->
                            if (!AppRepository.launchShortcut(this@MainActivity, shortcut)) {
                                showToast("Unable to open shortcut")
                            }
                        },
                        onLaunchPinnedShortcut = { pinned ->
                            if (!AppRepository.launchPinnedShortcut(this@MainActivity, pinned)) {
                                showToast("Unable to open shortcut")
                            }
                        },
                        onDismissSystemPinRequest = { pendingSystemPinRequest = null },
                        onAcceptSystemPinRequest = ::acceptSystemPinRequest,
                        onOpenAppInfo = ::openAppInfo,
                        onUninstallApp = ::uninstallApp,
                        onChangeWallpaper = ::openWallpaperPicker,
                        onOpenDefaultHomeSettings = ::openDefaultHomeSettings,
                        onRestartLauncher = ::restartLauncher,
                        onBackupLayout = ::startBackupExport,
                        onRestoreLayout = ::startBackupImport,
                        onRequestLocationPermission = {
                            locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                        },
                        onRequestCalendarPermission = {
                            calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                        },
                        onRequestContactsPermission = {
                            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                        },
                        onRequestCreateContact = ::launchCreateContact,
                        onOpenContact = ::openContactCard,
                        onDialContact = ::dialPhoneNumber,
                        onMessageContact = ::messagePhoneNumber,
                        onOpenCalendarEvent = ::openCalendarEvent,
                        onOpenCalendarApp = ::openCalendarApp,
                        onOpenWeatherDetails = ::openWeatherDetails,
                        onOpenNotificationAccessSettings = ::openNotificationAccessSettings,
                        onOpenAccessibilitySettings = ::openAccessibilitySettings,
                        onOpenNotification = ::openNotificationContent,
                        onTriggerNotificationAction = ::triggerNotificationAction,
                        onSendDirectReply = ::sendDirectReply,
                        onLockScreen = ::performLockScreen,
                        onShowToast = ::showToast
                    )
                }
                LauncherRoot(
                    stateHolder = stateHolder,
                    appWidgetHost = appWidgetHost,
                    appWidgetManager = appWidgetManager,
                    callbacks = activityCallbacks,
                    pendingSystemPinRequest = pendingSystemPinRequest,
                    resumeTick = resumeTick,
                    isActivityStarted = isActivityStarted,
                    permissionTick = permissionTick
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        isActivityStarted = true
        runCatching { appWidgetHost.startListening() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingPinIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        LegacyPinShortcutHub.isActivityActive = true
        stateHolder.reloadFromStorage()
        resumeTick++
        NotificationHub.refresh()
    }

    override fun onPause() {
        LegacyPinShortcutHub.isActivityActive = false
        super.onPause()
    }

    override fun onStop() {
        isActivityStarted = false
        super.onStop()
        runCatching { appWidgetHost.stopListening() }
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
                val accepted = runCatching { request.accept() }.getOrDefault(false)
                if (!accepted) {
                    showToast("Unable to pin shortcut")
                    return
                }
                val pinned = AppRepository.buildPinnedShortcutFromShortcutInfo(this, info)
                when (destination) {
                    is PinDestination.HomePageTarget -> {
                        stateHolder.addPinnedShortcutToHome(pinned, destination.pageIndex)
                        showToast("Shortcut '${pinned.label}' added to Home")
                    }
                    is PinDestination.FolderTarget -> {
                        stateHolder.addPinnedShortcutToFolder(pinned, destination.folderId)
                        val fName = stateHolder.state.folders[destination.folderId]?.name ?: "folder"
                        showToast("Shortcut '${pinned.label}' added to $fName")
                    }
                    PinDestination.DrawerTarget -> {
                        stateHolder.addPinnedShortcutToDrawer(pinned)
                        showToast("Shortcut '${pinned.label}' added to App Drawer")
                    }
                }
                AppRepository.syncSystemPinnedShortcutsForPackage(
                    this,
                    pinned.packageName,
                    stateHolder.referencedLauncherShortcutIdsForPackage(pinned.packageName)
                )
            }

            LauncherApps.PinItemRequest.REQUEST_TYPE_APPWIDGET -> {
                val providerInfo = request.getAppWidgetProviderInfo(this) ?: return
                val widgetId = appWidgetHost.allocateAppWidgetId()
                val extras = Bundle().apply {
                    putInt(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                }
                val accepted = runCatching { request.accept(extras) }.getOrDefault(false)
                if (!accepted) {
                    runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
                    showToast("Unable to add widget")
                    return
                }
                val density = resources.displayMetrics.density
                val minWidthDp = (providerInfo.minWidth / density).coerceAtLeast(60f)
                val minHeightDp = (providerInfo.minHeight / density).coerceAtLeast(60f)
                val heightDp = (minHeightDp.toInt() + 24).coerceIn(110, 320)
                val colSpan = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && providerInfo.targetCellWidth > 0) {
                    providerInfo.targetCellWidth.coerceIn(1, HomeGridConfig.MAX_COLUMNS)
                } else {
                    ceil(minWidthDp / 85.0).toInt().coerceIn(2, HomeGridConfig.DEFAULT_COLUMNS)
                }
                val rowSpan = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && providerInfo.targetCellHeight > 0) {
                    providerInfo.targetCellHeight.coerceIn(1, HomeGridConfig.MAX_ROWS)
                } else {
                    ceil(minHeightDp / 95.0).toInt().coerceIn(1, 4)
                }
                val providerComp = providerInfo.provider.flattenToString()
                val widgetDest = when (destination) {
                    is PinDestination.HomePageTarget -> WidgetDestination.HomePageTarget(destination.pageIndex)
                    is PinDestination.FolderTarget -> WidgetDestination.FolderTarget(destination.folderId)
                    PinDestination.DrawerTarget -> WidgetDestination.HomePageTarget(0)
                }
                commitWidget(widgetId, heightDp, colSpan, rowSpan, widgetDest, providerComp)
            }
        }
    }

    @Deprecated("Required for AppWidgetHost.startAppWidgetConfigureActivityForResult")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CONFIGURE_WIDGET) {
            val widgetId = pendingWidgetId
            val heightDp = pendingWidgetHeightDp
            val colSpan = pendingWidgetColSpan
            val rowSpan = pendingWidgetRowSpan
            val destination = pendingWidgetDestination
            val providerComp = pendingProviderInfo?.provider?.flattenToString()
            clearPendingReferences()
            if (resultCode == RESULT_OK && widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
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
                null
            )
        }.onFailure {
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
        val item = WidgetProviderItem(
            providerInfo = info,
            label = info.loadLabel(packageManager),
            appName = info.provider.packageName,
            defaultHeightDp = 180,
            defaultColSpan = 4,
            defaultRowSpan = 2,
            preview = null
        )
        startWidgetBindFlow(item, destination)
    }

    private fun startWidgetBindFlow(item: WidgetProviderItem, destination: WidgetDestination) {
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
            }.onFailure {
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
                    null
                )
            }.onFailure {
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
        when (destination) {
            is WidgetDestination.HomePageTarget -> {
                stateHolder.addWidgetToHome(
                    appWidgetId = widgetId,
                    heightDp = heightDp,
                    colSpanFullCells = colSpan,
                    rowSpanFullCells = rowSpan,
                    pageIndex = destination.pageIndex,
                    providerComponent = providerComponent
                )
                showToast("Widget added to Home")
            }
            is WidgetDestination.FolderTarget -> {
                stateHolder.addWidgetToFolder(
                    folderId = destination.folderId,
                    appWidgetId = widgetId,
                    heightDp = heightDp,
                    providerComponent = providerComponent
                )
                val folderName = stateHolder.state.folders[destination.folderId]?.name ?: "folder"
                showToast("Widget added to $folderName")
            }
            is WidgetDestination.RebindHomeWidget -> {
                stateHolder.updateBoundHomeWidgetId(
                    itemId = destination.itemId,
                    newAppWidgetId = widgetId,
                    providerComponent = providerComponent
                )
                showToast("Widget restored")
            }
            is WidgetDestination.RebindFolderWidget -> {
                stateHolder.updateBoundFolderWidgetId(
                    folderId = destination.folderId,
                    folderWidgetId = destination.folderWidgetId,
                    newAppWidgetId = widgetId,
                    providerComponent = providerComponent
                )
                showToast("Folder widget restored")
            }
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
        }.onFailure {
            showToast("Unable to open shortcut creator")
        }
    }

    private fun launchApp(app: AppInfo) {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = ComponentName(app.packageName, app.activityName)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        }
        runCatching { startActivity(intent) }
    }

    private fun openAppInfo(app: AppInfo) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", app.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }
    }

    private fun uninstallApp(app: AppInfo) {
        val intent = Intent(Intent.ACTION_DELETE).apply {
            data = Uri.parse("package:${app.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }
    }

    private fun openWallpaperPicker() {
        val intent = Intent(Intent.ACTION_SET_WALLPAPER)
        runCatching {
            startActivity(Intent.createChooser(intent, "Select Wallpaper"))
        }.onFailure {
            showToast("No wallpaper picker found")
        }
    }

    private fun openDefaultHomeSettings() {
        val intent = Intent(Settings.ACTION_HOME_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }.onFailure {
            runCatching {
                startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    private fun restartLauncher() {
        clearSavedStateOnNextCreate = true
        showToast("Restarting launcher…")
        NotificationHub.refresh()
        window.decorView.post {
            recreate()
        }
    }

    private fun startBackupExport() {
        val stamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm").format(LocalDateTime.now())
        runCatching {
            backupDocumentLauncher.launch("minimal-launcher-backup-$stamp.json")
        }.onFailure {
            showToast("Unable to open file picker")
        }
    }

    private fun startBackupImport() {
        runCatching {
            restoreDocumentLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
        }.onFailure {
            showToast("Unable to open file picker")
        }
    }

    private fun openCalendarEvent(event: UpcomingCalendarEvent) {
        val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, event.eventId)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            data = uri
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.beginMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.endMillis)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }.onFailure { openCalendarApp() }
    }

    private fun openCalendarApp() {
        val uri = CalendarContract.CONTENT_URI.buildUpon()
            .appendPath("time")
            .appendPath(System.currentTimeMillis().toString())
            .build()
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }.onFailure {
            showToast("No calendar app found")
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

    private fun openContactCard(contact: CachedContact) {
        val uri = ContactsContract.Contacts.getLookupUri(contact.contactId, contact.lookupKey)
            ?: ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contact.contactId)
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }.onFailure {
            if (!contact.primaryPhone.isNullOrBlank()) {
                dialPhoneNumber(contact.primaryPhone)
            } else {
                showToast("Unable to open contact")
            }
        }
    }

    private fun dialPhoneNumber(phoneNumber: String) {
        val cleaned = phoneNumber.trim()
        if (cleaned.isEmpty()) return
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(cleaned)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }.onFailure {
            showToast("No phone app found")
        }
    }

    private fun messagePhoneNumber(phoneNumber: String) {
        val cleaned = phoneNumber.trim()
        if (cleaned.isEmpty()) return
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(cleaned)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }.onFailure {
            showToast("No messaging app found")
        }
    }

    private fun openWeatherDetails(locationName: String?) {
        val query = if (!locationName.isNullOrBlank() && locationName != "Local Weather") {
            "weather $locationName"
        } else {
            "weather"
        }
        val uri = Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }.onFailure {
            showToast("Unable to open weather forecast")
        }
    }

    private fun openNotificationAccessSettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }.onFailure {
            showToast("Unable to open Notification Access settings")
        }
    }

    private fun openAccessibilitySettings() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }.onFailure {
            showToast("Unable to open Accessibility settings")
        }
    }

    private fun buildPendingIntentOptions(): Bundle? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return null
        val options = ActivityOptions.makeBasic()
        val mode = if (Build.VERSION.SDK_INT >= 36) {
            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE
        } else {
            @Suppress("DEPRECATION")
            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
        }
        options.setPendingIntentBackgroundActivityStartMode(mode)
        return options.toBundle()
    }

    private fun sendPendingIntentCompat(
        pendingIntent: PendingIntent,
        fillInIntent: Intent? = null
    ) {
        val options = buildPendingIntentOptions()
        when {
            fillInIntent != null -> {
                pendingIntent.send(this, 0, fillInIntent, null, null, null, options)
            }
            options != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
                pendingIntent.send(options)
            }
            else -> {
                pendingIntent.send()
            }
        }
    }

    private fun openNotificationContent(item: ActiveNotificationItem) {
        val pending = item.contentIntent
        if (pending != null) {
            runCatching { sendPendingIntentCompat(pending) }.onFailure {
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
        runCatching {
            sendPendingIntentCompat(action.actionIntent)
        }.onSuccess {
            window.decorView.postDelayed({ NotificationHub.refresh() }, 350L)
        }.onFailure {
            openNotificationContent(item)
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
        }.onFailure {
            showToast("Unable to send reply directly; opening app")
            openNotificationContent(item)
        }
    }

    private fun performLockScreen() {
        when (LauncherAccessibilityService.lockScreen(this)) {
            LockScreenResult.LOCKED -> Unit
            LockScreenResult.NEEDS_PERMISSION -> {
                showToast("Enable 'Minimal Launcher Lock Screen' in Accessibility settings")
                openAccessibilitySettings()
            }
            LockScreenResult.UNSUPPORTED_ANDROID_VERSION -> {
                showToast("Lock screen via Accessibility requires Android 9+")
            }
        }
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val REQUEST_CONFIGURE_WIDGET = 4001
        private const val REQUEST_RECONFIGURE_WIDGET = 4002

        @Volatile
        private var clearSavedStateOnNextCreate: Boolean = false
    }
}

private data class PageGridMetrics(
    val rect: Rect,
    val renderedSubRows: Int,
    val subCellHeightPx: Float
)

private data class FolderContextTarget(
    val folderId: String,
    val location: FolderLocation,
    val anchorRect: Rect? = null,
    val recentSearchItemId: String? = null
)

private data class AppMenuTarget(
    val app: AppInfo,
    val homeItemId: String?,
    val folderId: String? = null,
    val anchorRect: Rect? = null,
    val recentSearchItemId: String? = null
)

private data class PinnedShortcutMenuTarget(
    val shortcutId: String,
    val homeItemId: String?,
    val folderId: String? = null,
    val isInDrawer: Boolean = false,
    val isMostUsedOnly: Boolean = false,
    val anchorRect: Rect? = null,
    val recentSearchItemId: String? = null
)

private data class ContactMenuTarget(
    val contact: CachedContact,
    val homeItemId: String? = null,
    val folderId: String? = null,
    val isInDrawer: Boolean = false,
    val isMostUsedOnly: Boolean = false,
    val anchorRect: Rect? = null,
    val recentSearchItemId: String? = null
)

private class LauncherActivityCallbacks(
    val onRequestAddWidget: (WidgetProviderItem, WidgetDestination) -> Unit,
    val onRequestCreateShortcutActivity: (CreateShortcutActivityItem, PinDestination) -> Unit,
    val onRequestRebindWidget: (String, WidgetDestination) -> Unit,
    val onOpenWidgetSettings: (Int) -> Unit,
    val onUpdateSystemBarAppearance: (lightStatusBarIcons: Boolean, lightNavBarIcons: Boolean) -> Unit,
    val onLaunchApp: (AppInfo) -> Unit,
    val onLaunchShortcut: (AppShortcutItem) -> Unit,
    val onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    val onDismissSystemPinRequest: () -> Unit,
    val onAcceptSystemPinRequest: (LauncherApps.PinItemRequest, PinDestination) -> Unit,
    val onOpenAppInfo: (AppInfo) -> Unit,
    val onUninstallApp: (AppInfo) -> Unit,
    val onChangeWallpaper: () -> Unit,
    val onOpenDefaultHomeSettings: () -> Unit,
    val onRestartLauncher: () -> Unit,
    val onBackupLayout: () -> Unit,
    val onRestoreLayout: () -> Unit,
    val onRequestLocationPermission: () -> Unit,
    val onRequestCalendarPermission: () -> Unit,
    val onRequestContactsPermission: () -> Unit,
    val onRequestCreateContact: (PinDestination?) -> Unit,
    val onOpenContact: (CachedContact) -> Unit,
    val onDialContact: (String) -> Unit,
    val onMessageContact: (String) -> Unit,
    val onOpenCalendarEvent: (UpcomingCalendarEvent) -> Unit,
    val onOpenCalendarApp: () -> Unit,
    val onOpenWeatherDetails: (String?) -> Unit,
    val onOpenNotificationAccessSettings: () -> Unit,
    val onOpenAccessibilitySettings: () -> Unit,
    val onOpenNotification: (ActiveNotificationItem) -> Unit,
    val onTriggerNotificationAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    val onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit,
    val onLockScreen: () -> Unit,
    val onShowToast: (String) -> Unit
)

private class LauncherUiState {
    var allApps by mutableStateOf<List<AppInfo>>(emptyList())
    var refreshTrigger by mutableIntStateOf(0)

    var isDrawerOpen by mutableStateOf(false)
    var drawerAutoFocusSearch by mutableStateOf(false)
    var drawerSearchQuery by mutableStateOf("")
    var resizingWidgetId by mutableStateOf<String?>(null)

    var activeDrag by mutableStateOf<ActiveDrag?>(null)
    var rootSize by mutableStateOf(IntSize.Zero)
    val pageGridMetrics = mutableStateMapOf<Int, PageGridMetrics>()
    val homeTileBounds = mutableStateMapOf<String, Rect>()
    val drawerTileBounds = mutableStateMapOf<String, Rect>()

    var isHomeMenuOpen by mutableStateOf(false)
    var isSettingsOpen by mutableStateOf(false)
    var isWeatherConfigOpen by mutableStateOf(false)
    var isNotificationRulesOpen by mutableStateOf(false)
    var notificationRuleEditorSeed by mutableStateOf<NotificationRuleEditorSeed?>(null)
    var isClockHideConfirmOpen by mutableStateOf(false)
    var openFolderTarget by mutableStateOf<FolderContextTarget?>(null)
    var folderOptionsTarget by mutableStateOf<FolderContextTarget?>(null)
    var renameFolderId by mutableStateOf<String?>(null)
    var manageAppsFolderId by mutableStateOf<String?>(null)
    var creatingFolderLocation by mutableStateOf<FolderLocation?>(null)
    var movingWidgetToFolderId by mutableStateOf<String?>(null)
    var lockOptionsItemId by mutableStateOf<String?>(null)
    var lockOptionsAnchorRect by mutableStateOf<Rect?>(null)
    var shortcutMenuTarget by mutableStateOf<PinnedShortcutMenuTarget?>(null)
    var contactMenuTarget by mutableStateOf<ContactMenuTarget?>(null)
    var shortcutIcons by mutableStateOf<Map<String, ImageBitmap?>>(emptyMap())
    var cachedContactPhotos by mutableStateOf<Map<String, ImageBitmap?>>(emptyMap())
    var appShortcutSearchResults by mutableStateOf<List<AvailableAppShortcutItem>>(emptyList())
    var pendingPinSearchShortcut by mutableStateOf<AvailableAppShortcutItem?>(null)
    var contactSearchResults by mutableStateOf<List<ContactInfo>>(emptyList())

    var weatherRefreshTick by mutableIntStateOf(0)
    var lastHandledWeatherRefreshTick by mutableIntStateOf(0)
    var weatherScheduleTick by mutableIntStateOf(0)
    var weatherState by mutableStateOf<WeatherUiState>(WeatherUiState.MissingApiKey)
    var lastWeatherFetchKey by mutableStateOf("")
    var upcomingCalendarEvents by mutableStateOf<List<UpcomingCalendarEvent>>(emptyList())

    var appMenuTarget by mutableStateOf<AppMenuTarget?>(null)
    var appMenuShortcuts by mutableStateOf<List<AppShortcutItem>>(emptyList())
    var hasShortcutPermission by mutableStateOf(false)

    var widgetPickerDestination by mutableStateOf<WidgetDestination?>(null)
    var availableWidgets by mutableStateOf<List<WidgetProviderItem>>(emptyList())
    var isLoadingWidgets by mutableStateOf(false)

    var shortcutPickerDestination by mutableStateOf<PinDestination?>(null)
    var availableAppShortcuts by mutableStateOf<List<AvailableAppShortcutItem>>(emptyList())
    var availableCreateShortcuts by mutableStateOf<List<CreateShortcutActivityItem>>(emptyList())
    var isLoadingShortcuts by mutableStateOf(false)
    var shortcutPickerHasHostPerm by mutableStateOf(false)

    var contactPickerDestination by mutableStateOf<PinDestination?>(null)
    var availableContacts by mutableStateOf<List<ContactInfo>>(emptyList())
    var isLoadingContacts by mutableStateOf(false)

    fun dismissImmediateOverlays() {
        appMenuTarget = null
        folderOptionsTarget = null
        lockOptionsItemId = null
        lockOptionsAnchorRect = null
        shortcutMenuTarget = null
        contactMenuTarget = null
    }

    private fun closestDrawerRect(candidates: List<Rect?>, touchPos: Offset?): Rect? {
        val valid = candidates.filterNotNull()
        if (valid.isEmpty()) return touchPos?.let { Rect(it.x - 42f, it.y - 42f, it.x + 42f, it.y + 42f) }
        if (touchPos == null || valid.size == 1) return valid.first()
        return valid.minByOrNull { r ->
            val dx = r.center.x - touchPos.x
            val dy = r.center.y - touchPos.y
            dx * dx + dy * dy
        }
    }

    fun resolveAnchorRect(payload: DragPayload, touchPos: Offset? = null): Rect? {
        val touchFallback = touchPos?.let { Rect(it.x - 42f, it.y - 42f, it.x + 42f, it.y + 42f) }
        return when (payload) {
            is DragPayload.HomeApp -> homeTileBounds["${payload.sourcePageIndex}:${payload.itemId}"] ?: touchFallback
            is DragPayload.HomeFolder -> homeTileBounds["${payload.sourcePageIndex}:${payload.itemId}"] ?: touchFallback
            is DragPayload.HomeLockShortcut -> homeTileBounds["${payload.sourcePageIndex}:${payload.itemId}"] ?: touchFallback
            is DragPayload.HomePinnedShortcut -> homeTileBounds["${payload.sourcePageIndex}:${payload.itemId}"] ?: touchFallback
            is DragPayload.HomeContact -> homeTileBounds["${payload.sourcePageIndex}:${payload.itemId}"] ?: touchFallback
            is DragPayload.DrawerFolder -> drawerTileBounds["folder:${payload.folderId}"] ?: touchFallback
            is DragPayload.DrawerApp -> closestDrawerRect(
                listOf(drawerTileBounds["most_used_app:${payload.appKey}"], drawerTileBounds["app:${payload.appKey}"]),
                touchPos
            )
            is DragPayload.DrawerShortcut -> closestDrawerRect(
                listOf(drawerTileBounds["most_used_sc:${payload.shortcutId}"], drawerTileBounds["shortcut:${payload.shortcutId}"]),
                touchPos
            )
            is DragPayload.DrawerContact -> closestDrawerRect(
                listOf(drawerTileBounds["most_used_contact:${payload.lookupKey}"], drawerTileBounds["contact:${payload.lookupKey}"]),
                touchPos
            )
            is DragPayload.FolderApp,
            is DragPayload.FolderShortcut,
            is DragPayload.FolderContact -> touchFallback
            is DragPayload.HomeWidget, is DragPayload.HomeNotificationCard, is DragPayload.HomeAppDrawerCard -> touchFallback
        }
    }

    fun resolveHomeFolderRect(state: LauncherState, pageIndex: Int, folderId: String): Rect? {
        val ref = state.pages.getOrNull(pageIndex)?.items
            ?.firstOrNull { it is HomeItem.FolderRef && it.folderId == folderId }
            ?: return null
        return homeTileBounds["$pageIndex:${ref.id}"]
    }

    fun showImmediateLongPressOverlay(
        payload: DragPayload,
        stateHolder: LauncherStateHolder,
        appsByKey: Map<String, AppInfo>,
        touchPos: Offset? = null
    ) {
        val anchor = resolveAnchorRect(payload, touchPos)
        when (payload) {
            is DragPayload.DrawerFolder -> {
                folderOptionsTarget = FolderContextTarget(payload.folderId, FolderLocation.DRAWER, anchor)
            }
            is DragPayload.HomeFolder -> {
                folderOptionsTarget = FolderContextTarget(payload.folderId, FolderLocation.HOME, anchor)
            }
            is DragPayload.DrawerApp -> {
                appsByKey[payload.appKey]?.let { app ->
                    appMenuTarget = AppMenuTarget(app = app, homeItemId = null, anchorRect = anchor)
                }
            }
            is DragPayload.DrawerShortcut -> {
                val inDrawer = stateHolder.state.isShortcutInDrawer(payload.shortcutId)
                shortcutMenuTarget = PinnedShortcutMenuTarget(
                    shortcutId = payload.shortcutId,
                    homeItemId = null,
                    folderId = null,
                    isInDrawer = inDrawer,
                    isMostUsedOnly = !inDrawer,
                    anchorRect = anchor
                )
            }
            is DragPayload.HomeApp -> {
                appsByKey[payload.appKey]?.let { app ->
                    appMenuTarget = AppMenuTarget(app = app, homeItemId = payload.itemId, anchorRect = anchor)
                }
            }
            is DragPayload.HomeLockShortcut -> {
                lockOptionsItemId = payload.itemId
                lockOptionsAnchorRect = anchor
            }
            is DragPayload.HomePinnedShortcut -> {
                shortcutMenuTarget = PinnedShortcutMenuTarget(
                    shortcutId = payload.shortcutId,
                    homeItemId = payload.itemId,
                    folderId = null,
                    anchorRect = anchor
                )
            }
            is DragPayload.DrawerContact -> {
                val live = stateHolder.state
                live.cachedContacts[payload.lookupKey]?.let { c ->
                    val inDrawer = live.isContactInDrawer(payload.lookupKey)
                    contactMenuTarget = ContactMenuTarget(
                        contact = c,
                        homeItemId = null,
                        folderId = null,
                        isInDrawer = inDrawer,
                        isMostUsedOnly = !inDrawer,
                        anchorRect = anchor
                    )
                }
            }
            is DragPayload.HomeContact -> {
                stateHolder.state.cachedContacts[payload.lookupKey]?.let { c ->
                    contactMenuTarget = ContactMenuTarget(
                        contact = c,
                        homeItemId = payload.itemId,
                        folderId = null,
                        isInDrawer = false,
                        isMostUsedOnly = false,
                        anchorRect = anchor
                    )
                }
            }
            is DragPayload.FolderApp -> {
                appsByKey[payload.appKey]?.let { app ->
                    appMenuTarget = AppMenuTarget(
                        app = app,
                        homeItemId = null,
                        folderId = if (payload.isSmartFolder) null else payload.folderId,
                        anchorRect = anchor
                    )
                }
            }
            is DragPayload.FolderShortcut -> {
                shortcutMenuTarget = PinnedShortcutMenuTarget(
                    shortcutId = payload.shortcutId,
                    homeItemId = null,
                    folderId = if (payload.isSmartFolder) null else payload.folderId,
                    isInDrawer = false,
                    isMostUsedOnly = payload.isSmartFolder,
                    anchorRect = anchor
                )
            }
            is DragPayload.FolderContact -> {
                stateHolder.state.cachedContacts[payload.lookupKey]?.let { c ->
                    contactMenuTarget = ContactMenuTarget(
                        contact = c,
                        homeItemId = null,
                        folderId = if (payload.isSmartFolder) null else payload.folderId,
                        isInDrawer = false,
                        isMostUsedOnly = payload.isSmartFolder,
                        anchorRect = anchor
                    )
                }
            }
            is DragPayload.HomeWidget, is DragPayload.HomeNotificationCard, is DragPayload.HomeAppDrawerCard -> Unit
        }
    }
}

private fun syncPinnedShortcutsForPkg(
    context: Context,
    stateHolder: LauncherStateHolder,
    pkg: String
) {
    if (pkg.isNotBlank()) {
        AppRepository.syncSystemPinnedShortcutsForPackage(
            context,
            pkg,
            stateHolder.referencedLauncherShortcutIdsForPackage(pkg)
        )
    }
}

@Composable
private fun LauncherRoot(
    stateHolder: LauncherStateHolder,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    callbacks: LauncherActivityCallbacks,
    pendingSystemPinRequest: LauncherApps.PinItemRequest?,
    resumeTick: Int,
    isActivityStarted: Boolean,
    permissionTick: Int
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val launcherState = stateHolder.state
    val palette = LocalLauncherPalette.current
    val ui = remember { LauncherUiState() }

    val pagerState = rememberPagerState(
        initialPage = launcherState.safePrimaryPageIndex,
        pageCount = { launcherState.pages.size.coerceAtLeast(1) }
    )
    val pageScrollStates = remember { mutableStateMapOf<String, ScrollState>() }

    LaunchedEffect(launcherState.pages.size) {
        val maxPage = (launcherState.pages.size - 1).coerceAtLeast(0)
        if (pagerState.currentPage > maxPage) {
            pagerState.scrollToPage(maxPage)
        }
    }

    val pendingLegacyPinRequest by LegacyPinShortcutHub.pendingRequest.collectAsState()
    val activeNotifications by NotificationHub.notifications.collectAsState()
    val visibleNotifications = remember(
        activeNotifications,
        launcherState.settings.hideOngoingNotifications,
        launcherState.notificationRules,
        resumeTick
    ) {
        val nowMs = System.currentTimeMillis()
        val decorated = activeNotifications.map { notif ->
            val eval = NotificationRuleEngine.evaluateDisplay(
                notification = notif,
                rules = launcherState.notificationRules,
                nowMillis = nowMs
            )
            notif.copy(
                isRulePinned = eval.isPinned,
                ruleHighlightColorArgb = eval.highlightColorArgb,
                isRuleForceIncluded = eval.forceIncludeInCard
            )
        }
        val filtered = if (launcherState.settings.hideOngoingNotifications) {
            decorated.filter {
                it.isMedia || (it.isClearable && !it.isOngoing) || it.isRuleForceIncluded
            }
        } else {
            decorated
        }
        filtered.sortedWith(
            compareByDescending<ActiveNotificationItem> { it.isRulePinned }
                .thenByDescending { it.isMedia }
                .thenByDescending { it.postTime }
        )
    }
    val hiddenOngoingCount = (activeNotifications.size - visibleNotifications.size).coerceAtLeast(0)
    val hasNotificationAccess = remember(resumeTick, activeNotifications) {
        NotificationHub.hasNotificationAccess(context)
    }
    val hasLockAccessibility = remember(resumeTick) {
        LauncherAccessibilityService.isServiceEnabled(context)
    }
    val hasCalendarPermission = remember(resumeTick, permissionTick) {
        CalendarRepository.hasCalendarPermission(context)
    }
    val hasLocationPermission = remember(resumeTick, permissionTick) {
        WeatherRepository.hasLocationPermission(context)
    }
    val hasContactsPermission = remember(resumeTick, permissionTick) {
        ContactsRepository.hasContactsPermission(context)
    }

    val appsByKey = remember(ui.allApps) { ui.allApps.associateBy { it.key } }

    LauncherDataEffects(
        ui = ui,
        launcherState = launcherState,
        appWidgetManager = appWidgetManager,
        callbacks = callbacks,
        isActivityStarted = isActivityStarted,
        resumeTick = resumeTick,
        permissionTick = permissionTick,
        hasLocationPermission = hasLocationPermission,
        hasCalendarPermission = hasCalendarPermission,
        hasContactsPermission = hasContactsPermission
    )

    BackHandler(enabled = true) {
        when {
            ui.activeDrag != null -> {
                ui.activeDrag = null
                ui.dismissImmediateOverlays()
            }
            ui.contactMenuTarget != null -> ui.contactMenuTarget = null
            ui.shortcutMenuTarget != null -> ui.shortcutMenuTarget = null
            ui.appMenuTarget != null -> ui.appMenuTarget = null
            ui.folderOptionsTarget != null -> ui.folderOptionsTarget = null
            ui.lockOptionsItemId != null -> ui.lockOptionsItemId = null
            ui.openFolderTarget != null -> ui.openFolderTarget = null
            ui.resizingWidgetId != null -> ui.resizingWidgetId = null
            ui.drawerSearchQuery.isNotEmpty() -> ui.drawerSearchQuery = ""
            ui.isDrawerOpen -> {
                ui.drawerAutoFocusSearch = false
                ui.isDrawerOpen = false
            }
            launcherState.isPageVerticallyScrollable(pagerState.currentPage) &&
                (launcherState.pages.getOrNull(pagerState.currentPage)?.id?.let { pageScrollStates[it]?.value ?: 0 } ?: 0) > 0 -> {
                val activeScroll = launcherState.pages.getOrNull(pagerState.currentPage)?.id?.let { pageScrollStates[it] }
                if (activeScroll != null) {
                    scope.launch { activeScroll.animateScrollTo(0) }
                }
            }
            pagerState.currentPage != launcherState.safePrimaryPageIndex -> scope.launch { pagerState.animateScrollToPage(launcherState.safePrimaryPageIndex) }
        }
    }

    // Edge-hover auto page switching while dragging over the Home Screen
    val edgeMarginPx = with(density) { 46.dp.toPx() }
    val dragEdgeDirection = remember(ui.activeDrag, ui.rootSize, edgeMarginPx) {
        val drag = ui.activeDrag
        if (drag == null || !drag.isOverHomeCanvas || ui.rootSize.width <= 0) {
            0
        } else if (drag.currentPosition.x < edgeMarginPx) {
            -1
        } else if (drag.currentPosition.x > ui.rootSize.width - edgeMarginPx) {
            +1
        } else {
            0
        }
    }

    LaunchedEffect(dragEdgeDirection, pagerState.currentPage, launcherState.pages.size) {
        if (dragEdgeDirection == 0) return@LaunchedEffect
        delay(550)
        val current = pagerState.currentPage
        if (dragEdgeDirection < 0) {
            if (current > 0) {
                pagerState.animateScrollToPage(current - 1)
            } else if (launcherState.pages.size < 8) {
                stateHolder.addHomePageAtLeft()
                ui.activeDrag = ui.activeDrag?.let { active ->
                    val shifted = when (val p = active.payload) {
                        is DragPayload.HomeApp -> p.copy(sourcePageIndex = p.sourcePageIndex + 1)
                        is DragPayload.HomeFolder -> p.copy(sourcePageIndex = p.sourcePageIndex + 1)
                        is DragPayload.HomeWidget -> p.copy(sourcePageIndex = p.sourcePageIndex + 1)
                        is DragPayload.HomeNotificationCard -> p.copy(sourcePageIndex = p.sourcePageIndex + 1)
                        is DragPayload.HomeAppDrawerCard -> p.copy(sourcePageIndex = p.sourcePageIndex + 1)
                        is DragPayload.HomeLockShortcut -> p.copy(sourcePageIndex = p.sourcePageIndex + 1)
                        is DragPayload.HomePinnedShortcut -> p.copy(sourcePageIndex = p.sourcePageIndex + 1)
                        is DragPayload.HomeContact -> p.copy(sourcePageIndex = p.sourcePageIndex + 1)
                        else -> p
                    }
                    active.copy(payload = shifted)
                }
                callbacks.onShowToast("Added page on left")
            }
        } else if (dragEdgeDirection > 0) {
            if (current < launcherState.pages.lastIndex) {
                pagerState.animateScrollToPage(current + 1)
            } else if (launcherState.pages.size < 8) {
                val newIdx = stateHolder.addHomePage()
                pagerState.animateScrollToPage(newIdx)
            }
        }
    }

    val topZoneHeightPx = with(density) { 112.dp.toPx() }
    val currentPageIndex = pagerState.currentPage.coerceIn(0, (launcherState.pages.size - 1).coerceAtLeast(0))

    val hoverTarget = remember(
        ui.activeDrag,
        ui.rootSize,
        currentPageIndex,
        launcherState.pages,
        launcherState.settings,
        ui.pageGridMetrics.toMap(),
        ui.homeTileBounds.toMap(),
        ui.drawerTileBounds.toMap(),
        topZoneHeightPx
    ) {
        computeHoverTarget(
            drag = ui.activeDrag,
            state = launcherState,
            stateHolder = stateHolder,
            currentPageIndex = currentPageIndex,
            rootSize = ui.rootSize,
            topZoneHeightPx = topZoneHeightPx,
            gridMetrics = ui.pageGridMetrics[currentPageIndex],
            homeTileBounds = ui.homeTileBounds,
            drawerTileBounds = ui.drawerTileBounds
        )
    }

    val draggedHomeItemId = when (val payload = ui.activeDrag?.takeIf { it.hasEnteredDragMode }?.payload) {
        is DragPayload.HomeApp -> payload.itemId
        is DragPayload.HomeFolder -> payload.itemId
        is DragPayload.HomeWidget -> payload.itemId
        is DragPayload.HomeNotificationCard -> payload.itemId
        is DragPayload.HomeAppDrawerCard -> payload.itemId
        is DragPayload.HomeLockShortcut -> payload.itemId
        is DragPayload.HomePinnedShortcut -> payload.itemId
        is DragPayload.HomeContact -> payload.itemId
        else -> null
    }
    val draggedDrawerAppKey = (ui.activeDrag?.takeIf { it.hasEnteredDragMode }?.payload as? DragPayload.DrawerApp)?.appKey
    val draggedDrawerShortcutId = (ui.activeDrag?.takeIf { it.hasEnteredDragMode }?.payload as? DragPayload.DrawerShortcut)?.shortcutId
    val draggedDrawerContactLookupKey = (ui.activeDrag?.takeIf { it.hasEnteredDragMode }?.payload as? DragPayload.DrawerContact)?.lookupKey

    val onEndDragAction: (Boolean) -> Unit = { wasShortLongPress ->
        handleLauncherDragEnd(
            wasShortLongPress = wasShortLongPress,
            ui = ui,
            context = context,
            stateHolder = stateHolder,
            pagerState = pagerState,
            appsByKey = appsByKey,
            topZoneHeightPx = topZoneHeightPx,
            callbacks = callbacks
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { ui.rootSize = it }
    ) {
        HomeScreen(
            state = launcherState,
            pagerState = pagerState,
            allApps = ui.allApps,
            appsByKey = appsByKey,
            refreshKey = resumeTick,
            getPageScrollState = { pageId -> pageScrollStates.getOrPut(pageId) { ScrollState(0) } },
            shortcutIcons = ui.shortcutIcons,
            cachedContactPhotos = ui.cachedContactPhotos,
            appWidgetHost = appWidgetHost,
            appWidgetManager = appWidgetManager,
            notifications = visibleNotifications,
            hiddenOngoingCount = hiddenOngoingCount,
            hasNotificationAccess = hasNotificationAccess,
            weatherState = ui.weatherState,
            hasCalendarPermission = hasCalendarPermission,
            upcomingCalendarEvents = ui.upcomingCalendarEvents,
            resizingWidgetId = ui.resizingWidgetId,
            draggedHomeItemId = draggedHomeItemId,
            hoverTarget = hoverTarget,
            isDropTargetActive = ui.activeDrag?.isOverHomeCanvas == true && hoverTarget != HoverTarget.BottomCancelZone,
            isDragActive = ui.activeDrag?.hasEnteredDragMode == true,
            onRegisterGridBounds = { pageIdx, rect, renderedSubRows, cellHPx ->
                ui.pageGridMetrics[pageIdx] = PageGridMetrics(rect, renderedSubRows, cellHPx)
            },
            onRegisterTileBounds = { pageIdx, itemId, rect -> ui.homeTileBounds["$pageIdx:$itemId"] = rect },
            onUnregisterTileBounds = { pageIdx, itemId -> ui.homeTileBounds.remove("$pageIdx:$itemId") },
            onLongPressEmptySpace = { ui.isHomeMenuOpen = true },
            onLongPressClock = { ui.isClockHideConfirmOpen = true },
            onOpenDrawer = {
                ui.resizingWidgetId = null
                ui.drawerAutoFocusSearch = false
                ui.isDrawerOpen = true
            },
            onOpenSearch = {
                ui.resizingWidgetId = null
                ui.drawerSearchQuery = ""
                ui.drawerAutoFocusSearch = true
                ui.isDrawerOpen = true
            },
            onLaunchApp = { app ->
                stateHolder.recordAppLaunch(app.key)
                callbacks.onLaunchApp(app)
            },
            onLaunchPinnedShortcut = { sc ->
                stateHolder.recordShortcutLaunch(sc.id)
                callbacks.onLaunchPinnedShortcut(sc)
            },
            onOpenContact = { contact ->
                stateHolder.recordContactInteraction(contact)
                callbacks.onOpenContact(contact)
            },
            onFolderClick = { folder ->
                val anchor = ui.resolveHomeFolderRect(launcherState, currentPageIndex, folder.id)
                ui.openFolderTarget = FolderContextTarget(folder.id, FolderLocation.HOME, anchor)
            },
            onInlineFolderClick = { folder, anchorRect ->
                ui.openFolderTarget = FolderContextTarget(folder.id, FolderLocation.DRAWER, anchorRect)
            },
            onStartHomeDrag = { payload, startPos ->
                if (payload !is DragPayload.HomeWidget && payload !is DragPayload.HomeNotificationCard && payload !is DragPayload.HomeAppDrawerCard) {
                    ui.resizingWidgetId = null
                }
                ui.activeDrag = ActiveDrag(payload = payload, currentPosition = startPos)
                ui.showImmediateLongPressOverlay(payload, stateHolder, appsByKey, startPos)
            },
            onHomeDragDelta = { delta ->
                ui.activeDrag = ui.activeDrag?.let { current ->
                    val nextDist = current.totalDistancePx + delta.getDistance()
                    val next = current.copy(
                        currentPosition = current.currentPosition + delta,
                        totalDistancePx = nextDist
                    )
                    if (next.hasEnteredDragMode) {
                        ui.dismissImmediateOverlays()
                    }
                    next
                }
            },
            onEndHomeDrag = onEndDragAction,
            onCancelHomeDrag = {
                val wasDragging = ui.activeDrag?.hasEnteredDragMode == true
                ui.activeDrag = null
                if (wasDragging) ui.dismissImmediateOverlays()
            },
            onLongPressWidget = { widgetId -> ui.resizingWidgetId = widgetId },
            onFinishResizeWidget = { ui.resizingWidgetId = null },
            onResizeWidgetSpan = { id, newColSpan, newRowSpan ->
                if (!stateHolder.resizeWidgetSpan(id, newColSpan, newRowSpan)) {
                    callbacks.onShowToast("Not enough grid space to resize")
                }
            },
            onResizeWidgetRect = { id, newRect -> stateHolder.resizeWidgetRect(id, newRect) },
            onOpenWidgetSettings = { appWidgetId ->
                ui.resizingWidgetId = null
                callbacks.onOpenWidgetSettings(appWidgetId)
            },
            onToggleHomeWidgetPadding = { itemId -> stateHolder.toggleHomeWidgetPadding(itemId) },
            onToggleAppDrawerCardExpandHeight = { itemId ->
                val expanded = stateHolder.toggleAppDrawerCardExpandHeight(itemId)
                callbacks.onShowToast(if (expanded) "App Drawer widget: Auto height" else "App Drawer widget: Fixed height")
            },
            onMoveWidgetToFolderClick = { widgetItemId -> ui.movingWidgetToFolderId = widgetItemId },
            onRebindHomeWidgetClick = { widgetItem ->
                widgetItem.providerComponent?.let { comp ->
                    callbacks.onRequestRebindWidget(comp, WidgetDestination.RebindHomeWidget(widgetItem.id))
                }
            },
            onRemoveHomeItem = { id ->
                if (ui.resizingWidgetId == id) ui.resizingWidgetId = null
                stateHolder.removeHomeItem(id)
            },
            onRefreshWeather = { ui.weatherRefreshTick++ },
            onConfigureWeather = { ui.isWeatherConfigOpen = true },
            onRequestLocationPermission = callbacks.onRequestLocationPermission,
            onOpenWeatherDetails = {
                val loc = (ui.weatherState as? WeatherUiState.Loaded)?.snapshot?.locationName
                callbacks.onOpenWeatherDetails(loc)
            },
            onRequestCalendarPermission = callbacks.onRequestCalendarPermission,
            onOpenCalendarEvent = callbacks.onOpenCalendarEvent,
            onOpenCalendarApp = callbacks.onOpenCalendarApp,
            onRequestNotificationAccess = callbacks.onOpenNotificationAccessSettings,
            onOpenNotification = callbacks.onOpenNotification,
            onTriggerNotificationAction = callbacks.onTriggerNotificationAction,
            onSendDirectReply = callbacks.onSendDirectReply,
            onDismissNotification = { key -> NotificationHub.dismiss(key) },
            onCreateRuleFromNotification = { notif ->
                ui.notificationRuleEditorSeed = NotificationRuleEditorSeed(fromNotification = notif)
            },
            onClearAllClearableNotifications = { NotificationHub.clearAllClearable() },
            onLockScreenClick = callbacks.onLockScreen,
            onLongPressInlineApp = { app, anchorRect ->
                ui.appMenuTarget = AppMenuTarget(app = app, homeItemId = null, anchorRect = anchorRect)
            },
            onLongPressInlineFolder = { folder, anchorRect ->
                ui.folderOptionsTarget = FolderContextTarget(
                    folderId = folder.id,
                    location = FolderLocation.DRAWER,
                    anchorRect = anchorRect
                )
            },
            onLongPressInlineShortcut = { sc, anchorRect ->
                val inDrawer = launcherState.isShortcutInDrawer(sc.id)
                ui.shortcutMenuTarget = PinnedShortcutMenuTarget(
                    shortcutId = sc.id,
                    homeItemId = null,
                    folderId = null,
                    isInDrawer = inDrawer,
                    isMostUsedOnly = !inDrawer,
                    anchorRect = anchorRect
                )
            },
            onLongPressInlineContact = { contact, anchorRect ->
                val inDrawer = launcherState.isContactInDrawer(contact.lookupKey)
                ui.contactMenuTarget = ContactMenuTarget(
                    contact = contact,
                    isInDrawer = inDrawer,
                    isMostUsedOnly = !inDrawer && (MostUsedKeys.forContact(contact.lookupKey) in launcherState.appUsageStats),
                    anchorRect = anchorRect
                )
            },
            onLongPressRecentSearchItem = { recentItem, anchorRect ->
                when (recentItem) {
                    is RecentSearchItem.App -> {
                        appsByKey[recentItem.appKey]?.let { app ->
                            ui.appMenuTarget = AppMenuTarget(
                                app = app,
                                homeItemId = null,
                                anchorRect = anchorRect,
                                recentSearchItemId = recentItem.id
                            )
                        }
                    }
                    is RecentSearchItem.Folder -> {
                        ui.folderOptionsTarget = FolderContextTarget(
                            folderId = recentItem.folderId,
                            location = FolderLocation.DRAWER,
                            anchorRect = anchorRect,
                            recentSearchItemId = recentItem.id
                        )
                    }
                    is RecentSearchItem.Shortcut -> {
                        val inDrawer = launcherState.isShortcutInDrawer(recentItem.shortcutId)
                        ui.shortcutMenuTarget = PinnedShortcutMenuTarget(
                            shortcutId = recentItem.shortcutId,
                            homeItemId = null,
                            folderId = null,
                            isInDrawer = inDrawer,
                            isMostUsedOnly = !inDrawer,
                            anchorRect = anchorRect,
                            recentSearchItemId = recentItem.id
                        )
                    }
                    is RecentSearchItem.Contact -> {
                        launcherState.cachedContacts[recentItem.lookupKey]?.let { contact ->
                            val inDrawer = launcherState.isContactInDrawer(contact.lookupKey)
                            ui.contactMenuTarget = ContactMenuTarget(
                                contact = contact,
                                isInDrawer = inDrawer,
                                isMostUsedOnly = !inDrawer && (MostUsedKeys.forContact(contact.lookupKey) in launcherState.appUsageStats),
                                anchorRect = anchorRect,
                                recentSearchItemId = recentItem.id
                            )
                        }
                    }
                }
            },
            onClearRecentSearches = {
                stateHolder.clearRecentSearchItems()
                callbacks.onShowToast("Recent searches cleared")
            },
            onCreateDrawerFolder = { ui.creatingFolderLocation = FolderLocation.DRAWER },
            onOpenSettings = { ui.isSettingsOpen = true }
        )

        if (ui.isDrawerOpen) {
            val isDraggingOverHome = ui.activeDrag?.isOverHomeCanvas == true
            val isDraggingDrawerAppInDrawer = ui.activeDrag?.let {
                val p = it.payload
                it.hasEnteredDragMode && !it.promotedToHome && (
                    p is DragPayload.DrawerApp ||
                        p is DragPayload.DrawerShortcut ||
                        p is DragPayload.DrawerContact ||
                        (p is DragPayload.FolderApp && p.fromLocation == FolderLocation.DRAWER) ||
                        (p is DragPayload.FolderShortcut && p.fromLocation == FolderLocation.DRAWER) ||
                        (p is DragPayload.FolderContact && p.fromLocation == FolderLocation.DRAWER)
                    )
            } == true

            AppDrawerOverlay(
                state = launcherState,
                allApps = ui.allApps,
                appsByKey = appsByKey,
                shortcutIcons = ui.shortcutIcons,
                cachedContactPhotos = ui.cachedContactPhotos,
                appShortcutSearchResults = ui.appShortcutSearchResults,
                contactSearchResults = ui.contactSearchResults,
                hasContactsPermission = hasContactsPermission,
                searchQuery = ui.drawerSearchQuery,
                autoFocusSearch = ui.drawerAutoFocusSearch,
                refreshKey = resumeTick,
                isDraggingOverHome = isDraggingOverHome,
                isDraggingDrawerAppInDrawer = isDraggingDrawerAppInDrawer,
                draggedAppKey = draggedDrawerAppKey,
                draggedShortcutId = draggedDrawerShortcutId,
                draggedContactLookupKey = draggedDrawerContactLookupKey,
                hoverTarget = hoverTarget,
                onSearchAutoFocusConsumed = { ui.drawerAutoFocusSearch = false },
                onRegisterDrawerBounds = { key, rect -> ui.drawerTileBounds[key] = rect },
                onUnregisterDrawerBounds = { key -> ui.drawerTileBounds.remove(key) },
                onSearchQueryChange = { ui.drawerSearchQuery = it },
                onClose = {
                    ui.drawerSearchQuery = ""
                    ui.drawerAutoFocusSearch = false
                    ui.isDrawerOpen = false
                },
                onCreateDrawerFolder = { ui.creatingFolderLocation = FolderLocation.DRAWER },
                onAddDrawerShortcut = { ui.shortcutPickerDestination = PinDestination.DrawerTarget },
                onAddDrawerContact = { ui.contactPickerDestination = PinDestination.DrawerTarget },
                onCreateContact = { callbacks.onRequestCreateContact(null) },
                onOpenSettings = { ui.isSettingsOpen = true },
                onBackupLayout = callbacks.onBackupLayout,
                onRestoreLayout = callbacks.onRestoreLayout,
                onRequestContactsPermission = callbacks.onRequestContactsPermission,
                onLaunchApp = { app ->
                    if (ui.drawerSearchQuery.isNotBlank()) {
                        stateHolder.recordRecentSearchItem(RecentSearchItem.App(app.key))
                    }
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    ui.drawerSearchQuery = ""
                    stateHolder.recordAppLaunch(app.key)
                    callbacks.onLaunchApp(app)
                },
                onLaunchPinnedShortcut = { sc ->
                    if (ui.drawerSearchQuery.isNotBlank()) {
                        stateHolder.recordRecentSearchItem(RecentSearchItem.Shortcut(sc.id))
                    }
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    ui.drawerSearchQuery = ""
                    stateHolder.recordShortcutLaunch(sc.id)
                    callbacks.onLaunchPinnedShortcut(sc)
                },
                onLaunchAvailableShortcut = { item ->
                    val cached = AppRepository.buildPinnedShortcutFromShortcutInfo(context, item.shortcutInfo)
                    val savedId = stateHolder.recordAppShortcutLaunch(cached)
                    if (ui.drawerSearchQuery.isNotBlank()) {
                        stateHolder.recordRecentSearchItem(RecentSearchItem.Shortcut(savedId))
                    }
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    ui.drawerSearchQuery = ""
                    if (!AppRepository.launchShortcutInfo(context, item.shortcutInfo)) {
                        callbacks.onShowToast("Unable to open shortcut")
                    }
                },
                onPinAvailableShortcut = { item -> ui.pendingPinSearchShortcut = item },
                onOpenContact = { contact ->
                    if (ui.drawerSearchQuery.isNotBlank()) {
                        stateHolder.recordRecentSearchContact(contact)
                    }
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    ui.drawerSearchQuery = ""
                    stateHolder.recordContactInteraction(contact)
                    callbacks.onOpenContact(contact)
                },
                onDialContact = { contact ->
                    if (ui.drawerSearchQuery.isNotBlank()) {
                        stateHolder.recordRecentSearchContact(contact)
                    }
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    ui.drawerSearchQuery = ""
                    stateHolder.recordContactInteraction(contact)
                    val phone = contact.primaryPhone
                    if (phone.isNullOrBlank()) callbacks.onOpenContact(contact) else callbacks.onDialContact(phone)
                },
                onMessageContact = { contact ->
                    if (ui.drawerSearchQuery.isNotBlank()) {
                        stateHolder.recordRecentSearchContact(contact)
                    }
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    ui.drawerSearchQuery = ""
                    stateHolder.recordContactInteraction(contact)
                    val phone = contact.primaryPhone
                    if (phone.isNullOrBlank()) callbacks.onOpenContact(contact) else callbacks.onMessageContact(phone)
                },
                onLongPressContact = { contact ->
                    val inDrawer = launcherState.isContactInDrawer(contact.lookupKey)
                    ui.contactMenuTarget = ContactMenuTarget(
                        contact = contact,
                        isInDrawer = inDrawer,
                        isMostUsedOnly = !inDrawer && (MostUsedKeys.forContact(contact.lookupKey) in launcherState.appUsageStats)
                    )
                },
                onFolderClick = { folder ->
                    if (ui.drawerSearchQuery.isNotBlank()) {
                        stateHolder.recordRecentSearchItem(RecentSearchItem.Folder(folder.id))
                    }
                    val anchor = ui.drawerTileBounds["folder:${folder.id}"]
                    ui.openFolderTarget = FolderContextTarget(folder.id, FolderLocation.DRAWER, anchor)
                },
                onLongPressRecentSearchItem = { recentItem, anchorRect ->
                    when (recentItem) {
                        is RecentSearchItem.App -> {
                            appsByKey[recentItem.appKey]?.let { app ->
                                ui.appMenuTarget = AppMenuTarget(
                                    app = app,
                                    homeItemId = null,
                                    anchorRect = anchorRect,
                                    recentSearchItemId = recentItem.id
                                )
                            }
                        }
                        is RecentSearchItem.Folder -> {
                            ui.folderOptionsTarget = FolderContextTarget(
                                folderId = recentItem.folderId,
                                location = FolderLocation.DRAWER,
                                anchorRect = anchorRect,
                                recentSearchItemId = recentItem.id
                            )
                        }
                        is RecentSearchItem.Shortcut -> {
                            val inDrawer = launcherState.isShortcutInDrawer(recentItem.shortcutId)
                            ui.shortcutMenuTarget = PinnedShortcutMenuTarget(
                                shortcutId = recentItem.shortcutId,
                                homeItemId = null,
                                folderId = null,
                                isInDrawer = inDrawer,
                                isMostUsedOnly = !inDrawer,
                                anchorRect = anchorRect,
                                recentSearchItemId = recentItem.id
                            )
                        }
                        is RecentSearchItem.Contact -> {
                            launcherState.cachedContacts[recentItem.lookupKey]?.let { contact ->
                                val inDrawer = launcherState.isContactInDrawer(contact.lookupKey)
                                ui.contactMenuTarget = ContactMenuTarget(
                                    contact = contact,
                                    isInDrawer = inDrawer,
                                    isMostUsedOnly = !inDrawer && (MostUsedKeys.forContact(contact.lookupKey) in launcherState.appUsageStats),
                                    anchorRect = anchorRect,
                                    recentSearchItemId = recentItem.id
                                )
                            }
                        }
                    }
                },
                onClearRecentSearches = {
                    stateHolder.clearRecentSearchItems()
                    callbacks.onShowToast("Recent searches cleared")
                },
                onStartDrag = { payload, startPos ->
                    ui.activeDrag = ActiveDrag(payload = payload, currentPosition = startPos)
                    ui.showImmediateLongPressOverlay(payload, stateHolder, appsByKey, startPos)
                },
                onDragDelta = { delta ->
                    ui.activeDrag = ui.activeDrag?.let { current ->
                        val nextPos = current.currentPosition + delta
                        val nextDist = current.totalDistancePx + delta.getDistance()
                        val isPromotableDrawerItem =
                            current.payload is DragPayload.DrawerApp ||
                                current.payload is DragPayload.DrawerShortcut ||
                                current.payload is DragPayload.DrawerContact
                        val shouldPromote = current.promotedToHome ||
                            (isPromotableDrawerItem && nextDist >= 28f && nextPos.y < topZoneHeightPx)
                        val next = current.copy(
                            currentPosition = nextPos,
                            totalDistancePx = nextDist,
                            promotedToHome = shouldPromote
                        )
                        if (next.hasEnteredDragMode) {
                            ui.dismissImmediateOverlays()
                        }
                        next
                    }
                },
                onEndDrag = onEndDragAction,
                onCancelDrag = {
                    val wasDragging = ui.activeDrag?.hasEnteredDragMode == true
                    ui.activeDrag = null
                    if (wasDragging) ui.dismissImmediateOverlays()
                }
            )
        }

        if (!launcherState.settings.transparentStatusBar) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(Color.Black)
            )
        }

        if (!launcherState.settings.transparentNavigationBar) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsBottomHeight(WindowInsets.navigationBars)
                    .background(Color.Black)
            )
        }

        LauncherDragChromeOverlay(
            ui = ui,
            launcherState = launcherState,
            hoverTarget = hoverTarget,
            appsByKey = appsByKey,
            resumeTick = resumeTick
        )

        LauncherInWindowOverlays(
            ui = ui,
            stateHolder = stateHolder,
            appWidgetHost = appWidgetHost,
            appWidgetManager = appWidgetManager,
            appsByKey = appsByKey,
            currentPageIndex = currentPageIndex,
            topZoneHeightPx = topZoneHeightPx,
            hasLockAccessibility = hasLockAccessibility,
            resumeTick = resumeTick,
            callbacks = callbacks,
            onEndDrag = onEndDragAction
        )
    }

    LauncherDialogsHost(
        ui = ui,
        stateHolder = stateHolder,
        pagerState = pagerState,
        scope = scope,
        currentPageIndex = currentPageIndex,
        pendingSystemPinRequest = pendingSystemPinRequest,
        pendingLegacyPinRequest = pendingLegacyPinRequest,
        hasNotificationAccess = hasNotificationAccess,
        hasLockAccessibility = hasLockAccessibility,
        hasLocationPermission = hasLocationPermission,
        hasContactsPermission = hasContactsPermission,
        callbacks = callbacks
    )
}

@Composable
private fun LauncherDataEffects(
    ui: LauncherUiState,
    launcherState: LauncherState,
    appWidgetManager: AppWidgetManager,
    callbacks: LauncherActivityCallbacks,
    isActivityStarted: Boolean,
    resumeTick: Int,
    permissionTick: Int,
    hasLocationPermission: Boolean,
    hasCalendarPermission: Boolean,
    hasContactsPermission: Boolean
) {
    val context = LocalContext.current
    val palette = LocalLauncherPalette.current

    LaunchedEffect(launcherState.notificationRules) {
        NotificationHub.updateRules(launcherState.notificationRules)
    }

    val hasNotificationCardOnHome = remember(launcherState.pages) {
        launcherState.pages.any { page -> page.items.any { it is HomeItem.NotificationCard } }
    }

    val weatherRefreshIntervalMs = WeatherRepository.refreshIntervalMillis(
        launcherState.settings.weatherUpdateIntervalMinutes
    )

    // Schedule automatic weather refresh on the configured interval while Home is active
    LaunchedEffect(
        isActivityStarted,
        hasNotificationCardOnHome,
        launcherState.settings.showWeatherInNotificationCard,
        launcherState.settings.weatherApiKey,
        weatherRefreshIntervalMs,
        ui.weatherState
    ) {
        if (!isActivityStarted || !hasNotificationCardOnHome || !launcherState.settings.showWeatherInNotificationCard) {
            return@LaunchedEffect
        }
        if (launcherState.settings.weatherApiKey.isBlank()) return@LaunchedEffect
        val loaded = (ui.weatherState as? WeatherUiState.Loaded)?.snapshot ?: return@LaunchedEffect
        val elapsed = (System.currentTimeMillis() - loaded.fetchedAtMillis).coerceAtLeast(0L)
        val remaining = (weatherRefreshIntervalMs - elapsed).coerceAtLeast(1_000L)
        delay(remaining)
        ui.weatherScheduleTick++
    }

    LaunchedEffect(
        hasNotificationCardOnHome,
        launcherState.settings.showWeatherInNotificationCard,
        launcherState.settings.weatherApiKey,
        launcherState.settings.weatherUseFahrenheit,
        launcherState.settings.weatherManualLocation,
        weatherRefreshIntervalMs,
        hasLocationPermission,
        ui.weatherRefreshTick,
        ui.weatherScheduleTick,
        resumeTick
    ) {
        val settings = launcherState.settings
        if (!hasNotificationCardOnHome || !settings.showWeatherInNotificationCard) return@LaunchedEffect

        val configKey = "${settings.weatherApiKey}|${settings.weatherUseFahrenheit}|${settings.weatherManualLocation}|$hasLocationPermission"
        val prevSnapshot = when (val cur = ui.weatherState) {
            is WeatherUiState.Loaded -> cur.snapshot
            is WeatherUiState.Error -> cur.previous
            is WeatherUiState.Loading -> cur.previous
            else -> null
        }

        val isManualRefresh = ui.weatherRefreshTick != ui.lastHandledWeatherRefreshTick
        val isConfigChanged = configKey != ui.lastWeatherFetchKey
        val isStale = prevSnapshot == null ||
            (System.currentTimeMillis() - prevSnapshot.fetchedAtMillis) >= weatherRefreshIntervalMs

        if (
            !isManualRefresh &&
            !isConfigChanged &&
            !isStale &&
            ui.weatherState is WeatherUiState.Loaded
        ) {
            return@LaunchedEffect
        }

        ui.lastHandledWeatherRefreshTick = ui.weatherRefreshTick

        if (settings.weatherApiKey.isBlank()) {
            ui.lastWeatherFetchKey = configKey
            ui.weatherState = WeatherUiState.MissingApiKey
            return@LaunchedEffect
        }

        if (settings.weatherManualLocation.isBlank() && !hasLocationPermission) {
            ui.lastWeatherFetchKey = configKey
            ui.weatherState = WeatherUiState.NeedsLocation
            return@LaunchedEffect
        }

        ui.lastWeatherFetchKey = configKey
        ui.weatherState = WeatherUiState.Loading(previous = if (isConfigChanged) null else prevSnapshot)
        ui.weatherState = WeatherRepository.fetchCurrentWeather(
            context = context,
            apiKey = settings.weatherApiKey,
            useFahrenheit = settings.weatherUseFahrenheit,
            manualLocation = settings.weatherManualLocation,
            previous = if (isConfigChanged) null else prevSnapshot,
            forceFreshLocation = isManualRefresh
        )
    }

    LaunchedEffect(
        hasNotificationCardOnHome,
        launcherState.settings.showCalendarInNotificationCard,
        launcherState.settings.calendarEventCount,
        hasCalendarPermission,
        resumeTick,
        permissionTick
    ) {
        if (!hasNotificationCardOnHome || !launcherState.settings.showCalendarInNotificationCard || !hasCalendarPermission) {
            ui.upcomingCalendarEvents = emptyList()
            return@LaunchedEffect
        }
        ui.upcomingCalendarEvents = CalendarRepository.loadUpcomingEvents(
            context = context,
            limit = launcherState.settings.calendarEventCount
        )
    }

    val lightStatusBarIcons = when {
        !launcherState.settings.transparentStatusBar -> false
        ui.isDrawerOpen -> !palette.isDark
        else -> palette.homeUsesDarkText
    }
    val lightNavBarIcons = when {
        !launcherState.settings.transparentNavigationBar -> false
        ui.isDrawerOpen -> !palette.isDark
        else -> palette.homeUsesDarkText
    }
    LaunchedEffect(lightStatusBarIcons, lightNavBarIcons) {
        callbacks.onUpdateSystemBarAppearance(lightStatusBarIcons, lightNavBarIcons)
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                ui.refreshTrigger++
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    LaunchedEffect(
        ui.refreshTrigger,
        launcherState.settings.iconShape,
        launcherState.settings.reshapeLegacyIcons
    ) {
        ui.allApps = AppRepository.loadLaunchableApps(
            context = context,
            iconShape = launcherState.settings.iconShape,
            reshapeLegacyIcons = launcherState.settings.reshapeLegacyIcons
        )
    }

    LaunchedEffect(
        ui.refreshTrigger,
        launcherState.pinnedShortcuts,
        launcherState.settings.iconShape,
        launcherState.settings.reshapeLegacyIcons
    ) {
        ui.shortcutIcons = AppRepository.loadPinnedShortcutIcons(
            context = context,
            shortcuts = launcherState.pinnedShortcuts,
            iconShape = launcherState.settings.iconShape,
            reshapeLegacyIcons = launcherState.settings.reshapeLegacyIcons
        )
    }

    LaunchedEffect(
        launcherState.cachedContacts,
        hasContactsPermission,
        launcherState.settings.iconShape,
        resumeTick
    ) {
        ui.cachedContactPhotos = ContactsRepository.loadContactPhotos(
            context = context,
            contacts = launcherState.cachedContacts,
            iconShape = launcherState.settings.iconShape
        )
    }

    LaunchedEffect(
        ui.isDrawerOpen,
        ui.drawerSearchQuery,
        launcherState.settings.iconShape,
        launcherState.settings.reshapeLegacyIcons,
        ui.refreshTrigger,
        resumeTick
    ) {
        val q = ui.drawerSearchQuery.trim()
        if (!ui.isDrawerOpen || q.isEmpty()) {
            ui.appShortcutSearchResults = emptyList()
            return@LaunchedEffect
        }
        delay(90L)
        ui.appShortcutSearchResults = AppRepository.searchAppShortcuts(
            context = context,
            query = q,
            iconShape = launcherState.settings.iconShape,
            reshapeLegacyIcons = launcherState.settings.reshapeLegacyIcons
        )
    }

    LaunchedEffect(
        ui.isDrawerOpen,
        ui.drawerSearchQuery,
        hasContactsPermission,
        launcherState.settings.iconShape,
        permissionTick
    ) {
        val q = ui.drawerSearchQuery.trim()
        if (!ui.isDrawerOpen || q.isEmpty() || !hasContactsPermission) {
            ui.contactSearchResults = emptyList()
            return@LaunchedEffect
        }
        delay(100L)
        ui.contactSearchResults = ContactsRepository.searchContacts(
            context = context,
            query = q,
            iconShape = launcherState.settings.iconShape
        )
    }

    LaunchedEffect(ui.appMenuTarget) {
        val target = ui.appMenuTarget
        if (target == null) {
            ui.appMenuShortcuts = emptyList()
        } else {
            ui.hasShortcutPermission = AppRepository.hasShortcutPermission(context)
            ui.appMenuShortcuts = AppRepository.loadAppShortcuts(context, target.app)
        }
    }

    LaunchedEffect(ui.widgetPickerDestination) {
        if (ui.widgetPickerDestination != null) {
            ui.isLoadingWidgets = true
            ui.availableWidgets = WidgetRepository.loadAvailableWidgets(context, appWidgetManager)
            ui.isLoadingWidgets = false
        }
    }

    LaunchedEffect(ui.shortcutPickerDestination) {
        if (ui.shortcutPickerDestination != null) {
            ui.isLoadingShortcuts = true
            ui.shortcutPickerHasHostPerm = AppRepository.hasShortcutPermission(context)
            ui.availableAppShortcuts = AppRepository.loadAllAvailableAppShortcuts(context)
            ui.availableCreateShortcuts = AppRepository.loadCreateShortcutActivities(context)
            ui.isLoadingShortcuts = false
        }
    }

    LaunchedEffect(
        ui.contactPickerDestination,
        hasContactsPermission,
        permissionTick,
        resumeTick,
        launcherState.settings.iconShape
    ) {
        if (ui.contactPickerDestination != null && hasContactsPermission) {
            ui.isLoadingContacts = true
            ui.availableContacts = ContactsRepository.loadAllContacts(
                context = context,
                iconShape = launcherState.settings.iconShape
            )
            ui.isLoadingContacts = false
        } else if (ui.contactPickerDestination == null) {
            ui.availableContacts = emptyList()
        }
    }
}

@Composable
private fun BoxScope.LauncherDragChromeOverlay(
    ui: LauncherUiState,
    launcherState: LauncherState,
    hoverTarget: HoverTarget?,
    appsByKey: Map<String, AppInfo>,
    resumeTick: Int
) {
    val palette = LocalLauncherPalette.current
    val drag = ui.activeDrag ?: return

    val isHomeDrag = drag.payload is DragPayload.HomeApp ||
        drag.payload is DragPayload.HomeFolder ||
        drag.payload is DragPayload.HomeWidget ||
        drag.payload is DragPayload.HomeNotificationCard ||
        drag.payload is DragPayload.HomeAppDrawerCard ||
        drag.payload is DragPayload.HomeLockShortcut ||
        drag.payload is DragPayload.HomePinnedShortcut ||
        drag.payload is DragPayload.HomeContact ||
        (drag.isDraggingOutOfFolder && drag.isOverHomeCanvas)

    if (drag.hasEnteredDragMode && isHomeDrag) {
        val showUninstall = drag.payload is DragPayload.HomeApp
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
        ) {
            TopDropZonePill(
                iconRes = R.drawable.ic_close,
                label = "Remove",
                isActive = hoverTarget == HoverTarget.TopRemoveZone,
                activeColor = Color(0xDDDC2626),
                modifier = Modifier.weight(1f)
            )
            if (showUninstall) {
                TopDropZonePill(
                    iconRes = R.drawable.ic_delete,
                    label = "Uninstall",
                    isActive = hoverTarget == HoverTarget.TopUninstallZone,
                    activeColor = Color(0xDDB91C1C),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (drag.isOverHomeCanvas && (
            drag.payload is DragPayload.DrawerFolder ||
                drag.payload is DragPayload.DrawerApp ||
                drag.payload is DragPayload.DrawerShortcut ||
                drag.payload is DragPayload.DrawerContact ||
                drag.isDraggingOutOfFolder
            )
    ) {
        val isCancelling = hoverTarget == HoverTarget.BottomCancelZone
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(if (isCancelling) palette.dangerContainer else palette.dialogSurface)
                .border(
                    width = 1.5.dp,
                    color = if (isCancelling) Color.White else palette.borderStrong,
                    shape = RoundedCornerShape(999.dp)
                )
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {
            Text(
                text = if (isCancelling) "Release to cancel" else "Drag here to cancel",
                style = MaterialTheme.typography.labelLarge,
                color = if (isCancelling) Color.White else palette.textPrimary
            )
        }
    }

    if (drag.hasEnteredDragMode) {
        val foldersWithSmart = remember(launcherState.folders, launcherState.appUsageStats, appsByKey, resumeTick) {
            val smart = launcherState.resolveFolder(SmartFolders.MOST_USED_ID, appsByKey.keys)
            if (smart != null) launcherState.folders + (smart.id to smart) else launcherState.folders
        }
        DragFloatingPreview(
            payload = drag.payload,
            hoverTarget = hoverTarget,
            folders = foldersWithSmart,
            appsByKey = appsByKey,
            pinnedShortcuts = launcherState.pinnedShortcuts,
            shortcutIcons = ui.shortcutIcons,
            cachedContacts = launcherState.cachedContacts,
            cachedContactPhotos = ui.cachedContactPhotos,
            iconShape = launcherState.settings.iconShape,
            modifier = Modifier.offset {
                IntOffset(
                    x = (drag.currentPosition.x - 170f).roundToInt().coerceAtLeast(16),
                    y = (drag.currentPosition.y - 125f).roundToInt().coerceAtLeast(16)
                )
            }
        )
    }
}

@Composable
private fun LauncherInWindowOverlays(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    appsByKey: Map<String, AppInfo>,
    currentPageIndex: Int,
    topZoneHeightPx: Float,
    hasLockAccessibility: Boolean,
    resumeTick: Int,
    callbacks: LauncherActivityCallbacks,
    onEndDrag: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val launcherState = stateHolder.state
    val isLongPressHeld = ui.activeDrag != null && ui.activeDrag?.hasEnteredDragMode != true

    // In-window Open Folder overlay
    ui.openFolderTarget?.let { target ->
        val folder = launcherState.resolveFolder(target.folderId, appsByKey.keys)
        if (folder == null) {
            ui.openFolderTarget = null
        } else {
            val isLinked = launcherState.isFolderLinked(folder.id)
            val isSmart = SmartFolders.isSmartFolder(folder.id)
            val smartEntries = remember(
                isSmart,
                launcherState.appUsageStats,
                launcherState.pinnedShortcuts,
                launcherState.cachedContacts,
                launcherState.settings.mostUsedIncludeApps,
                launcherState.settings.mostUsedIncludeShortcuts,
                launcherState.settings.mostUsedIncludeContacts,
                launcherState.settings.mostUsedFolderLimit,
                appsByKey,
                resumeTick
            ) {
                if (isSmart) {
                    launcherState.topMostUsedEntries(
                        limit = launcherState.settings.mostUsedFolderLimit,
                        availableAppKeys = appsByKey.keys
                    )
                } else {
                    emptyList()
                }
            }
            val heldFolderTileKey = when (val p = ui.activeDrag?.payload) {
                is DragPayload.FolderApp -> "folder_app:${p.folderId}:${p.appKey}"
                is DragPayload.FolderShortcut -> "folder_sc:${p.folderId}:${p.shortcutId}"
                is DragPayload.FolderContact -> "folder_contact:${p.folderId}:${p.lookupKey}"
                else -> null
            }
            FolderOpenOverlay(
                folder = folder,
                isLinked = isLinked,
                location = target.location,
                isDraggingOutOfFolder = ui.activeDrag?.isDraggingOutOfFolder == true,
                heldFolderTileKey = heldFolderTileKey,
                anchorRect = target.anchorRect,
                smartMostUsedEntries = smartEntries,
                iconSizePercent = launcherState.settings.iconSizePercent,
                iconShape = launcherState.settings.iconShape,
                appsByKey = appsByKey,
                pinnedShortcuts = launcherState.pinnedShortcuts,
                shortcutIcons = ui.shortcutIcons,
                cachedContacts = launcherState.cachedContacts,
                cachedContactPhotos = ui.cachedContactPhotos,
                appWidgetHost = appWidgetHost,
                appWidgetManager = appWidgetManager,
                onDismiss = { ui.openFolderTarget = null },
                onLaunchApp = { app ->
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    stateHolder.recordAppLaunch(app.key)
                    callbacks.onLaunchApp(app)
                },
                onLaunchPinnedShortcut = { sc ->
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    stateHolder.recordShortcutLaunch(sc.id)
                    callbacks.onLaunchPinnedShortcut(sc)
                },
                onOpenContact = { contact ->
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    stateHolder.recordContactInteraction(contact)
                    callbacks.onOpenContact(contact)
                },
                onStartFolderDrag = { payload, startPos ->
                    ui.dismissImmediateOverlays()
                    ui.activeDrag = ActiveDrag(payload = payload, currentPosition = startPos)
                },
                onFolderDragDelta = { delta ->
                    ui.activeDrag = ui.activeDrag?.let { current ->
                        val nextPos = current.currentPosition + delta
                        val nextDist = current.totalDistancePx + delta.getDistance()
                        val p = current.payload
                        val isDrawerFolderItem =
                            (p is DragPayload.FolderApp && p.fromLocation == FolderLocation.DRAWER) ||
                                (p is DragPayload.FolderShortcut && p.fromLocation == FolderLocation.DRAWER) ||
                                (p is DragPayload.FolderContact && p.fromLocation == FolderLocation.DRAWER)
                        val shouldPromote = current.promotedToHome ||
                            (isDrawerFolderItem && nextDist >= 18f && nextPos.y < topZoneHeightPx)
                        current.copy(
                            currentPosition = nextPos,
                            totalDistancePx = nextDist,
                            promotedToHome = shouldPromote
                        )
                    }
                },
                onEndFolderDrag = onEndDrag,
                onCancelFolderDrag = { ui.activeDrag = null },
                onRenameClick = { ui.renameFolderId = folder.id },
                onManageAppsClick = { ui.manageAppsFolderId = folder.id },
                onAddWidgetClick = { ui.widgetPickerDestination = WidgetDestination.FolderTarget(folder.id) },
                onAddShortcutClick = if (!isSmart) {
                    { ui.shortcutPickerDestination = PinDestination.FolderTarget(folder.id) }
                } else {
                    null
                },
                onAddContactClick = if (!isSmart) {
                    { ui.contactPickerDestination = PinDestination.FolderTarget(folder.id) }
                } else {
                    null
                },
                defaultRemoveWidgetPadding = launcherState.settings.removeWidgetPadding,
                onResizeFolderWidget = { fwId, deltaDp -> stateHolder.resizeFolderWidget(folder.id, fwId, deltaDp) },
                onOpenFolderWidgetSettings = { appWidgetId -> callbacks.onOpenWidgetSettings(appWidgetId) },
                onToggleFolderWidgetPadding = { fwId -> stateHolder.toggleFolderWidgetPadding(folder.id, fwId) },
                onMoveFolderWidgetToHome = { fwId ->
                    if (stateHolder.moveFolderWidgetToHome(folder.id, fwId, currentPageIndex)) {
                        ui.openFolderTarget = null
                        ui.isDrawerOpen = false
                        callbacks.onShowToast("Moved widget to Page ${currentPageIndex + 1}")
                    }
                },
                onRebindFolderWidget = { fw ->
                    fw.providerComponent?.let { comp ->
                        callbacks.onRequestRebindWidget(
                            comp,
                            WidgetDestination.RebindFolderWidget(folder.id, fw.id)
                        )
                    }
                },
                onRemoveFolderWidget = { fwId -> stateHolder.removeWidgetFromFolder(folder.id, fwId) },
                onLinkToggle = {
                    if (target.location == FolderLocation.DRAWER) {
                        if (stateHolder.linkFolderToHome(folder.id, currentPageIndex)) {
                            callbacks.onShowToast("Pinned '${folder.name}' to Home Screen")
                        }
                    } else {
                        if (stateHolder.linkFolderToDrawer(folder.id)) {
                            callbacks.onShowToast("Shown '${folder.name}' in App Drawer")
                        }
                    }
                },
                onDeleteOrUnlinkClick = {
                    ui.openFolderTarget = null
                    if (isLinked || isSmart) {
                        if (target.location == FolderLocation.HOME) {
                            stateHolder.unlinkFolderFromHome(folder.id)
                            callbacks.onShowToast("Removed '${folder.name}' from Home")
                        } else {
                            stateHolder.unlinkFolderFromDrawer(folder.id)
                            callbacks.onShowToast("Hidden '${folder.name}' from Drawer")
                        }
                    } else {
                        stateHolder.deleteFolderEverywhere(folder.id)
                        callbacks.onShowToast("Deleted '${folder.name}'")
                    }
                },
                onDeleteEverywhereClick = if (!isSmart) {
                    {
                        ui.openFolderTarget = null
                        stateHolder.deleteFolderEverywhere(folder.id)
                        callbacks.onShowToast("Deleted '${folder.name}'")
                    }
                } else {
                    null
                },
                onResetMostUsedClick = if (isSmart) {
                    {
                        stateHolder.clearAppLaunchCounts()
                        callbacks.onShowToast("Most-used history cleared")
                    }
                } else {
                    null
                }
            )
        }
    }

    // In-window App Long-Press overlay
    ui.appMenuTarget?.let { target ->
        val currentFolder = target.folderId?.let { launcherState.folders[it] }
        AppLongPressMenuOverlay(
            app = target.app,
            shortcuts = ui.appMenuShortcuts,
            hasShortcutPermission = ui.hasShortcutPermission,
            isOnHomeContext = target.homeItemId != null,
            inUserFolderName = currentFolder?.name,
            isPointerStillDown = isLongPressHeld,
            anchorRect = target.anchorRect,
            folders = launcherState.folders.values.sortedBy { it.name.lowercase() },
            onDismiss = { ui.appMenuTarget = null },
            onLaunchShortcut = { shortcut ->
                val cachedShortcut = AppRepository.buildPinnedShortcutFromShortcutInfo(context, shortcut.shortcutInfo)
                stateHolder.recordAppShortcutLaunch(cachedShortcut)
                ui.openFolderTarget = null
                ui.isDrawerOpen = false
                callbacks.onLaunchShortcut(shortcut)
            },
            onPinShortcutToHome = { shortcut ->
                val pinned = AppRepository.buildPinnedShortcutFromShortcutInfo(context, shortcut.shortcutInfo)
                stateHolder.addPinnedShortcutToHome(pinned, currentPageIndex)
                syncPinnedShortcutsForPkg(context, stateHolder, pinned.packageName)
                callbacks.onShowToast("Pinned '${pinned.label}' to Page ${currentPageIndex + 1}")
            },
            onPinShortcutToDrawer = { shortcut ->
                val pinned = AppRepository.buildPinnedShortcutFromShortcutInfo(context, shortcut.shortcutInfo)
                stateHolder.addPinnedShortcutToDrawer(pinned)
                syncPinnedShortcutsForPkg(context, stateHolder, pinned.packageName)
                callbacks.onShowToast("Added '${pinned.label}' to App Drawer")
            },
            onPinShortcutToFolder = { shortcut, folderId ->
                val pinned = AppRepository.buildPinnedShortcutFromShortcutInfo(context, shortcut.shortcutInfo)
                if (stateHolder.addPinnedShortcutToFolder(pinned, folderId)) {
                    syncPinnedShortcutsForPkg(context, stateHolder, pinned.packageName)
                    val fName = launcherState.folders[folderId]?.name ?: "folder"
                    callbacks.onShowToast("Added '${pinned.label}' to $fName")
                }
            },
            onPinOrRemoveHome = {
                if (target.homeItemId != null) {
                    stateHolder.removeHomeItem(target.homeItemId)
                } else {
                    val added = stateHolder.addAppToHome(target.app.key, currentPageIndex)
                    callbacks.onShowToast(
                        if (added) "Pinned '${target.app.label}' to Page ${currentPageIndex + 1}"
                        else "'${target.app.label}' is already on this page"
                    )
                }
            },
            onRemoveFromCurrentFolder = if (currentFolder != null) {
                {
                    stateHolder.removeAppFromFolder(currentFolder.id, target.app.key)
                    callbacks.onShowToast("Removed from ${currentFolder.name}")
                }
            } else {
                null
            },
            onAddToFolder = { folderId ->
                stateHolder.addAppToFolder(folderId, target.app.key)
                val folderName = launcherState.folders[folderId]?.name ?: "folder"
                callbacks.onShowToast("Added to $folderName")
            },
            onAppInfo = { callbacks.onOpenAppInfo(target.app) },
            onUninstall = { callbacks.onUninstallApp(target.app) },
            onRemoveFromRecentSearches = target.recentSearchItemId?.let { recentId ->
                {
                    stateHolder.removeRecentSearchItem(recentId)
                    callbacks.onShowToast("Removed from recent searches")
                }
            }
        )
    }

    // In-window Folder Long-Press overlay
    ui.folderOptionsTarget?.let { target ->
        val folder = launcherState.resolveFolder(target.folderId, appsByKey.keys)
        if (folder == null) {
            ui.folderOptionsTarget = null
        } else {
            val isSmart = SmartFolders.isSmartFolder(folder.id)
            FolderOptionsOverlay(
                folder = folder,
                location = target.location,
                isLinked = launcherState.isFolderLinked(folder.id),
                isPointerStillDown = isLongPressHeld,
                anchorRect = target.anchorRect,
                onDismiss = { ui.folderOptionsTarget = null },
                onOpen = { ui.openFolderTarget = target },
                onAddWidget = { ui.widgetPickerDestination = WidgetDestination.FolderTarget(folder.id) },
                onRename = { ui.renameFolderId = folder.id },
                onManageApps = { ui.manageAppsFolderId = folder.id },
                onLinkToOther = {
                    if (target.location == FolderLocation.DRAWER) {
                        if (stateHolder.linkFolderToHome(folder.id, currentPageIndex)) {
                            callbacks.onShowToast("Linked '${folder.name}' to Home Screen")
                        }
                    } else {
                        if (stateHolder.linkFolderToDrawer(folder.id)) {
                            callbacks.onShowToast("Linked '${folder.name}' to App Drawer")
                        }
                    }
                },
                onUnlinkCurrent = {
                    if (target.location == FolderLocation.HOME) {
                        stateHolder.unlinkFolderFromHome(folder.id)
                        callbacks.onShowToast("Removed from Home")
                    } else {
                        stateHolder.unlinkFolderFromDrawer(folder.id)
                        callbacks.onShowToast("Hidden from Drawer")
                    }
                },
                onDeleteEverywhere = {
                    stateHolder.deleteFolderEverywhere(folder.id)
                    callbacks.onShowToast("Deleted '${folder.name}'")
                },
                onResetMostUsed = if (isSmart) {
                    {
                        stateHolder.clearAppLaunchCounts()
                        callbacks.onShowToast("Most-used history cleared")
                    }
                } else {
                    null
                },
                onRemoveFromRecentSearches = target.recentSearchItemId?.let { recentId ->
                    {
                        stateHolder.removeRecentSearchItem(recentId)
                        callbacks.onShowToast("Removed from recent searches")
                    }
                }
            )
        }
    }

    // In-window Lock Screen Shortcut Long-Press overlay
    ui.lockOptionsItemId?.let { lockId ->
        LockShortcutOptionsOverlay(
            hasAccessibilityEnabled = hasLockAccessibility,
            isPointerStillDown = isLongPressHeld,
            anchorRect = ui.lockOptionsAnchorRect,
            onDismiss = {
                ui.lockOptionsItemId = null
                ui.lockOptionsAnchorRect = null
            },
            onLockNow = callbacks.onLockScreen,
            onOpenAccessibilitySettings = callbacks.onOpenAccessibilitySettings,
            onRemoveFromHome = { stateHolder.removeHomeItem(lockId) }
        )
    }

    // In-window Pinned Shortcut Long-Press overlay
    ui.shortcutMenuTarget?.let { target ->
        val sc = launcherState.pinnedShortcuts[target.shortcutId]
        if (sc == null) {
            ui.shortcutMenuTarget = null
        } else {
            val parentIcon = appsByKey.values.firstOrNull { it.packageName == sc.packageName }?.icon
            PinnedShortcutOptionsOverlay(
                shortcut = sc,
                icon = ui.shortcutIcons[sc.id],
                parentAppIcon = parentIcon,
                iconShape = launcherState.settings.iconShape,
                isOnHomeContext = target.homeItemId != null,
                isInDrawerContext = target.isInDrawer,
                isAlreadyInDrawer = launcherState.isShortcutInDrawer(sc.id),
                isMostUsedOnly = target.isMostUsedOnly,
                isPointerStillDown = isLongPressHeld,
                anchorRect = target.anchorRect,
                folders = launcherState.folders.values.sortedBy { it.name.lowercase() },
                onDismiss = { ui.shortcutMenuTarget = null },
                onOpen = {
                    ui.openFolderTarget = null
                    ui.isDrawerOpen = false
                    stateHolder.recordShortcutLaunch(sc.id)
                    callbacks.onLaunchPinnedShortcut(sc)
                },
                onMoveToHome = when {
                    target.folderId != null -> {
                        {
                            if (stateHolder.moveFolderShortcutToHome(target.folderId, sc.id, currentPageIndex)) {
                                ui.openFolderTarget = null
                                ui.isDrawerOpen = false
                                callbacks.onShowToast("Moved '${sc.label}' to Page ${currentPageIndex + 1}")
                            }
                        }
                    }
                    target.isInDrawer || target.isMostUsedOnly -> {
                        {
                            val added = stateHolder.pinDrawerShortcutToHome(sc.id, currentPageIndex)
                            syncPinnedShortcutsForPkg(context, stateHolder, sc.packageName)
                            callbacks.onShowToast(
                                if (added) "Pinned '${sc.label}' to Page ${currentPageIndex + 1}"
                                else "'${sc.label}' is already on this page"
                            )
                        }
                    }
                    else -> null
                },
                onAddToDrawer = if (!target.isInDrawer) {
                    {
                        if (stateHolder.linkPinnedShortcutToDrawer(sc.id)) {
                            syncPinnedShortcutsForPkg(context, stateHolder, sc.packageName)
                            callbacks.onShowToast("Added '${sc.label}' to App Drawer")
                        } else {
                            callbacks.onShowToast("'${sc.label}' is already in App Drawer")
                        }
                    }
                } else {
                    null
                },
                onMoveToFolder = { folderId ->
                    if (stateHolder.dropPinnedShortcutIntoFolder(
                            folderId = folderId,
                            shortcutId = sc.id,
                            draggedHomeItemId = target.homeItemId,
                            removeFromDrawer = target.isInDrawer
                        )
                    ) {
                        syncPinnedShortcutsForPkg(context, stateHolder, sc.packageName)
                        val fName = launcherState.folders[folderId]?.name ?: "folder"
                        callbacks.onShowToast("Moved '${sc.label}' into $fName")
                    }
                },
                onRemove = {
                    val pkg = sc.packageName
                    when {
                        target.homeItemId != null -> {
                            stateHolder.removeHomeItem(target.homeItemId)
                            callbacks.onShowToast("Removed '${sc.label}' from Home")
                        }
                        target.folderId != null -> {
                            stateHolder.removeShortcutFromFolder(target.folderId, sc.id)
                            callbacks.onShowToast("Removed '${sc.label}' from folder")
                        }
                        target.isMostUsedOnly -> {
                            stateHolder.removeFromMostUsed(MostUsedKeys.forShortcut(sc.id))
                            callbacks.onShowToast("Removed '${sc.label}' from Most Used")
                        }
                        target.isInDrawer -> {
                            stateHolder.removeShortcutFromDrawer(sc.id)
                            callbacks.onShowToast("Removed '${sc.label}' from App Drawer")
                        }
                    }
                    syncPinnedShortcutsForPkg(context, stateHolder, pkg)
                },
                onRemoveFromRecentSearches = target.recentSearchItemId?.let { recentId ->
                    {
                        stateHolder.removeRecentSearchItem(recentId)
                        callbacks.onShowToast("Removed from recent searches")
                    }
                }
            )
        }
    }

    // In-window Contact Long-Press overlay
    ui.contactMenuTarget?.let { target ->
        val contact = target.contact
        val usageKey = MostUsedKeys.forContact(contact.lookupKey)
        val isInMostUsed = usageKey in launcherState.appUsageStats
        val photo = ui.cachedContactPhotos[contact.lookupKey]
            ?: ui.contactSearchResults.firstOrNull { it.lookupKey == contact.lookupKey }?.photo
        val canRemove = target.homeItemId != null ||
            target.folderId != null ||
            target.isInDrawer ||
            (target.isMostUsedOnly && isInMostUsed) ||
            (!target.isInDrawer && target.homeItemId == null && target.folderId == null && isInMostUsed)

        ContactOptionsOverlay(
            contact = contact,
            photo = photo,
            iconShape = launcherState.settings.iconShape,
            isOnHomeContext = target.homeItemId != null,
            isInDrawerContext = target.isInDrawer,
            isInFolderContext = target.folderId != null,
            isAlreadyInDrawer = launcherState.isContactInDrawer(contact.lookupKey),
            isInMostUsed = isInMostUsed,
            isPointerStillDown = isLongPressHeld,
            anchorRect = target.anchorRect,
            folders = launcherState.folders.values.sortedBy { it.name.lowercase() },
            onDismiss = { ui.contactMenuTarget = null },
            onOpenContact = {
                ui.openFolderTarget = null
                ui.isDrawerOpen = false
                ui.drawerAutoFocusSearch = false
                ui.drawerSearchQuery = ""
                stateHolder.recordContactInteraction(contact)
                callbacks.onOpenContact(contact)
            },
            onDial = if (!contact.primaryPhone.isNullOrBlank()) {
                {
                    ui.openFolderTarget = null
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    ui.drawerSearchQuery = ""
                    stateHolder.recordContactInteraction(contact)
                    callbacks.onDialContact(contact.primaryPhone)
                }
            } else {
                null
            },
            onMessage = if (!contact.primaryPhone.isNullOrBlank()) {
                {
                    ui.openFolderTarget = null
                    ui.isDrawerOpen = false
                    ui.drawerAutoFocusSearch = false
                    ui.drawerSearchQuery = ""
                    stateHolder.recordContactInteraction(contact)
                    callbacks.onMessageContact(contact.primaryPhone)
                }
            } else {
                null
            },
            onPinOrMoveToHome = if (target.homeItemId == null) {
                {
                    if (target.folderId != null) {
                        if (stateHolder.moveFolderContactToHome(target.folderId, contact.lookupKey, currentPageIndex)) {
                            ui.openFolderTarget = null
                            ui.isDrawerOpen = false
                            callbacks.onShowToast("Moved '${contact.displayName}' to Page ${currentPageIndex + 1}")
                        } else {
                            callbacks.onShowToast("'${contact.displayName}' is already on this page")
                        }
                    } else {
                        val added = stateHolder.addContactToHome(contact, currentPageIndex)
                        callbacks.onShowToast(
                            if (added) "Pinned '${contact.displayName}' to Page ${currentPageIndex + 1}"
                            else "'${contact.displayName}' is already on this page"
                        )
                    }
                }
            } else {
                null
            },
            onAddToDrawer = if (!target.isInDrawer && !launcherState.isContactInDrawer(contact.lookupKey)) {
                {
                    stateHolder.addContactToDrawer(contact)
                    callbacks.onShowToast("Added '${contact.displayName}' to App Drawer")
                }
            } else {
                null
            },
            onMoveToFolder = { folderId ->
                val moved = if (target.homeItemId != null || target.folderId != null || target.isInDrawer) {
                    stateHolder.dropContactIntoFolder(
                        folderId = folderId,
                        lookupKey = contact.lookupKey,
                        draggedHomeItemId = target.homeItemId,
                        sourceFolderId = target.folderId,
                        removeFromDrawer = target.isInDrawer
                    )
                } else {
                    stateHolder.addContactToFolder(contact, folderId)
                }
                if (moved) {
                    val fName = launcherState.folders[folderId]?.name ?: "folder"
                    callbacks.onShowToast("Added '${contact.displayName}' to $fName")
                }
            },
            onRemove = if (canRemove) {
                {
                    when {
                        target.homeItemId != null -> {
                            stateHolder.removeHomeItem(target.homeItemId)
                            callbacks.onShowToast("Removed '${contact.displayName}' from Home")
                        }
                        target.folderId != null -> {
                            stateHolder.removeContactFromFolder(target.folderId, contact.lookupKey)
                            callbacks.onShowToast("Removed '${contact.displayName}' from folder")
                        }
                        target.isInDrawer -> {
                            stateHolder.removeContactFromDrawer(contact.lookupKey)
                            callbacks.onShowToast("Removed '${contact.displayName}' from App Drawer")
                        }
                        isInMostUsed -> {
                            stateHolder.removeFromMostUsed(usageKey)
                            callbacks.onShowToast("Removed '${contact.displayName}' from Most Used")
                        }
                    }
                }
            } else {
                null
            },
            onRemoveFromRecentSearches = target.recentSearchItemId?.let { recentId ->
                {
                    stateHolder.removeRecentSearchItem(recentId)
                    callbacks.onShowToast("Removed from recent searches")
                }
            }
        )
    }
}

@Composable
private fun LauncherDialogsHost(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    pagerState: PagerState,
    scope: CoroutineScope,
    currentPageIndex: Int,
    pendingSystemPinRequest: LauncherApps.PinItemRequest?,
    pendingLegacyPinRequest: LegacyShortcutRequest?,
    hasNotificationAccess: Boolean,
    hasLockAccessibility: Boolean,
    hasLocationPermission: Boolean,
    hasContactsPermission: Boolean,
    callbacks: LauncherActivityCallbacks
) {
    val context = LocalContext.current
    val launcherState = stateHolder.state

    // Pin an app shortcut directly from App Drawer search results
    ui.pendingPinSearchShortcut?.let { item ->
        ConfirmExternalPinDialog(
            isWidget = false,
            title = item.label,
            sourceAppName = item.appName,
            previewIcon = item.icon,
            currentPageIndex = currentPageIndex,
            folders = launcherState.folders.values.sortedBy { it.name.lowercase() },
            onDismiss = { ui.pendingPinSearchShortcut = null },
            onConfirm = { dest ->
                ui.pendingPinSearchShortcut = null
                val pinned = AppRepository.buildPinnedShortcutFromShortcutInfo(context, item.shortcutInfo)
                when (dest) {
                    is PinDestination.HomePageTarget -> {
                        stateHolder.addPinnedShortcutToHome(pinned, dest.pageIndex)
                        callbacks.onShowToast("Shortcut '${pinned.label}' added to Page ${dest.pageIndex + 1}")
                    }
                    is PinDestination.FolderTarget -> {
                        stateHolder.addPinnedShortcutToFolder(pinned, dest.folderId)
                        val fName = launcherState.folders[dest.folderId]?.name ?: "folder"
                        callbacks.onShowToast("Shortcut '${pinned.label}' added to $fName")
                    }
                    PinDestination.DrawerTarget -> {
                        stateHolder.addPinnedShortcutToDrawer(pinned)
                        callbacks.onShowToast("Shortcut '${pinned.label}' added to App Drawer")
                    }
                }
                syncPinnedShortcutsForPkg(context, stateHolder, pinned.packageName)
            }
        )
    }

    // External app Pin Shortcut / Pin Widget confirmation dialog (Android O+ PinItemRequest)
    pendingSystemPinRequest?.let { req ->
        val isWidget = req.requestType == LauncherApps.PinItemRequest.REQUEST_TYPE_APPWIDGET
        val pm = context.packageManager
        val previewInfo = remember(req, launcherState.settings.iconShape, launcherState.settings.reshapeLegacyIcons) {
            if (isWidget) {
                val info = req.getAppWidgetProviderInfo(context)
                val label = info?.loadLabel(pm)?.trim().orEmpty().ifEmpty { "Widget" }
                val pkg = info?.provider?.packageName.orEmpty()
                val appName = runCatching {
                    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                }.getOrDefault(pkg)
                val drawable = runCatching {
                    info?.loadPreviewImage(context, DisplayMetrics.DENSITY_MEDIUM)
                        ?: info?.loadIcon(context, DisplayMetrics.DENSITY_MEDIUM)
                }.getOrNull()
                Triple(label, appName, drawable?.toImageBitmap(128))
            } else {
                val info = req.shortcutInfo
                val label = (info?.shortLabel ?: info?.longLabel)?.toString()?.trim().orEmpty().ifEmpty { "Shortcut" }
                val pkg = info?.`package`.orEmpty()
                val appName = runCatching {
                    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                }.getOrDefault(pkg)
                val launcherApps = context.getSystemService(LauncherApps::class.java)
                val drawable = if (info != null && launcherApps != null) {
                    runCatching {
                        launcherApps.getShortcutIconDrawable(info, context.resources.displayMetrics.densityDpi)
                    }.getOrNull()
                } else {
                    null
                }
                val bmp = drawable?.toShapedIconBitmap(
                    sizePx = 128,
                    iconShape = launcherState.settings.iconShape,
                    reshapeLegacy = launcherState.settings.reshapeLegacyIcons
                )
                Triple(label, appName, bmp)
            }
        }

        ConfirmExternalPinDialog(
            isWidget = isWidget,
            title = previewInfo.first,
            sourceAppName = previewInfo.second,
            previewIcon = previewInfo.third,
            currentPageIndex = currentPageIndex,
            folders = launcherState.folders.values.sortedBy { it.name.lowercase() },
            onDismiss = callbacks.onDismissSystemPinRequest,
            onConfirm = { dest -> callbacks.onAcceptSystemPinRequest(req, dest) }
        )
    }

    // Legacy INSTALL_SHORTCUT confirmation dialog
    pendingLegacyPinRequest?.let { legacyReq ->
        val sc = legacyReq.shortcut
        val legacyPreview = remember(sc, launcherState.settings.iconShape, launcherState.settings.reshapeLegacyIcons) {
            sc.iconBase64?.let { b64 ->
                runCatching {
                    val bytes = Base64.decode(b64, Base64.DEFAULT)
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@runCatching null
                    BitmapDrawable(context.resources, bmp).toShapedIconBitmap(
                        sizePx = 128,
                        iconShape = launcherState.settings.iconShape,
                        reshapeLegacy = launcherState.settings.reshapeLegacyIcons
                    )
                }.getOrNull()
            }
        }
        val sourceApp = remember(sc.packageName) {
            if (sc.packageName.isBlank()) "" else runCatching {
                val pm = context.packageManager
                pm.getApplicationLabel(pm.getApplicationInfo(sc.packageName, 0)).toString()
            }.getOrDefault(sc.packageName)
        }
        ConfirmExternalPinDialog(
            isWidget = false,
            title = sc.label,
            sourceAppName = sourceApp,
            previewIcon = legacyPreview,
            currentPageIndex = currentPageIndex,
            folders = launcherState.folders.values.sortedBy { it.name.lowercase() },
            onDismiss = { LegacyPinShortcutHub.consume() },
            onConfirm = { dest ->
                LegacyPinShortcutHub.consume()
                when (dest) {
                    is PinDestination.HomePageTarget -> {
                        stateHolder.addPinnedShortcutToHome(sc, dest.pageIndex)
                        callbacks.onShowToast("Shortcut '${sc.label}' added to Home")
                    }
                    is PinDestination.FolderTarget -> {
                        stateHolder.addPinnedShortcutToFolder(sc, dest.folderId)
                        val fName = launcherState.folders[dest.folderId]?.name ?: "folder"
                        callbacks.onShowToast("Shortcut '${sc.label}' added to $fName")
                    }
                    PinDestination.DrawerTarget -> {
                        stateHolder.addPinnedShortcutToDrawer(sc)
                        callbacks.onShowToast("Shortcut '${sc.label}' added to App Drawer")
                    }
                }
            }
        )
    }

    if (ui.isHomeMenuOpen) {
        HomeBackgroundMenuDialog(
            currentPageIndex = currentPageIndex,
            pageCount = launcherState.pages.size,
            isPrimaryPage = currentPageIndex == launcherState.safePrimaryPageIndex,
            isVerticalScrollEnabled = launcherState.isPageVerticallyScrollable(currentPageIndex),
            hasMostUsedFolderOnHome = launcherState.isFolderOnHome(SmartFolders.MOST_USED_ID),
            onDismiss = { ui.isHomeMenuOpen = false },
            onAddWidget = { ui.widgetPickerDestination = WidgetDestination.HomePageTarget(currentPageIndex) },
            onAddShortcut = { ui.shortcutPickerDestination = PinDestination.HomePageTarget(currentPageIndex) },
            onAddContact = { ui.contactPickerDestination = PinDestination.HomePageTarget(currentPageIndex) },
            onAddNotificationCard = {
                stateHolder.addNotificationCardToHome(currentPageIndex)
                callbacks.onShowToast("Notification widget added")
            },
            onAddAppDrawerCard = {
                stateHolder.addAppDrawerCardToHome(currentPageIndex)
                callbacks.onShowToast("App Drawer widget added")
            },
            onAddLockShortcut = {
                stateHolder.addLockShortcutToHome(currentPageIndex)
                callbacks.onShowToast("Lock Screen shortcut added")
            },
            onAddMostUsedFolder = {
                if (stateHolder.linkFolderToHome(SmartFolders.MOST_USED_ID, currentPageIndex)) {
                    callbacks.onShowToast("Most Used folder added")
                }
            },
            onAddFolder = { ui.creatingFolderLocation = FolderLocation.HOME },
            onAddPageLeft = {
                stateHolder.addHomePageAtLeft()
                if (pagerState.currentPage != 0) {
                    scope.launch { pagerState.animateScrollToPage(0) }
                }
                callbacks.onShowToast("Added page on left")
            },
            onAddPageRight = {
                val newIdx = stateHolder.addHomePage()
                scope.launch { pagerState.animateScrollToPage(newIdx) }
            },
            onToggleVerticalScroll = { enabled ->
                stateHolder.setPageVerticalScroll(currentPageIndex, enabled)
                callbacks.onShowToast(
                    if (enabled) "Page ${currentPageIndex + 1}: Vertical scroll enabled"
                    else "Page ${currentPageIndex + 1}: Vertical scroll disabled"
                )
            },
            onSetAsPrimaryPage = {
                stateHolder.setPrimaryHomePage(currentPageIndex)
                callbacks.onShowToast("Page ${currentPageIndex + 1} set as main Home page")
            },
            onRemoveCurrentPage = {
                val targetPage = currentPageIndex
                if (stateHolder.removeHomePage(targetPage)) {
                    scope.launch { pagerState.scrollToPage((targetPage - 1).coerceAtLeast(0)) }
                }
            },
            onChangeWallpaper = callbacks.onChangeWallpaper,
            onOpenSettings = { ui.isSettingsOpen = true }
        )
    }

    if (ui.isSettingsOpen) {
        LauncherSettingsDialog(
            settings = launcherState.settings,
            pages = launcherState.pages,
            primaryPageIndex = launcherState.safePrimaryPageIndex,
            notificationRuleCount = launcherState.notificationRules.count { it.enabled },
            hasNotificationAccess = hasNotificationAccess,
            hasLockAccessibility = hasLockAccessibility,
            hasContactsPermission = hasContactsPermission,
            onDismiss = { ui.isSettingsOpen = false },
            onToggleClockAndDate = { stateHolder.setShowClockAndDate(it) },
            onTogglePageIndicator = { stateHolder.setShowPageIndicator(it) },
            onHomeHorizontalMarginChange = { stateHolder.setHomeHorizontalMarginDp(it) },
            onHomeVerticalMarginChange = { stateHolder.setHomeVerticalMarginDp(it) },
            onIconTilePaddingChange = { stateHolder.setIconTilePaddingDp(it) },
            onResetLayoutSpacing = {
                stateHolder.resetLayoutSpacing()
                callbacks.onShowToast("Margins & padding reset to defaults")
            },
            onToggleHideDrawerFolderApps = { stateHolder.setHideAppsInDrawerFolders(it) },
            onToggleSubGridPositioning = { stateHolder.setSubGridPositioning(it) },
            onToggleShowMostUsedAppsInDrawer = { stateHolder.setShowMostUsedAppsInDrawer(it) },
            onToggleShowMostUsedFolderInDrawer = { stateHolder.setShowMostUsedFolderInDrawer(it) },
            onToggleMostUsedIncludeApps = { stateHolder.setMostUsedIncludeApps(it) },
            onToggleMostUsedIncludeShortcuts = { stateHolder.setMostUsedIncludeShortcuts(it) },
            onToggleMostUsedIncludeContacts = { stateHolder.setMostUsedIncludeContacts(it) },
            onMostUsedFolderLimitChange = { stateHolder.setMostUsedFolderLimit(it) },
            onToggleShowRecentSearchesInDrawer = { stateHolder.setShowRecentSearchesInDrawer(it) },
            onRecentSearchLimitChange = { stateHolder.setRecentSearchLimit(it) },
            onRecentSearchStyleChange = { stateHolder.setRecentSearchStyle(it) },
            onRecentSearchCornerRadiusChange = { stateHolder.setRecentSearchCornerRadiusDp(it) },
            onClearRecentSearches = {
                stateHolder.clearRecentSearchItems()
                callbacks.onShowToast("Recent searches cleared")
            },
            onResetMostUsedHistory = {
                stateHolder.clearAppLaunchCounts()
                callbacks.onShowToast("Most-used history cleared")
            },
            onIconSizePercentChange = { stateHolder.setIconSizePercent(it) },
            onIconShapeChange = { stateHolder.setIconShape(it) },
            onToggleReshapeLegacyIcons = { stateHolder.setReshapeLegacyIcons(it) },
            onToggleRemoveWidgetPadding = { stateHolder.setRemoveWidgetPadding(it) },
            onTogglePageVerticalScroll = { pageIdx, enabled -> stateHolder.setPageVerticalScroll(pageIdx, enabled) },
            onFloatingSearchButtonPositionChange = { stateHolder.setFloatingSearchButtonPosition(it) },
            onToggleTransparentStatusBar = { stateHolder.setTransparentStatusBar(it) },
            onToggleTransparentNavigationBar = { stateHolder.setTransparentNavigationBar(it) },
            onThemeModeChange = { stateHolder.setThemeMode(it) },
            onWallpaperThemeVariantChange = { stateHolder.setWallpaperThemeVariant(it) },
            onWallpaperColorSourceChange = { stateHolder.setWallpaperColorSource(it) },
            onThemeAccentChange = { stateHolder.setThemeAccent(it) },
            onSurfaceOpacityChange = { stateHolder.setSurfaceOpacityPercent(it) },
            onToggleHideOngoingNotifications = { stateHolder.setHideOngoingNotifications(it) },
            onToggleNotificationDynamicHeight = { stateHolder.setNotificationDynamicHeight(it) },
            onNotificationMaxHeightChange = { stateHolder.setNotificationMaxHeightDp(it) },
            onToggleNotificationSwipeToCancel = { stateHolder.setNotificationSwipeToCancel(it) },
            onSetNotificationCloseButtonMode = { show, onLeft ->
                stateHolder.setNotificationCloseButtonMode(show, onLeft)
            },
            onNotificationCornerRadiusChange = { stateHolder.setNotificationCornerRadiusDp(it) },
            onOpenNotificationRules = { ui.isNotificationRulesOpen = true },
            onToggleShowWeatherInNotificationCard = { stateHolder.setShowWeatherInNotificationCard(it) },
            onConfigureWeatherClick = { ui.isWeatherConfigOpen = true },
            onToggleShowCalendarInNotificationCard = { stateHolder.setShowCalendarInNotificationCard(it) },
            onCalendarEventCountChange = { stateHolder.setCalendarEventCount(it) },
            onHomeGridSizeChange = { cols, rows -> stateHolder.setHomeGridSize(cols, rows) },
            onDrawerColumnsChange = { cols -> stateHolder.setDrawerColumns(cols) },
            onOpenNotificationAccessSettings = callbacks.onOpenNotificationAccessSettings,
            onOpenAccessibilitySettings = callbacks.onOpenAccessibilitySettings,
            onRequestContactsPermission = callbacks.onRequestContactsPermission,
            onBackupLayout = callbacks.onBackupLayout,
            onRestoreLayout = callbacks.onRestoreLayout,
            onOpenDefaultHomeSettings = callbacks.onOpenDefaultHomeSettings,
            onRestartLauncher = callbacks.onRestartLauncher
        )
    }

    if (ui.isNotificationRulesOpen) {
        NotificationRulesDialog(
            rules = launcherState.notificationRules,
            onDismiss = { ui.isNotificationRulesOpen = false },
            onCreateRule = {
                ui.notificationRuleEditorSeed = NotificationRuleEditorSeed()
            },
            onEditRule = { rule ->
                ui.notificationRuleEditorSeed = NotificationRuleEditorSeed(existingRule = rule)
            },
            onToggleRule = { ruleId, enabled ->
                stateHolder.toggleNotificationRuleEnabled(ruleId, enabled)
            },
            onDeleteRule = { ruleId ->
                stateHolder.deleteNotificationRule(ruleId)
                callbacks.onShowToast("Rule deleted")
            }
        )
    }

    ui.notificationRuleEditorSeed?.let { seed ->
        NotificationRuleEditorDialog(
            seed = seed,
            allApps = ui.allApps,
            onDismiss = { ui.notificationRuleEditorSeed = null },
            onSave = { savedRule ->
                stateHolder.addOrUpdateNotificationRule(savedRule)
                ui.notificationRuleEditorSeed = null
                callbacks.onShowToast("Saved rule '${savedRule.name}'")
            }
        )
    }

    if (ui.isWeatherConfigOpen) {
        WeatherConfigDialog(
            currentApiKey = launcherState.settings.weatherApiKey,
            currentManualLocation = launcherState.settings.weatherManualLocation,
            currentUseFahrenheit = launcherState.settings.weatherUseFahrenheit,
            currentUpdateIntervalMinutes = launcherState.settings.weatherUpdateIntervalMinutes,
            hasLocationPermission = hasLocationPermission,
            onDismiss = { ui.isWeatherConfigOpen = false },
            onRequestLocationPermission = callbacks.onRequestLocationPermission,
            onSave = { key, location, fahrenheit, intervalMinutes ->
                stateHolder.setWeatherConfig(key, location, fahrenheit, intervalMinutes)
                ui.weatherRefreshTick++
            }
        )
    }

    if (ui.isClockHideConfirmOpen) {
        AlertDialog(
            onDismissRequest = { ui.isClockHideConfirmOpen = false },
            title = { Text("Hide clock & date?") },
            text = { Text("You can re-enable it anytime via Long-press Home > Launcher settings.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        ui.isClockHideConfirmOpen = false
                        stateHolder.setShowClockAndDate(false)
                    }
                ) { Text("Hide") }
            },
            dismissButton = {
                TextButton(onClick = { ui.isClockHideConfirmOpen = false }) { Text("Cancel") }
            }
        )
    }

    ui.movingWidgetToFolderId?.let { widgetItemId ->
        PickFolderForWidgetDialog(
            folders = launcherState.folders.values.sortedBy { it.name.lowercase() },
            onDismiss = { ui.movingWidgetToFolderId = null },
            onSelectFolder = { folder ->
                if (ui.resizingWidgetId == widgetItemId) ui.resizingWidgetId = null
                if (stateHolder.moveHomeWidgetToFolder(widgetItemId, folder.id)) {
                    callbacks.onShowToast("Moved widget into ${folder.name}")
                }
            }
        )
    }

    ui.creatingFolderLocation?.let { location ->
        CreateOrEditFolderAppsDialog(
            title = if (location == FolderLocation.DRAWER) "New Drawer Folder" else "New Home Folder",
            initialName = "",
            allApps = ui.allApps,
            initialSelectedKeys = emptySet(),
            confirmLabel = "Create",
            onDismiss = { ui.creatingFolderLocation = null },
            onConfirm = { name, selectedKeys ->
                if (location == FolderLocation.DRAWER) {
                    stateHolder.createDrawerFolder(name, selectedKeys)
                } else {
                    stateHolder.createHomeFolder(name, selectedKeys, currentPageIndex)
                }
                ui.creatingFolderLocation = null
            }
        )
    }

    ui.manageAppsFolderId?.let { folderId ->
        val folder = launcherState.folders[folderId]
        if (folder == null) {
            ui.manageAppsFolderId = null
        } else {
            CreateOrEditFolderAppsDialog(
                title = "Apps in ${folder.name}",
                initialName = null,
                allApps = ui.allApps,
                initialSelectedKeys = folder.appKeys.toSet(),
                confirmLabel = "Save",
                onDismiss = { ui.manageAppsFolderId = null },
                onConfirm = { _, selectedKeys ->
                    stateHolder.updateFolderApps(folderId, selectedKeys)
                    ui.manageAppsFolderId = null
                }
            )
        }
    }

    ui.renameFolderId?.let { folderId ->
        val folder = launcherState.folders[folderId]
        if (folder == null) {
            ui.renameFolderId = null
        } else {
            RenameFolderDialog(
                currentName = folder.name,
                onDismiss = { ui.renameFolderId = null },
                onConfirm = { newName ->
                    stateHolder.renameFolder(folderId, newName)
                    ui.renameFolderId = null
                }
            )
        }
    }

    ui.widgetPickerDestination?.let { dest ->
        val pickerTitle = when (dest) {
            is WidgetDestination.HomePageTarget -> "Add Widget to Page ${dest.pageIndex + 1}"
            is WidgetDestination.FolderTarget -> "Add Widget to ${launcherState.folders[dest.folderId]?.name ?: "Folder"}"
            is WidgetDestination.RebindHomeWidget -> "Restore Widget"
            is WidgetDestination.RebindFolderWidget -> "Restore Folder Widget"
        }
        val appIconsByPkg = remember(ui.allApps) {
            ui.allApps.associate { it.packageName to it.icon }
        }
        WidgetPickerDialog(
            title = pickerTitle,
            widgets = ui.availableWidgets,
            appIconsByPackage = appIconsByPkg,
            isLoading = ui.isLoadingWidgets,
            onDismiss = { ui.widgetPickerDestination = null },
            onSelectWidget = { item ->
                ui.widgetPickerDestination = null
                callbacks.onRequestAddWidget(item, dest)
            }
        )
    }

    ui.shortcutPickerDestination?.let { dest ->
        val pickerTitle = when (dest) {
            is PinDestination.HomePageTarget -> "Add Shortcut to Page ${dest.pageIndex + 1}"
            is PinDestination.FolderTarget -> "Add Shortcut to ${launcherState.folders[dest.folderId]?.name ?: "Folder"}"
            PinDestination.DrawerTarget -> "Add Shortcut to App Drawer"
        }
        val shortcutAppIconsByPkg = remember(ui.allApps) {
            ui.allApps.associate { it.packageName to it.icon }
        }
        ShortcutPickerDialog(
            title = pickerTitle,
            appShortcuts = ui.availableAppShortcuts,
            createActivities = ui.availableCreateShortcuts,
            appIconsByPackage = shortcutAppIconsByPkg,
            hasShortcutPermission = ui.shortcutPickerHasHostPerm,
            isLoading = ui.isLoadingShortcuts,
            onDismiss = { ui.shortcutPickerDestination = null },
            onSelectAppShortcut = { item ->
                ui.shortcutPickerDestination = null
                val pinned = AppRepository.buildPinnedShortcutFromShortcutInfo(context, item.shortcutInfo)
                when (dest) {
                    is PinDestination.HomePageTarget -> {
                        stateHolder.addPinnedShortcutToHome(pinned, dest.pageIndex)
                        callbacks.onShowToast("Shortcut '${pinned.label}' added to Page ${dest.pageIndex + 1}")
                    }
                    is PinDestination.FolderTarget -> {
                        stateHolder.addPinnedShortcutToFolder(pinned, dest.folderId)
                        val fName = launcherState.folders[dest.folderId]?.name ?: "folder"
                        callbacks.onShowToast("Shortcut '${pinned.label}' added to $fName")
                    }
                    PinDestination.DrawerTarget -> {
                        stateHolder.addPinnedShortcutToDrawer(pinned)
                        callbacks.onShowToast("Shortcut '${pinned.label}' added to App Drawer")
                    }
                }
                syncPinnedShortcutsForPkg(context, stateHolder, pinned.packageName)
            },
            onSelectCreateActivity = { item ->
                ui.shortcutPickerDestination = null
                callbacks.onRequestCreateShortcutActivity(item, dest)
            }
        )
    }

    ui.contactPickerDestination?.let { dest ->
        val pickerTitle = when (dest) {
            is PinDestination.HomePageTarget -> "Add Contact to Page ${dest.pageIndex + 1}"
            is PinDestination.FolderTarget -> "Add Contact to ${launcherState.folders[dest.folderId]?.name ?: "Folder"}"
            PinDestination.DrawerTarget -> "Add Contact to App Drawer"
        }
        ContactPickerDialog(
            title = pickerTitle,
            contacts = ui.availableContacts,
            hasContactsPermission = hasContactsPermission,
            isLoading = ui.isLoadingContacts,
            iconShape = launcherState.settings.iconShape,
            onDismiss = { ui.contactPickerDestination = null },
            onRequestPermission = callbacks.onRequestContactsPermission,
            onCreateNewContact = {
                ui.contactPickerDestination = null
                callbacks.onRequestCreateContact(dest)
            },
            onSelectContact = { contact ->
                ui.contactPickerDestination = null
                val cached = contact.toCachedContact()
                when (dest) {
                    is PinDestination.HomePageTarget -> {
                        val added = stateHolder.addContactToHome(cached, dest.pageIndex)
                        callbacks.onShowToast(
                            if (added) "Contact '${cached.displayName}' added to Page ${dest.pageIndex + 1}"
                            else "'${cached.displayName}' is already on this page"
                        )
                    }
                    is PinDestination.FolderTarget -> {
                        stateHolder.addContactToFolder(cached, dest.folderId)
                        val fName = launcherState.folders[dest.folderId]?.name ?: "folder"
                        callbacks.onShowToast("Contact '${cached.displayName}' added to $fName")
                    }
                    PinDestination.DrawerTarget -> {
                        val added = stateHolder.addContactToDrawer(cached)
                        callbacks.onShowToast(
                            if (added) "Contact '${cached.displayName}' added to App Drawer"
                            else "'${cached.displayName}' is already in App Drawer"
                        )
                    }
                }
            }
        )
    }
}

private fun handleLauncherDragEnd(
    wasShortLongPress: Boolean,
    ui: LauncherUiState,
    context: Context,
    stateHolder: LauncherStateHolder,
    pagerState: PagerState,
    appsByKey: Map<String, AppInfo>,
    topZoneHeightPx: Float,
    callbacks: LauncherActivityCallbacks
) {
    val drag = ui.activeDrag
    ui.activeDrag = null
    if (drag == null) return

    if (wasShortLongPress) {
        ui.showImmediateLongPressOverlay(drag.payload, stateHolder, appsByKey, drag.currentPosition)
        return
    }

    ui.dismissImmediateOverlays()

    val liveState = stateHolder.state
    val livePageIndex = pagerState.currentPage.coerceIn(0, (liveState.pages.size - 1).coerceAtLeast(0))

    val finalHover = computeHoverTarget(
        drag = drag,
        state = liveState,
        stateHolder = stateHolder,
        currentPageIndex = livePageIndex,
        rootSize = ui.rootSize,
        topZoneHeightPx = topZoneHeightPx,
        gridMetrics = ui.pageGridMetrics[livePageIndex],
        homeTileBounds = ui.homeTileBounds,
        drawerTileBounds = ui.drawerTileBounds
    )

    if (finalHover == HoverTarget.BottomCancelZone) return

    when (val payload = drag.payload) {
        is DragPayload.DrawerFolder -> {
            val folder = liveState.resolveFolder(payload.folderId, appsByKey.keys)
            val preferredCell = (finalHover as? HoverTarget.HomeGridSlot)?.let {
                GridCell(it.rect.col, it.rect.row)
            }
            val linked = stateHolder.linkFolderToHome(payload.folderId, livePageIndex, preferredCell)
            ui.isDrawerOpen = false
            ui.drawerSearchQuery = ""
            if (linked && folder != null) {
                callbacks.onShowToast("Linked '${folder.name}' to Home Screen")
            } else if (folder != null) {
                callbacks.onShowToast("'${folder.name}' is already linked on Home")
            }
        }

        is DragPayload.DrawerApp -> {
            if (drag.promotedToHome || finalHover == HoverTarget.TopHomeDropZone) {
                ui.isDrawerOpen = false
                ui.drawerSearchQuery = ""
                when (finalHover) {
                    is HoverTarget.HomeApp -> {
                        stateHolder.mergeAppsIntoHomeFolder(
                            draggedAppKey = payload.appKey,
                            draggedHomeItemId = null,
                            targetHomeItemId = finalHover.itemId,
                            targetAppKey = finalHover.appKey,
                            targetPageIndex = livePageIndex
                        )
                        callbacks.onShowToast("Created Home folder")
                    }
                    is HoverTarget.HomeFolder -> {
                        stateHolder.dropAppIntoFolder(finalHover.folderId, payload.appKey)
                        val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                        callbacks.onShowToast("Added to $name")
                    }
                    else -> {
                        val app = appsByKey[payload.appKey]
                        val preferredCell = (finalHover as? HoverTarget.HomeGridSlot)?.let {
                            GridCell(it.rect.col, it.rect.row)
                        }
                        val added = stateHolder.addAppToHome(payload.appKey, livePageIndex, preferredCell)
                        if (added && app != null) {
                            callbacks.onShowToast("Pinned '${app.label}' to Page ${livePageIndex + 1}")
                        } else if (app != null) {
                            callbacks.onShowToast("'${app.label}' is already on this page")
                        }
                    }
                }
            } else {
                when (finalHover) {
                    is HoverTarget.DrawerApp -> {
                        stateHolder.mergeAppsIntoDrawerFolder(finalHover.appKey, payload.appKey)
                        callbacks.onShowToast("Created Drawer folder")
                    }
                    is HoverTarget.DrawerFolder -> {
                        stateHolder.dropAppIntoFolder(finalHover.folderId, payload.appKey)
                        val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                        callbacks.onShowToast("Added to $name")
                    }
                    else -> Unit
                }
            }
        }

        is DragPayload.DrawerShortcut -> {
            val sc = liveState.pinnedShortcuts[payload.shortcutId]
            if (drag.promotedToHome || finalHover == HoverTarget.TopHomeDropZone) {
                ui.isDrawerOpen = false
                ui.drawerSearchQuery = ""
                when (finalHover) {
                    is HoverTarget.HomeFolder -> {
                        if (stateHolder.dropPinnedShortcutIntoFolder(
                                folderId = finalHover.folderId,
                                shortcutId = payload.shortcutId,
                                draggedHomeItemId = null,
                                removeFromDrawer = false
                            )
                        ) {
                            val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                            callbacks.onShowToast("Added to $name")
                        }
                    }
                    else -> {
                        val preferredCell = (finalHover as? HoverTarget.HomeGridSlot)?.let {
                            GridCell(it.rect.col, it.rect.row)
                        }
                        val pinned = stateHolder.pinDrawerShortcutToHome(
                            shortcutId = payload.shortcutId,
                            pageIndex = livePageIndex,
                            preferredCell = preferredCell
                        )
                        if (sc != null) {
                            callbacks.onShowToast(
                                if (pinned) "Pinned '${sc.label}' to Page ${livePageIndex + 1}"
                                else "'${sc.label}' is already on this page"
                            )
                        }
                    }
                }
            } else {
                when (finalHover) {
                    is HoverTarget.DrawerFolder -> {
                        if (stateHolder.dropPinnedShortcutIntoFolder(
                                folderId = finalHover.folderId,
                                shortcutId = payload.shortcutId,
                                draggedHomeItemId = null,
                                removeFromDrawer = true
                            )
                        ) {
                            val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                            callbacks.onShowToast("Moved shortcut into $name")
                        }
                    }
                    else -> Unit
                }
            }
        }

        is DragPayload.HomeApp -> {
            when (finalHover) {
                HoverTarget.TopRemoveZone -> {
                    stateHolder.removeHomeItem(payload.itemId)
                    callbacks.onShowToast("Removed from Home")
                }
                HoverTarget.TopUninstallZone -> {
                    appsByKey[payload.appKey]?.let { callbacks.onUninstallApp(it) }
                }
                is HoverTarget.HomeApp -> {
                    stateHolder.mergeAppsIntoHomeFolder(
                        draggedAppKey = payload.appKey,
                        draggedHomeItemId = payload.itemId,
                        targetHomeItemId = finalHover.itemId,
                        targetAppKey = finalHover.appKey,
                        targetPageIndex = livePageIndex
                    )
                    callbacks.onShowToast("Created folder")
                }
                is HoverTarget.HomeFolder -> {
                    stateHolder.dropAppIntoFolder(
                        folderId = finalHover.folderId,
                        appKey = payload.appKey,
                        draggedHomeItemId = payload.itemId
                    )
                    val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                    callbacks.onShowToast("Added to $name")
                }
                is HoverTarget.HomeGridSlot -> {
                    stateHolder.moveHomeItemToCell(
                        itemId = payload.itemId,
                        targetPageIndex = livePageIndex,
                        targetCell = GridCell(finalHover.rect.col, finalHover.rect.row)
                    )
                }
                else -> {
                    if (payload.sourcePageIndex != livePageIndex) {
                        stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)
                    }
                }
            }
        }

        is DragPayload.HomeFolder -> {
            when (finalHover) {
                HoverTarget.TopRemoveZone -> {
                    stateHolder.removeHomeItem(payload.itemId)
                    val wasLinked = liveState.isFolderLinked(payload.folderId)
                    callbacks.onShowToast(if (wasLinked) "Unlinked from Home" else "Removed folder")
                }
                is HoverTarget.HomeApp -> {
                    if (payload.sourcePageIndex == livePageIndex) {
                        stateHolder.swapHomeItemsOnPage(livePageIndex, payload.itemId, finalHover.itemId)
                    } else {
                        stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)
                    }
                }
                is HoverTarget.HomeFolder -> {
                    if (payload.sourcePageIndex == livePageIndex) {
                        stateHolder.swapHomeItemsOnPage(livePageIndex, payload.itemId, finalHover.itemId)
                    } else {
                        stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)
                    }
                }
                is HoverTarget.HomeGridSlot -> {
                    stateHolder.moveHomeItemToCell(
                        itemId = payload.itemId,
                        targetPageIndex = livePageIndex,
                        targetCell = GridCell(finalHover.rect.col, finalHover.rect.row)
                    )
                }
                else -> {
                    if (payload.sourcePageIndex != livePageIndex) {
                        stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)
                    }
                }
            }
        }

        is DragPayload.HomeWidget -> {
            when (finalHover) {
                HoverTarget.TopRemoveZone -> {
                    if (ui.resizingWidgetId == payload.itemId) ui.resizingWidgetId = null
                    stateHolder.removeHomeItem(payload.itemId)
                    callbacks.onShowToast("Widget removed")
                }
                is HoverTarget.HomeFolder -> {
                    if (ui.resizingWidgetId == payload.itemId) ui.resizingWidgetId = null
                    if (stateHolder.moveHomeWidgetToFolder(payload.itemId, finalHover.folderId)) {
                        val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                        callbacks.onShowToast("Placed widget inside $name")
                    }
                }
                is HoverTarget.HomeGridSlot -> {
                    val moved = stateHolder.moveHomeItemToCell(
                        itemId = payload.itemId,
                        targetPageIndex = livePageIndex,
                        targetCell = GridCell(finalHover.rect.col, finalHover.rect.row)
                    )
                    if (!moved) {
                        callbacks.onShowToast("Not enough space there")
                    }
                }
                else -> {
                    if (payload.sourcePageIndex != livePageIndex) {
                        if (!stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)) {
                            callbacks.onShowToast("Not enough space on Page ${livePageIndex + 1}")
                        }
                    }
                }
            }
        }

        is DragPayload.HomeNotificationCard -> {
            when (finalHover) {
                HoverTarget.TopRemoveZone -> {
                    if (ui.resizingWidgetId == payload.itemId) ui.resizingWidgetId = null
                    stateHolder.removeHomeItem(payload.itemId)
                    callbacks.onShowToast("Notification widget removed")
                }
                is HoverTarget.HomeGridSlot -> {
                    val moved = stateHolder.moveHomeItemToCell(
                        itemId = payload.itemId,
                        targetPageIndex = livePageIndex,
                        targetCell = GridCell(finalHover.rect.col, finalHover.rect.row)
                    )
                    if (!moved) {
                        callbacks.onShowToast("Not enough space there")
                    }
                }
                else -> {
                    if (payload.sourcePageIndex != livePageIndex) {
                        if (!stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)) {
                            callbacks.onShowToast("Not enough space on Page ${livePageIndex + 1}")
                        }
                    }
                }
            }
        }

        is DragPayload.HomeAppDrawerCard -> {
            when (finalHover) {
                HoverTarget.TopRemoveZone -> {
                    if (ui.resizingWidgetId == payload.itemId) ui.resizingWidgetId = null
                    stateHolder.removeHomeItem(payload.itemId)
                    callbacks.onShowToast("App Drawer widget removed")
                }
                is HoverTarget.HomeGridSlot -> {
                    val moved = stateHolder.moveHomeItemToCell(
                        itemId = payload.itemId,
                        targetPageIndex = livePageIndex,
                        targetCell = GridCell(finalHover.rect.col, finalHover.rect.row)
                    )
                    if (!moved) {
                        callbacks.onShowToast("Not enough space there")
                    }
                }
                else -> {
                    if (payload.sourcePageIndex != livePageIndex) {
                        if (!stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)) {
                            callbacks.onShowToast("Not enough space on Page ${livePageIndex + 1}")
                        }
                    }
                }
            }
        }

        is DragPayload.HomeLockShortcut -> {
            when (finalHover) {
                HoverTarget.TopRemoveZone -> {
                    stateHolder.removeHomeItem(payload.itemId)
                    callbacks.onShowToast("Lock shortcut removed")
                }
                is HoverTarget.HomeApp -> {
                    if (payload.sourcePageIndex == livePageIndex) {
                        stateHolder.swapHomeItemsOnPage(livePageIndex, payload.itemId, finalHover.itemId)
                    } else {
                        stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)
                    }
                }
                is HoverTarget.HomeFolder -> {
                    if (payload.sourcePageIndex == livePageIndex) {
                        stateHolder.swapHomeItemsOnPage(livePageIndex, payload.itemId, finalHover.itemId)
                    } else {
                        stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)
                    }
                }
                is HoverTarget.HomeGridSlot -> {
                    stateHolder.moveHomeItemToCell(
                        itemId = payload.itemId,
                        targetPageIndex = livePageIndex,
                        targetCell = GridCell(finalHover.rect.col, finalHover.rect.row)
                    )
                }
                else -> {
                    if (payload.sourcePageIndex != livePageIndex) {
                        stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)
                    }
                }
            }
        }

        is DragPayload.HomePinnedShortcut -> {
            val pkg = liveState.pinnedShortcuts[payload.shortcutId]?.packageName.orEmpty()
            when (finalHover) {
                HoverTarget.TopRemoveZone -> {
                    stateHolder.removeHomeItem(payload.itemId)
                    syncPinnedShortcutsForPkg(context, stateHolder, pkg)
                    callbacks.onShowToast("Shortcut removed")
                }
                is HoverTarget.HomeFolder -> {
                    if (stateHolder.dropPinnedShortcutIntoFolder(
                            folderId = finalHover.folderId,
                            shortcutId = payload.shortcutId,
                            draggedHomeItemId = payload.itemId
                        )
                    ) {
                        val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                        callbacks.onShowToast("Moved shortcut into $name")
                    }
                }
                is HoverTarget.HomeApp -> {
                    if (payload.sourcePageIndex == livePageIndex) {
                        stateHolder.swapHomeItemsOnPage(livePageIndex, payload.itemId, finalHover.itemId)
                    } else {
                        stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)
                    }
                }
                is HoverTarget.HomeGridSlot -> {
                    stateHolder.moveHomeItemToCell(
                        itemId = payload.itemId,
                        targetPageIndex = livePageIndex,
                        targetCell = GridCell(finalHover.rect.col, finalHover.rect.row)
                    )
                }
                else -> {
                    if (payload.sourcePageIndex != livePageIndex) {
                        stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)
                    }
                }
            }
        }

        is DragPayload.DrawerContact -> {
            val contact = liveState.cachedContacts[payload.lookupKey]
            if (drag.promotedToHome || finalHover == HoverTarget.TopHomeDropZone) {
                ui.isDrawerOpen = false
                ui.drawerSearchQuery = ""
                when (finalHover) {
                    is HoverTarget.HomeFolder -> {
                        if (stateHolder.dropContactIntoFolder(
                                folderId = finalHover.folderId,
                                lookupKey = payload.lookupKey,
                                draggedHomeItemId = null,
                                removeFromDrawer = false
                            )
                        ) {
                            val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                            callbacks.onShowToast("Added to $name")
                        }
                    }
                    else -> {
                        val preferredCell = (finalHover as? HoverTarget.HomeGridSlot)?.let {
                            GridCell(it.rect.col, it.rect.row)
                        }
                        val pinned = stateHolder.pinCachedContactToHome(
                            lookupKey = payload.lookupKey,
                            pageIndex = livePageIndex,
                            preferredCell = preferredCell
                        )
                        if (contact != null) {
                            callbacks.onShowToast(
                                if (pinned) "Pinned '${contact.displayName}' to Page ${livePageIndex + 1}"
                                else "'${contact.displayName}' is already on this page"
                            )
                        }
                    }
                }
            } else {
                when (finalHover) {
                    is HoverTarget.DrawerFolder -> {
                        if (stateHolder.dropContactIntoFolder(
                                folderId = finalHover.folderId,
                                lookupKey = payload.lookupKey,
                                draggedHomeItemId = null,
                                removeFromDrawer = liveState.isContactInDrawer(payload.lookupKey)
                            )
                        ) {
                            val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                            callbacks.onShowToast("Moved contact into $name")
                        }
                    }
                    else -> Unit
                }
            }
        }

        is DragPayload.HomeContact -> {
            when (finalHover) {
                HoverTarget.TopRemoveZone -> {
                    stateHolder.removeHomeItem(payload.itemId)
                    callbacks.onShowToast("Contact removed from Home")
                }
                is HoverTarget.HomeFolder -> {
                    if (stateHolder.dropContactIntoFolder(
                            folderId = finalHover.folderId,
                            lookupKey = payload.lookupKey,
                            draggedHomeItemId = payload.itemId
                        )
                    ) {
                        val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                        callbacks.onShowToast("Moved contact into $name")
                    }
                }
                is HoverTarget.HomeApp -> {
                    if (payload.sourcePageIndex == livePageIndex) {
                        stateHolder.swapHomeItemsOnPage(livePageIndex, payload.itemId, finalHover.itemId)
                    } else {
                        stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)
                    }
                }
                is HoverTarget.HomeGridSlot -> {
                    stateHolder.moveHomeItemToCell(
                        itemId = payload.itemId,
                        targetPageIndex = livePageIndex,
                        targetCell = GridCell(finalHover.rect.col, finalHover.rect.row)
                    )
                }
                else -> {
                    if (payload.sourcePageIndex != livePageIndex) {
                        stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)
                    }
                }
            }
        }

        is DragPayload.FolderApp -> {
            ui.openFolderTarget = null
            val app = appsByKey[payload.appKey]
            val removeFromSrc = !payload.isSmartFolder
            val onHomeCanvas = payload.fromLocation == FolderLocation.HOME ||
                drag.promotedToHome ||
                finalHover == HoverTarget.TopHomeDropZone

            if (onHomeCanvas) {
                ui.isDrawerOpen = false
                ui.drawerSearchQuery = ""
                when (finalHover) {
                    HoverTarget.TopRemoveZone -> {
                        if (removeFromSrc) {
                            stateHolder.removeAppFromFolder(payload.folderId, payload.appKey)
                            callbacks.onShowToast("Removed from folder")
                        } else {
                            stateHolder.removeFromMostUsed(payload.appKey)
                            callbacks.onShowToast("Removed from Most Used")
                        }
                    }
                    is HoverTarget.HomeFolder -> {
                        if (stateHolder.moveFolderAppToFolder(
                                sourceFolderId = payload.folderId,
                                targetFolderId = finalHover.folderId,
                                appKey = payload.appKey,
                                removeFromSourceFolder = removeFromSrc
                            )
                        ) {
                            val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                            callbacks.onShowToast("Moved to $name")
                        }
                    }
                    is HoverTarget.HomeApp -> {
                        if (removeFromSrc) {
                            stateHolder.removeAppFromFolder(payload.folderId, payload.appKey)
                        }
                        stateHolder.mergeAppsIntoHomeFolder(
                            draggedAppKey = payload.appKey,
                            draggedHomeItemId = null,
                            targetHomeItemId = finalHover.itemId,
                            targetAppKey = finalHover.appKey,
                            targetPageIndex = livePageIndex
                        )
                        callbacks.onShowToast("Created Home folder")
                    }
                    else -> {
                        val preferredCell = (finalHover as? HoverTarget.HomeGridSlot)?.let {
                            GridCell(it.rect.col, it.rect.row)
                        }
                        val placed = stateHolder.moveFolderAppToHome(
                            sourceFolderId = payload.folderId,
                            appKey = payload.appKey,
                            targetPageIndex = livePageIndex,
                            preferredCell = preferredCell,
                            removeFromSourceFolder = removeFromSrc
                        )
                        if (app != null) {
                            callbacks.onShowToast(
                                if (placed) "Moved '${app.label}' to Page ${livePageIndex + 1}"
                                else if (removeFromSrc) "Removed '${app.label}' from folder"
                                else "'${app.label}' is already on this page"
                            )
                        }
                    }
                }
            } else {
                when (finalHover) {
                    is HoverTarget.DrawerFolder -> {
                        if (stateHolder.moveFolderAppToFolder(
                                sourceFolderId = payload.folderId,
                                targetFolderId = finalHover.folderId,
                                appKey = payload.appKey,
                                removeFromSourceFolder = removeFromSrc
                            )
                        ) {
                            val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                            callbacks.onShowToast("Moved to $name")
                        }
                    }
                    is HoverTarget.DrawerApp -> {
                        if (removeFromSrc) {
                            stateHolder.removeAppFromFolder(payload.folderId, payload.appKey)
                        }
                        stateHolder.mergeAppsIntoDrawerFolder(finalHover.appKey, payload.appKey)
                        callbacks.onShowToast("Created Drawer folder")
                    }
                    else -> {
                        if (removeFromSrc) {
                            stateHolder.removeAppFromFolder(payload.folderId, payload.appKey)
                            callbacks.onShowToast("Moved '${app?.label ?: "app"}' out of folder")
                        }
                    }
                }
            }
        }

        is DragPayload.FolderShortcut -> {
            ui.openFolderTarget = null
            val sc = liveState.pinnedShortcuts[payload.shortcutId]
            val removeFromSrc = !payload.isSmartFolder
            val onHomeCanvas = payload.fromLocation == FolderLocation.HOME ||
                drag.promotedToHome ||
                finalHover == HoverTarget.TopHomeDropZone

            if (onHomeCanvas) {
                ui.isDrawerOpen = false
                ui.drawerSearchQuery = ""
                when (finalHover) {
                    HoverTarget.TopRemoveZone -> {
                        val pkg = sc?.packageName.orEmpty()
                        if (removeFromSrc) {
                            stateHolder.removeShortcutFromFolder(payload.folderId, payload.shortcutId)
                            callbacks.onShowToast("Removed shortcut from folder")
                        } else {
                            stateHolder.removeFromMostUsed(MostUsedKeys.forShortcut(payload.shortcutId))
                            callbacks.onShowToast("Removed shortcut from Most Used")
                        }
                        syncPinnedShortcutsForPkg(context, stateHolder, pkg)
                    }
                    is HoverTarget.HomeFolder -> {
                        if (stateHolder.moveFolderShortcutToFolder(
                                sourceFolderId = payload.folderId,
                                targetFolderId = finalHover.folderId,
                                shortcutId = payload.shortcutId,
                                removeFromSourceFolder = removeFromSrc
                            )
                        ) {
                            val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                            callbacks.onShowToast("Moved shortcut into $name")
                        }
                    }
                    else -> {
                        val preferredCell = (finalHover as? HoverTarget.HomeGridSlot)?.let {
                            GridCell(it.rect.col, it.rect.row)
                        }
                        val placed = stateHolder.moveFolderShortcutToHome(
                            folderId = payload.folderId,
                            shortcutId = payload.shortcutId,
                            targetPageIndex = livePageIndex,
                            preferredCell = preferredCell,
                            removeFromSourceFolder = removeFromSrc
                        )
                        if (sc != null) {
                            syncPinnedShortcutsForPkg(context, stateHolder, sc.packageName)
                            callbacks.onShowToast(
                                if (placed) "Moved '${sc.label}' to Page ${livePageIndex + 1}"
                                else "'${sc.label}' is already on this page"
                            )
                        }
                    }
                }
            } else {
                when (finalHover) {
                    is HoverTarget.DrawerFolder -> {
                        if (stateHolder.moveFolderShortcutToFolder(
                                sourceFolderId = payload.folderId,
                                targetFolderId = finalHover.folderId,
                                shortcutId = payload.shortcutId,
                                removeFromSourceFolder = removeFromSrc
                            )
                        ) {
                            val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                            callbacks.onShowToast("Moved shortcut into $name")
                        }
                    }
                    else -> {
                        stateHolder.linkPinnedShortcutToDrawer(payload.shortcutId)
                        if (removeFromSrc) {
                            stateHolder.removeShortcutFromFolder(payload.folderId, payload.shortcutId)
                        }
                        if (sc != null) {
                            syncPinnedShortcutsForPkg(context, stateHolder, sc.packageName)
                            callbacks.onShowToast("Moved '${sc.label}' to App Drawer")
                        }
                    }
                }
            }
        }

        is DragPayload.FolderContact -> {
            ui.openFolderTarget = null
            val contact = liveState.cachedContacts[payload.lookupKey]
            val removeFromSrc = !payload.isSmartFolder
            val onHomeCanvas = payload.fromLocation == FolderLocation.HOME ||
                drag.promotedToHome ||
                finalHover == HoverTarget.TopHomeDropZone

            if (onHomeCanvas) {
                ui.isDrawerOpen = false
                ui.drawerSearchQuery = ""
                when (finalHover) {
                    HoverTarget.TopRemoveZone -> {
                        if (removeFromSrc) {
                            stateHolder.removeContactFromFolder(payload.folderId, payload.lookupKey)
                            callbacks.onShowToast("Removed contact from folder")
                        } else {
                            stateHolder.removeFromMostUsed(MostUsedKeys.forContact(payload.lookupKey))
                            callbacks.onShowToast("Removed contact from Most Used")
                        }
                    }
                    is HoverTarget.HomeFolder -> {
                        if (stateHolder.dropContactIntoFolder(
                                folderId = finalHover.folderId,
                                lookupKey = payload.lookupKey,
                                sourceFolderId = if (removeFromSrc) payload.folderId else null
                            )
                        ) {
                            val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                            callbacks.onShowToast("Moved contact into $name")
                        }
                    }
                    else -> {
                        val preferredCell = (finalHover as? HoverTarget.HomeGridSlot)?.let {
                            GridCell(it.rect.col, it.rect.row)
                        }
                        val placed = stateHolder.moveFolderContactToHome(
                            folderId = payload.folderId,
                            lookupKey = payload.lookupKey,
                            targetPageIndex = livePageIndex,
                            preferredCell = preferredCell,
                            removeFromSourceFolder = removeFromSrc
                        )
                        if (contact != null) {
                            callbacks.onShowToast(
                                if (placed) "Moved '${contact.displayName}' to Page ${livePageIndex + 1}"
                                else "'${contact.displayName}' is already on this page"
                            )
                        }
                    }
                }
            } else {
                when (finalHover) {
                    is HoverTarget.DrawerFolder -> {
                        if (stateHolder.dropContactIntoFolder(
                                folderId = finalHover.folderId,
                                lookupKey = payload.lookupKey,
                                sourceFolderId = if (removeFromSrc) payload.folderId else null
                            )
                        ) {
                            val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                            callbacks.onShowToast("Moved contact into $name")
                        }
                    }
                    else -> {
                        stateHolder.linkContactToDrawer(payload.lookupKey)
                        if (removeFromSrc) {
                            stateHolder.removeContactFromFolder(payload.folderId, payload.lookupKey)
                        }
                        if (contact != null) {
                            callbacks.onShowToast("Moved '${contact.displayName}' to App Drawer")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopDropZonePill(
    iconRes: Int,
    label: String,
    isActive: Boolean,
    activeColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val fg = if (isActive) Color.White else palette.textPrimary
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (isActive) activeColor else palette.dialogSurface)
            .border(
                width = 1.5.dp,
                color = if (isActive) Color.White else palette.borderStrong,
                shape = RoundedCornerShape(999.dp)
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = label,
            tint = fg,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = fg
        )
    }
}

private fun computeHoverTarget(
    drag: ActiveDrag?,
    state: LauncherState,
    stateHolder: LauncherStateHolder,
    currentPageIndex: Int,
    rootSize: IntSize,
    topZoneHeightPx: Float,
    gridMetrics: PageGridMetrics?,
    homeTileBounds: Map<String, Rect>,
    drawerTileBounds: Map<String, Rect>
): HoverTarget? {
    if (drag == null || !drag.hasEnteredDragMode) return null
    val pos = drag.currentPosition

    val p = drag.payload
    val sourceFolderId = when (p) {
        is DragPayload.FolderApp -> p.folderId
        is DragPayload.FolderShortcut -> p.folderId
        is DragPayload.FolderContact -> p.folderId
        else -> null
    }
    val isDrawerSideDrag = !drag.promotedToHome && (
        p is DragPayload.DrawerApp ||
            p is DragPayload.DrawerShortcut ||
            p is DragPayload.DrawerContact ||
            (p is DragPayload.FolderApp && p.fromLocation == FolderLocation.DRAWER) ||
            (p is DragPayload.FolderShortcut && p.fromLocation == FolderLocation.DRAWER) ||
            (p is DragPayload.FolderContact && p.fromLocation == FolderLocation.DRAWER)
        )

    // 1. Drawer app/shortcut/contact (or item dragged from a Drawer folder) staying inside Drawer
    if (isDrawerSideDrag) {
        if (pos.y < topZoneHeightPx) {
            return HoverTarget.TopHomeDropZone
        }
        for (folderId in state.drawerFolderIds) {
            if (folderId == sourceFolderId) continue
            val rect = drawerTileBounds["folder:$folderId"] ?: continue
            if (rect.contains(pos)) {
                return HoverTarget.DrawerFolder(folderId)
            }
        }
        val draggedAppKey = when (p) {
            is DragPayload.DrawerApp -> p.appKey
            is DragPayload.FolderApp -> p.appKey
            else -> null
        }
        if (draggedAppKey != null) {
            for ((key, rect) in drawerTileBounds) {
                if (!key.startsWith("app:")) continue
                val appKey = key.removePrefix("app:")
                if (appKey == draggedAppKey) continue
                if (rect.contains(pos)) {
                    return HoverTarget.DrawerApp(appKey)
                }
            }
        }
        return null
    }

    // 2. Dragging over Home Screen canvas
    if (
        p is DragPayload.DrawerFolder ||
        p is DragPayload.DrawerApp ||
        p is DragPayload.DrawerShortcut ||
        p is DragPayload.DrawerContact ||
        p is DragPayload.FolderApp ||
        p is DragPayload.FolderShortcut ||
        p is DragPayload.FolderContact
    ) {
        if (rootSize.height > 0 && pos.y > rootSize.height * 0.84f) {
            return HoverTarget.BottomCancelZone
        }
    }

    if (
        p is DragPayload.HomeApp ||
        p is DragPayload.HomeFolder ||
        p is DragPayload.HomeWidget ||
        p is DragPayload.HomeNotificationCard ||
        p is DragPayload.HomeAppDrawerCard ||
        p is DragPayload.HomeLockShortcut ||
        p is DragPayload.HomePinnedShortcut ||
        p is DragPayload.HomeContact ||
        p is DragPayload.FolderApp ||
        p is DragPayload.FolderShortcut ||
        p is DragPayload.FolderContact
    ) {
        if (pos.y < topZoneHeightPx) {
            return if (p is DragPayload.HomeApp && rootSize.width > 0 && pos.x > rootSize.width * 0.5f) {
                HoverTarget.TopUninstallZone
            } else {
                HoverTarget.TopRemoveZone
            }
        }
    }

    val page = state.pages.getOrNull(currentPageIndex) ?: return null
    val excludedItemId = when (p) {
        is DragPayload.HomeApp -> p.itemId
        is DragPayload.HomeFolder -> p.itemId
        is DragPayload.HomeWidget -> p.itemId
        is DragPayload.HomeNotificationCard -> p.itemId
        is DragPayload.HomeAppDrawerCard -> p.itemId
        is DragPayload.HomeLockShortcut -> p.itemId
        is DragPayload.HomePinnedShortcut -> p.itemId
        is DragPayload.HomeContact -> p.itemId
        else -> null
    }

    // 3. Hit-test existing Home apps/folders for merging, swapping, or dropping into folders
    if (p !is DragPayload.DrawerFolder && p !is DragPayload.HomeNotificationCard && p !is DragPayload.HomeAppDrawerCard) {
        for (item in page.items) {
            if (item.id == excludedItemId) continue
            val rect = homeTileBounds["$currentPageIndex:${item.id}"] ?: continue
            if (rect.contains(pos)) {
                when (item) {
                    is HomeItem.AppShortcut -> {
                        val canMergeWithApp = p !is DragPayload.HomeWidget &&
                            p !is DragPayload.DrawerShortcut &&
                            p !is DragPayload.DrawerContact &&
                            p !is DragPayload.FolderShortcut &&
                            p !is DragPayload.FolderContact
                        if (canMergeWithApp) {
                            return HoverTarget.HomeApp(item.id, item.appKey)
                        }
                    }
                    is HomeItem.FolderRef -> {
                        if (!SmartFolders.isSmartFolder(item.folderId) && item.folderId != sourceFolderId) {
                            return HoverTarget.HomeFolder(item.id, item.folderId)
                        }
                    }
                    is HomeItem.Widget,
                    is HomeItem.NotificationCard,
                    is HomeItem.AppDrawerCard,
                    is HomeItem.LockScreenShortcut,
                    is HomeItem.PinnedShortcutRef,
                    is HomeItem.ContactRef -> Unit
                }
            }
        }
    }

    // 4. Snap to configurable sub-grid (0.5-cell) or full-cell slot for ghost placement preview
    val gridBounds = gridMetrics?.rect
    if (gridMetrics != null && gridBounds != null && gridBounds.width > 0f && gridBounds.height > 0f && gridBounds.contains(pos)) {
        val subCols = state.subColumns
        val maxSubRows = gridMetrics.renderedSubRows.coerceIn(1, state.pageSubRows(currentPageIndex))
        val iconSpan = HomeGridConfig.SUBGRID_SCALE
        val (colSpan, rowSpan) = when (val pl = drag.payload) {
            is DragPayload.HomeWidget -> pl.colSpan to pl.rowSpan
            is DragPayload.HomeNotificationCard -> pl.colSpan to pl.rowSpan
            is DragPayload.HomeAppDrawerCard -> pl.colSpan to pl.rowSpan
            else -> iconSpan to iconSpan
        }
        val subCellW = gridBounds.width / subCols
        val subCellH = gridMetrics.subCellHeightPx.coerceAtLeast(1f)
        val rawSubCol = floor((pos.x - gridBounds.left) / subCellW).toInt()
        val rawSubRow = floor((pos.y - gridBounds.top) / subCellH).toInt()

        val useSubSnap = state.settings.subGridPositioning ||
            drag.payload is DragPayload.HomeWidget ||
            drag.payload is DragPayload.HomeNotificationCard ||
            drag.payload is DragPayload.HomeAppDrawerCard

        val centeredCol = rawSubCol - (colSpan / 2)
        val centeredRow = rawSubRow - (rowSpan / 2)
        val snappedCol = if (useSubSnap) centeredCol else (centeredCol / iconSpan) * iconSpan
        val snappedRow = if (useSubSnap) centeredRow else (centeredRow / iconSpan) * iconSpan

        val targetCol = snappedCol.coerceIn(0, (subCols - colSpan).coerceAtLeast(0))
        val targetRow = snappedRow.coerceIn(0, (maxSubRows - rowSpan).coerceAtLeast(0))
        val slotRect = GridRect(targetCol, targetRow, colSpan, rowSpan)
        val canPlace = stateHolder.canPlaceOnPage(currentPageIndex, slotRect, ignoreItemId = excludedItemId)
        return HoverTarget.HomeGridSlot(slotRect, canPlace)
    }

    return null
}
