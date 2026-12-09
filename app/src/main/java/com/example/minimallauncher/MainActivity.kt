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
import android.location.Location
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
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.runtime.rememberUpdatedState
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
import com.example.minimallauncher.ui.components.LauncherSettingsDialog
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
                wallpaperVariant = currentSettings.wallpaperThemeVariant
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
                LauncherRoot(
                    stateHolder = stateHolder,
                    appWidgetHost = appWidgetHost,
                    appWidgetManager = appWidgetManager,
                    onRequestAddWidget = ::startWidgetBindFlow,
                    onRequestCreateShortcutActivity = ::launchCreateShortcutActivity,
                    onRequestRebindWidget = ::startSavedWidgetRebind,
                    onOpenWidgetSettings = ::reconfigureWidget,
                    onUpdateSystemBarAppearance = ::updateSystemBarAppearance,
                    onLaunchApp = ::launchApp,
                    onLaunchShortcut = { shortcut ->
                        if (!AppRepository.launchShortcut(this, shortcut)) {
                            showToast("Unable to open shortcut")
                        }
                    },
                    onLaunchPinnedShortcut = { pinned ->
                        if (!AppRepository.launchPinnedShortcut(this, pinned)) {
                            showToast("Unable to open shortcut")
                        }
                    },
                    pendingSystemPinRequest = pendingSystemPinRequest,
                    onDismissSystemPinRequest = { pendingSystemPinRequest = null },
                    onAcceptSystemPinRequest = ::acceptSystemPinRequest,
                    onOpenAppInfo = ::openAppInfo,
                    onUninstallApp = ::uninstallApp,
                    onChangeWallpaper = ::openWallpaperPicker,
                    onOpenDefaultHomeSettings = ::openDefaultHomeSettings,
                    onRestartLauncher = ::restartLauncher,
                    resumeTick = resumeTick,
                    isActivityStarted = isActivityStarted,
                    onBackupLayout = ::startBackupExport,
                    onRestoreLayout = ::startBackupImport,
                    permissionTick = permissionTick,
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

private data class FolderContextTarget(
    val folderId: String,
    val location: FolderLocation
)

private data class AppMenuTarget(
    val app: AppInfo,
    val homeItemId: String?,
    val folderId: String? = null
)

private data class PinnedShortcutMenuTarget(
    val shortcutId: String,
    val homeItemId: String?,
    val folderId: String? = null,
    val isInDrawer: Boolean = false,
    val isMostUsedOnly: Boolean = false
)

private data class ContactMenuTarget(
    val contact: CachedContact,
    val homeItemId: String? = null,
    val folderId: String? = null,
    val isInDrawer: Boolean = false,
    val isMostUsedOnly: Boolean = false
)

@Composable
private fun LauncherRoot(
    stateHolder: LauncherStateHolder,
    appWidgetHost: LauncherAppWidgetHost,
    appWidgetManager: AppWidgetManager,
    onRequestAddWidget: (WidgetProviderItem, WidgetDestination) -> Unit,
    onRequestCreateShortcutActivity: (CreateShortcutActivityItem, PinDestination) -> Unit,
    onRequestRebindWidget: (String, WidgetDestination) -> Unit,
    onOpenWidgetSettings: (Int) -> Unit,
    onUpdateSystemBarAppearance: (lightStatusBarIcons: Boolean, lightNavBarIcons: Boolean) -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchShortcut: (AppShortcutItem) -> Unit,
    onLaunchPinnedShortcut: (PinnedShortcut) -> Unit,
    pendingSystemPinRequest: LauncherApps.PinItemRequest?,
    onDismissSystemPinRequest: () -> Unit,
    onAcceptSystemPinRequest: (LauncherApps.PinItemRequest, PinDestination) -> Unit,
    onOpenAppInfo: (AppInfo) -> Unit,
    onUninstallApp: (AppInfo) -> Unit,
    onChangeWallpaper: () -> Unit,
    onOpenDefaultHomeSettings: () -> Unit,
    onRestartLauncher: () -> Unit,
    resumeTick: Int,
    isActivityStarted: Boolean,
    permissionTick: Int,
    onRequestLocationPermission: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onRequestCreateContact: (PinDestination?) -> Unit,
    onOpenContact: (CachedContact) -> Unit,
    onDialContact: (String) -> Unit,
    onMessageContact: (String) -> Unit,
    onOpenCalendarEvent: (UpcomingCalendarEvent) -> Unit,
    onOpenCalendarApp: () -> Unit,
    onOpenWeatherDetails: (String?) -> Unit,
    onBackupLayout: () -> Unit,
    onRestoreLayout: () -> Unit,
    onOpenNotificationAccessSettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenNotification: (ActiveNotificationItem) -> Unit,
    onTriggerNotificationAction: (ActiveNotificationItem, NotificationActionItem) -> Unit,
    onSendDirectReply: (ActiveNotificationItem, NotificationActionItem, String, Boolean) -> Unit,
    onLockScreen: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val launcherState = stateHolder.state
    val palette = LocalLauncherPalette.current

    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { launcherState.pages.size.coerceAtLeast(1) }
    )

    LaunchedEffect(launcherState.pages.size) {
        val maxPage = (launcherState.pages.size - 1).coerceAtLeast(0)
        if (pagerState.currentPage > maxPage) {
            pagerState.scrollToPage(maxPage)
        }
    }

    var allApps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    var isDrawerOpen by remember { mutableStateOf(false) }
    var drawerAutoFocusSearch by remember { mutableStateOf(false) }
    var drawerSearchQuery by remember { mutableStateOf("") }
    var resizingWidgetId by remember { mutableStateOf<String?>(null) }

    // Drag state + grid & tile bounds registries for free-grid drops and drag-to-merge
    var activeDrag by remember { mutableStateOf<ActiveDrag?>(null) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    val pageGridBounds = remember { mutableStateMapOf<Int, Rect>() }
    val homeTileBounds = remember { mutableStateMapOf<String, Rect>() }
    val drawerTileBounds = remember { mutableStateMapOf<String, Rect>() }

    // Dialog / menu states
    var isHomeMenuOpen by remember { mutableStateOf(false) }
    var isSettingsOpen by remember { mutableStateOf(false) }
    var isWeatherConfigOpen by remember { mutableStateOf(false) }
    var isClockHideConfirmOpen by remember { mutableStateOf(false) }
    var openFolderTarget by remember { mutableStateOf<FolderContextTarget?>(null) }
    var folderOptionsTarget by remember { mutableStateOf<FolderContextTarget?>(null) }
    var renameFolderId by remember { mutableStateOf<String?>(null) }
    var manageAppsFolderId by remember { mutableStateOf<String?>(null) }
    var creatingFolderLocation by remember { mutableStateOf<FolderLocation?>(null) }
    var movingWidgetToFolderId by remember { mutableStateOf<String?>(null) }
    var lockOptionsItemId by remember { mutableStateOf<String?>(null) }
    var shortcutMenuTarget by remember { mutableStateOf<PinnedShortcutMenuTarget?>(null) }
    var contactMenuTarget by remember { mutableStateOf<ContactMenuTarget?>(null) }
    var shortcutIcons by remember { mutableStateOf<Map<String, ImageBitmap?>>(emptyMap()) }
    var cachedContactPhotos by remember { mutableStateOf<Map<String, ImageBitmap?>>(emptyMap()) }
    var appShortcutSearchResults by remember { mutableStateOf<List<AvailableAppShortcutItem>>(emptyList()) }
    var pendingPinSearchShortcut by remember { mutableStateOf<AvailableAppShortcutItem?>(null) }
    var contactSearchResults by remember { mutableStateOf<List<ContactInfo>>(emptyList()) }
    val pendingLegacyPinRequest by LegacyPinShortcutHub.pendingRequest.collectAsState()

    val activeNotifications by NotificationHub.notifications.collectAsState()
    val visibleNotifications = remember(
        activeNotifications,
        launcherState.settings.hideOngoingNotifications
    ) {
        val filtered = if (launcherState.settings.hideOngoingNotifications) {
            // Media notifications always stay visible even if ongoing or non-clearable
            activeNotifications.filter { it.isMedia || (it.isClearable && !it.isOngoing) }
        } else {
            activeNotifications
        }
        filtered.sortedWith(
            compareByDescending<ActiveNotificationItem> { it.isMedia }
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

    // Weather (Google Weather API) & Upcoming Calendar Events for the upgraded Notification Card
    val hasCalendarPermission = remember(resumeTick, permissionTick) {
        CalendarRepository.hasCalendarPermission(context)
    }
    val hasLocationPermission = remember(resumeTick, permissionTick) {
        WeatherRepository.hasLocationPermission(context)
    }
    val hasContactsPermission = remember(resumeTick, permissionTick) {
        ContactsRepository.hasContactsPermission(context)
    }
    var weatherRefreshTick by remember { mutableIntStateOf(0) }
    var lastHandledWeatherRefreshTick by remember { mutableIntStateOf(0) }
    var weatherScheduleTick by remember { mutableIntStateOf(0) }
    var pendingLocationForWeather by remember { mutableStateOf<Location?>(null) }
    var weatherState by remember { mutableStateOf<WeatherUiState>(WeatherUiState.MissingApiKey) }
    var lastWeatherFetchKey by remember { mutableStateOf("") }
    var upcomingCalendarEvents by remember { mutableStateOf<List<UpcomingCalendarEvent>>(emptyList()) }

    val hasNotificationCardOnHome = remember(launcherState.pages) {
        launcherState.pages.any { page -> page.items.any { it is HomeItem.NotificationCard } }
    }

    val latestWeatherState by rememberUpdatedState(weatherState)

    // Schedule an automatic 1-hour weather refresh while Home is active
    LaunchedEffect(
        isActivityStarted,
        hasNotificationCardOnHome,
        launcherState.settings.showWeatherInNotificationCard,
        launcherState.settings.weatherApiKey,
        weatherState
    ) {
        if (!isActivityStarted || !hasNotificationCardOnHome || !launcherState.settings.showWeatherInNotificationCard) {
            return@LaunchedEffect
        }
        if (launcherState.settings.weatherApiKey.isBlank()) return@LaunchedEffect
        val loaded = (weatherState as? WeatherUiState.Loaded)?.snapshot ?: return@LaunchedEffect
        val elapsed = (System.currentTimeMillis() - loaded.fetchedAtMillis).coerceAtLeast(0L)
        val remaining = (WeatherRepository.REFRESH_INTERVAL_MS - elapsed).coerceAtLeast(1_000L)
        delay(remaining)
        weatherScheduleTick++
    }

    // Dynamically refresh weather whenever device location moves by >= 10 km
    DisposableEffect(
        isActivityStarted,
        hasNotificationCardOnHome,
        launcherState.settings.showWeatherInNotificationCard,
        launcherState.settings.weatherApiKey,
        launcherState.settings.weatherManualLocation,
        hasLocationPermission
    ) {
        val shouldListen = isActivityStarted &&
            hasNotificationCardOnHome &&
            launcherState.settings.showWeatherInNotificationCard &&
            launcherState.settings.weatherApiKey.isNotBlank() &&
            launcherState.settings.weatherManualLocation.isBlank() &&
            hasLocationPermission

        if (!shouldListen) {
            onDispose {}
        } else {
            val unregister = WeatherRepository.registerLocationChangeListener(context) { newLoc ->
                val prev = when (val cur = latestWeatherState) {
                    is WeatherUiState.Loaded -> cur.snapshot
                    is WeatherUiState.Error -> cur.previous
                    is WeatherUiState.Loading -> cur.previous
                    else -> null
                }
                val movedEnough = prev == null || WeatherRepository.distanceMeters(
                    prev.latitude,
                    prev.longitude,
                    newLoc.latitude,
                    newLoc.longitude
                ) >= WeatherRepository.LOCATION_CHANGE_THRESHOLD_METERS
                if (movedEnough) {
                    pendingLocationForWeather = newLoc
                    weatherScheduleTick++
                }
            }
            onDispose { unregister() }
        }
    }

    LaunchedEffect(
        hasNotificationCardOnHome,
        launcherState.settings.showWeatherInNotificationCard,
        launcherState.settings.weatherApiKey,
        launcherState.settings.weatherUseFahrenheit,
        launcherState.settings.weatherManualLocation,
        hasLocationPermission,
        weatherRefreshTick,
        weatherScheduleTick,
        resumeTick
    ) {
        val settings = launcherState.settings
        if (!hasNotificationCardOnHome || !settings.showWeatherInNotificationCard) return@LaunchedEffect

        val configKey = "${settings.weatherApiKey}|${settings.weatherUseFahrenheit}|${settings.weatherManualLocation}|$hasLocationPermission"
        val prevSnapshot = when (val cur = weatherState) {
            is WeatherUiState.Loaded -> cur.snapshot
            is WeatherUiState.Error -> cur.previous
            is WeatherUiState.Loading -> cur.previous
            else -> null
        }

        val isManualRefresh = weatherRefreshTick != lastHandledWeatherRefreshTick
        val isConfigChanged = configKey != lastWeatherFetchKey
        val isStale = prevSnapshot == null ||
            (System.currentTimeMillis() - prevSnapshot.fetchedAtMillis) >= WeatherRepository.REFRESH_INTERVAL_MS

        var preResolvedLoc = pendingLocationForWeather
        pendingLocationForWeather = null

        var movedBeyondThreshold = false
        if (
            !isManualRefresh &&
            !isConfigChanged &&
            !isStale &&
            prevSnapshot != null &&
            settings.weatherApiKey.isNotBlank() &&
            settings.weatherManualLocation.isBlank() &&
            hasLocationPermission
        ) {
            val checkLoc = preResolvedLoc ?: WeatherRepository.getCurrentDeviceLocation(context)
            if (checkLoc != null) {
                val dist = WeatherRepository.distanceMeters(
                    prevSnapshot.latitude,
                    prevSnapshot.longitude,
                    checkLoc.latitude,
                    checkLoc.longitude
                )
                if (dist >= WeatherRepository.LOCATION_CHANGE_THRESHOLD_METERS) {
                    movedBeyondThreshold = true
                    preResolvedLoc = checkLoc
                }
            }
        }

        if (
            !isManualRefresh &&
            !isConfigChanged &&
            !isStale &&
            !movedBeyondThreshold &&
            weatherState is WeatherUiState.Loaded
        ) {
            return@LaunchedEffect
        }

        lastHandledWeatherRefreshTick = weatherRefreshTick

        if (settings.weatherApiKey.isBlank()) {
            lastWeatherFetchKey = configKey
            weatherState = WeatherUiState.MissingApiKey
            return@LaunchedEffect
        }

        if (settings.weatherManualLocation.isBlank() && !hasLocationPermission) {
            lastWeatherFetchKey = configKey
            weatherState = WeatherUiState.NeedsLocation
            return@LaunchedEffect
        }

        lastWeatherFetchKey = configKey
        weatherState = WeatherUiState.Loading(previous = if (isConfigChanged) null else prevSnapshot)
        weatherState = WeatherRepository.fetchCurrentWeather(
            context = context,
            apiKey = settings.weatherApiKey,
            useFahrenheit = settings.weatherUseFahrenheit,
            manualLocation = settings.weatherManualLocation,
            previous = if (isConfigChanged) null else prevSnapshot,
            preResolvedLocation = if (isConfigChanged || isManualRefresh) null else preResolvedLoc,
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
            upcomingCalendarEvents = emptyList()
            return@LaunchedEffect
        }
        upcomingCalendarEvents = CalendarRepository.loadUpcomingEvents(
            context = context,
            limit = launcherState.settings.calendarEventCount
        )
    }

    // App long-press popup & loaded shortcuts
    var appMenuTarget by remember { mutableStateOf<AppMenuTarget?>(null) }
    var appMenuShortcuts by remember { mutableStateOf<List<AppShortcutItem>>(emptyList()) }
    var hasShortcutPermission by remember { mutableStateOf(false) }

    // Widget picker state (supports adding to either a Home page OR a Folder)
    var widgetPickerDestination by remember { mutableStateOf<WidgetDestination?>(null) }
    var availableWidgets by remember { mutableStateOf<List<WidgetProviderItem>>(emptyList()) }
    var isLoadingWidgets by remember { mutableStateOf(false) }

    // Shortcut picker state (supports adding to a Home page, Folder, or App Drawer)
    var shortcutPickerDestination by remember { mutableStateOf<PinDestination?>(null) }
    var availableAppShortcuts by remember { mutableStateOf<List<AvailableAppShortcutItem>>(emptyList()) }
    var availableCreateShortcuts by remember { mutableStateOf<List<CreateShortcutActivityItem>>(emptyList()) }
    var isLoadingShortcuts by remember { mutableStateOf(false) }
    var shortcutPickerHasHostPerm by remember { mutableStateOf(false) }

    // Contact picker state (supports adding to a Home page, Folder, or App Drawer)
    var contactPickerDestination by remember { mutableStateOf<PinDestination?>(null) }
    var availableContacts by remember { mutableStateOf<List<ContactInfo>>(emptyList()) }
    var isLoadingContacts by remember { mutableStateOf(false) }

    val appsByKey = remember(allApps) { allApps.associateBy { it.key } }

    val lightStatusBarIcons = if (!launcherState.settings.transparentStatusBar || isDrawerOpen) {
        !palette.isDark
    } else {
        palette.homeUsesDarkText
    }
    val lightNavBarIcons = if (!launcherState.settings.transparentNavigationBar || isDrawerOpen) {
        !palette.isDark
    } else {
        palette.homeUsesDarkText
    }
    LaunchedEffect(lightStatusBarIcons, lightNavBarIcons) {
        onUpdateSystemBarAppearance(lightStatusBarIcons, lightNavBarIcons)
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                refreshTrigger++
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    LaunchedEffect(
        refreshTrigger,
        launcherState.settings.iconShape,
        launcherState.settings.reshapeLegacyIcons
    ) {
        allApps = AppRepository.loadLaunchableApps(
            context = context,
            iconShape = launcherState.settings.iconShape,
            reshapeLegacyIcons = launcherState.settings.reshapeLegacyIcons
        )
    }

    LaunchedEffect(
        refreshTrigger,
        launcherState.pinnedShortcuts,
        launcherState.settings.iconShape,
        launcherState.settings.reshapeLegacyIcons
    ) {
        shortcutIcons = AppRepository.loadPinnedShortcutIcons(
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
        cachedContactPhotos = ContactsRepository.loadContactPhotos(
            context = context,
            contacts = launcherState.cachedContacts,
            iconShape = launcherState.settings.iconShape
        )
    }

    LaunchedEffect(
        isDrawerOpen,
        drawerSearchQuery,
        launcherState.settings.iconShape,
        launcherState.settings.reshapeLegacyIcons,
        refreshTrigger,
        resumeTick
    ) {
        val q = drawerSearchQuery.trim()
        if (!isDrawerOpen || q.isEmpty()) {
            appShortcutSearchResults = emptyList()
            return@LaunchedEffect
        }
        delay(90L)
        appShortcutSearchResults = AppRepository.searchAppShortcuts(
            context = context,
            query = q,
            iconShape = launcherState.settings.iconShape,
            reshapeLegacyIcons = launcherState.settings.reshapeLegacyIcons
        )
    }

    LaunchedEffect(
        isDrawerOpen,
        drawerSearchQuery,
        hasContactsPermission,
        launcherState.settings.iconShape,
        permissionTick
    ) {
        val q = drawerSearchQuery.trim()
        if (!isDrawerOpen || q.isEmpty() || !hasContactsPermission) {
            contactSearchResults = emptyList()
            return@LaunchedEffect
        }
        delay(100L)
        contactSearchResults = ContactsRepository.searchContacts(
            context = context,
            query = q,
            iconShape = launcherState.settings.iconShape
        )
    }

    LaunchedEffect(appMenuTarget) {
        val target = appMenuTarget
        if (target == null) {
            appMenuShortcuts = emptyList()
        } else {
            hasShortcutPermission = AppRepository.hasShortcutPermission(context)
            appMenuShortcuts = AppRepository.loadAppShortcuts(context, target.app)
        }
    }

    LaunchedEffect(widgetPickerDestination) {
        if (widgetPickerDestination != null) {
            isLoadingWidgets = true
            availableWidgets = WidgetRepository.loadAvailableWidgets(context, appWidgetManager)
            isLoadingWidgets = false
        }
    }

    LaunchedEffect(shortcutPickerDestination) {
        if (shortcutPickerDestination != null) {
            isLoadingShortcuts = true
            shortcutPickerHasHostPerm = AppRepository.hasShortcutPermission(context)
            availableAppShortcuts = AppRepository.loadAllAvailableAppShortcuts(context)
            availableCreateShortcuts = AppRepository.loadCreateShortcutActivities(context)
            isLoadingShortcuts = false
        }
    }

    LaunchedEffect(contactPickerDestination, hasContactsPermission, permissionTick, resumeTick, launcherState.settings.iconShape) {
        if (contactPickerDestination != null && hasContactsPermission) {
            isLoadingContacts = true
            availableContacts = ContactsRepository.loadAllContacts(
                context = context,
                iconShape = launcherState.settings.iconShape
            )
            isLoadingContacts = false
        } else if (contactPickerDestination == null) {
            availableContacts = emptyList()
        }
    }

    BackHandler(enabled = true) {
        when {
            activeDrag != null -> {
                activeDrag = null
                appMenuTarget = null
                folderOptionsTarget = null
                lockOptionsItemId = null
                shortcutMenuTarget = null
            }
            contactMenuTarget != null -> contactMenuTarget = null
            shortcutMenuTarget != null -> shortcutMenuTarget = null
            appMenuTarget != null -> appMenuTarget = null
            folderOptionsTarget != null -> folderOptionsTarget = null
            lockOptionsItemId != null -> lockOptionsItemId = null
            openFolderTarget != null -> openFolderTarget = null
            resizingWidgetId != null -> resizingWidgetId = null
            drawerSearchQuery.isNotEmpty() -> drawerSearchQuery = ""
            isDrawerOpen -> {
                drawerAutoFocusSearch = false
                isDrawerOpen = false
            }
            pagerState.currentPage != 0 -> scope.launch { pagerState.animateScrollToPage(0) }
        }
    }

    // Edge-hover auto page switching while dragging over the Home Screen
    val edgeMarginPx = with(density) { 46.dp.toPx() }
    val dragEdgeDirection = remember(activeDrag, rootSize, edgeMarginPx) {
        val drag = activeDrag
        if (drag == null || !drag.isOverHomeCanvas || rootSize.width <= 0) {
            0
        } else if (drag.currentPosition.x < edgeMarginPx) {
            -1
        } else if (drag.currentPosition.x > rootSize.width - edgeMarginPx) {
            +1
        } else {
            0
        }
    }

    LaunchedEffect(dragEdgeDirection, pagerState.currentPage, launcherState.pages.size) {
        if (dragEdgeDirection == 0) return@LaunchedEffect
        delay(550)
        val current = pagerState.currentPage
        if (dragEdgeDirection < 0 && current > 0) {
            pagerState.animateScrollToPage(current - 1)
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
        activeDrag,
        rootSize,
        currentPageIndex,
        launcherState.pages,
        launcherState.settings,
        pageGridBounds.toMap(),
        homeTileBounds.toMap(),
        drawerTileBounds.toMap(),
        topZoneHeightPx
    ) {
        computeHoverTarget(
            drag = activeDrag,
            state = launcherState,
            stateHolder = stateHolder,
            currentPageIndex = currentPageIndex,
            rootSize = rootSize,
            topZoneHeightPx = topZoneHeightPx,
            gridBounds = pageGridBounds[currentPageIndex],
            homeTileBounds = homeTileBounds,
            drawerTileBounds = drawerTileBounds
        )
    }

    val draggedHomeItemId = when (val payload = activeDrag?.takeIf { it.hasEnteredDragMode }?.payload) {
        is DragPayload.HomeApp -> payload.itemId
        is DragPayload.HomeFolder -> payload.itemId
        is DragPayload.HomeWidget -> payload.itemId
        is DragPayload.HomeNotificationCard -> payload.itemId
        is DragPayload.HomeLockShortcut -> payload.itemId
        is DragPayload.HomePinnedShortcut -> payload.itemId
        is DragPayload.HomeContact -> payload.itemId
        else -> null
    }

    val draggedDrawerAppKey = when (val payload = activeDrag?.takeIf { it.hasEnteredDragMode }?.payload) {
        is DragPayload.DrawerApp -> payload.appKey
        else -> null
    }

    val draggedDrawerShortcutId = when (val payload = activeDrag?.takeIf { it.hasEnteredDragMode }?.payload) {
        is DragPayload.DrawerShortcut -> payload.shortcutId
        else -> null
    }

    val draggedDrawerContactLookupKey = when (val payload = activeDrag?.takeIf { it.hasEnteredDragMode }?.payload) {
        is DragPayload.DrawerContact -> payload.lookupKey
        else -> null
    }

    fun launchTrackedApp(app: AppInfo) {
        stateHolder.recordAppLaunch(app.key)
        onLaunchApp(app)
    }

    fun resolveAppKeyForPinnedShortcut(shortcut: PinnedShortcut): String? {
        if (!shortcut.intentUri.isNullOrBlank()) {
            val parsed = runCatching {
                Intent.parseUri(shortcut.intentUri, Intent.URI_INTENT_SCHEME)
            }.getOrNull()
            val comp = parsed?.component
            if (comp != null) {
                val exactKey = "${comp.packageName}/${comp.className}"
                if (exactKey in appsByKey) return exactKey
                val byCompPkg = allApps.firstOrNull { it.packageName == comp.packageName }
                if (byCompPkg != null) return byCompPkg.key
            }
            val resolvedPkg = parsed?.let {
                runCatching {
                    context.packageManager.resolveActivity(it, 0)?.activityInfo?.packageName
                }.getOrNull()
            }
            if (!resolvedPkg.isNullOrBlank()) {
                val byResolved = allApps.firstOrNull { it.packageName == resolvedPkg }
                if (byResolved != null) return byResolved.key
            }
        }
        if (shortcut.packageName.isNotBlank()) {
            return allApps.firstOrNull { it.packageName == shortcut.packageName }?.key
        }
        return null
    }

    fun launchTrackedPinnedShortcut(shortcut: PinnedShortcut) {
        stateHolder.recordShortcutLaunch(shortcut.id)
        onLaunchPinnedShortcut(shortcut)
    }

    fun openTrackedContact(contact: CachedContact) {
        stateHolder.recordContactInteraction(contact)
        onOpenContact(contact)
    }

    fun dialTrackedContact(contact: CachedContact) {
        val phone = contact.primaryPhone
        if (phone.isNullOrBlank()) {
            openTrackedContact(contact)
            return
        }
        stateHolder.recordContactInteraction(contact)
        onDialContact(phone)
    }

    fun messageTrackedContact(contact: CachedContact) {
        val phone = contact.primaryPhone
        if (phone.isNullOrBlank()) {
            openTrackedContact(contact)
            return
        }
        stateHolder.recordContactInteraction(contact)
        onMessageContact(phone)
    }

    fun showImmediateLongPressOverlay(payload: DragPayload) {
        when (payload) {
            is DragPayload.DrawerFolder -> {
                folderOptionsTarget = FolderContextTarget(payload.folderId, FolderLocation.DRAWER)
            }
            is DragPayload.HomeFolder -> {
                folderOptionsTarget = FolderContextTarget(payload.folderId, FolderLocation.HOME)
            }
            is DragPayload.DrawerApp -> {
                appsByKey[payload.appKey]?.let { app ->
                    appMenuTarget = AppMenuTarget(app = app, homeItemId = null)
                }
            }
            is DragPayload.DrawerShortcut -> {
                val inDrawer = stateHolder.state.isShortcutInDrawer(payload.shortcutId)
                shortcutMenuTarget = PinnedShortcutMenuTarget(
                    shortcutId = payload.shortcutId,
                    homeItemId = null,
                    folderId = null,
                    isInDrawer = inDrawer,
                    isMostUsedOnly = !inDrawer
                )
            }

            is DragPayload.HomeApp -> {
                appsByKey[payload.appKey]?.let { app ->
                    appMenuTarget = AppMenuTarget(app = app, homeItemId = payload.itemId)
                }
            }
            is DragPayload.HomeLockShortcut -> {
                lockOptionsItemId = payload.itemId
            }
            is DragPayload.HomePinnedShortcut -> {
                shortcutMenuTarget = PinnedShortcutMenuTarget(
                    shortcutId = payload.shortcutId,
                    homeItemId = payload.itemId,
                    folderId = null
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
                        isMostUsedOnly = !inDrawer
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
                        isMostUsedOnly = false
                    )
                }
            }
            is DragPayload.FolderApp -> {
                appsByKey[payload.appKey]?.let { app ->
                    appMenuTarget = AppMenuTarget(
                        app = app,
                        homeItemId = null,
                        folderId = if (payload.isSmartFolder) null else payload.folderId
                    )
                }
            }
            is DragPayload.FolderShortcut -> {
                shortcutMenuTarget = PinnedShortcutMenuTarget(
                    shortcutId = payload.shortcutId,
                    homeItemId = null,
                    folderId = if (payload.isSmartFolder) null else payload.folderId,
                    isInDrawer = false,
                    isMostUsedOnly = payload.isSmartFolder
                )
            }
            is DragPayload.FolderContact -> {
                stateHolder.state.cachedContacts[payload.lookupKey]?.let { c ->
                    contactMenuTarget = ContactMenuTarget(
                        contact = c,
                        homeItemId = null,
                        folderId = if (payload.isSmartFolder) null else payload.folderId,
                        isInDrawer = false,
                        isMostUsedOnly = payload.isSmartFolder
                    )
                }
            }
            is DragPayload.HomeWidget, is DragPayload.HomeNotificationCard -> Unit
        }
    }

    fun dismissImmediateOverlays() {
        appMenuTarget = null
        folderOptionsTarget = null
        lockOptionsItemId = null
        shortcutMenuTarget = null
        contactMenuTarget = null
    }

    fun syncPinnedShortcutsForPkg(pkg: String) {
        if (pkg.isNotBlank()) {
            AppRepository.syncSystemPinnedShortcutsForPackage(
                context,
                pkg,
                stateHolder.referencedLauncherShortcutIdsForPackage(pkg)
            )
        }
    }

    fun handleDragEnd(wasShortLongPress: Boolean) {
        val drag = activeDrag
        activeDrag = null
        if (drag == null) return

        if (wasShortLongPress) {
            // Ensure overlay is visible and now stays interactive after finger lift
            showImmediateLongPressOverlay(drag.payload)
            return
        }

        dismissImmediateOverlays()

        val liveState = stateHolder.state
        val livePageIndex = pagerState.currentPage.coerceIn(0, (liveState.pages.size - 1).coerceAtLeast(0))

        val finalHover = computeHoverTarget(
            drag = drag,
            state = liveState,
            stateHolder = stateHolder,
            currentPageIndex = livePageIndex,
            rootSize = rootSize,
            topZoneHeightPx = topZoneHeightPx,
            gridBounds = pageGridBounds[livePageIndex],
            homeTileBounds = homeTileBounds,
            drawerTileBounds = drawerTileBounds
        )

        if (finalHover == HoverTarget.BottomCancelZone) return

        when (val payload = drag.payload) {
            is DragPayload.DrawerFolder -> {
                val folder = liveState.resolveFolder(payload.folderId, appsByKey.keys)
                val preferredCell = (finalHover as? HoverTarget.HomeGridSlot)?.let {
                    GridCell(it.rect.col, it.rect.row)
                }
                val linked = stateHolder.linkFolderToHome(payload.folderId, livePageIndex, preferredCell)
                isDrawerOpen = false
                drawerSearchQuery = ""
                if (linked && folder != null) {
                    onShowToast("Linked '${folder.name}' to Home Screen")
                } else if (folder != null) {
                    onShowToast("'${folder.name}' is already linked on Home")
                }
            }

            is DragPayload.DrawerApp -> {
                if (drag.promotedToHome || finalHover == HoverTarget.TopHomeDropZone) {
                    isDrawerOpen = false
                    drawerSearchQuery = ""
                    when (finalHover) {
                        is HoverTarget.HomeApp -> {
                            stateHolder.mergeAppsIntoHomeFolder(
                                draggedAppKey = payload.appKey,
                                draggedHomeItemId = null,
                                targetHomeItemId = finalHover.itemId,
                                targetAppKey = finalHover.appKey,
                                targetPageIndex = livePageIndex
                            )
                            onShowToast("Created Home folder")
                        }
                        is HoverTarget.HomeFolder -> {
                            stateHolder.dropAppIntoFolder(finalHover.folderId, payload.appKey)
                            val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                            onShowToast("Added to $name")
                        }
                        else -> {
                            val app = appsByKey[payload.appKey]
                            val preferredCell = (finalHover as? HoverTarget.HomeGridSlot)?.let {
                                GridCell(it.rect.col, it.rect.row)
                            }
                            val added = stateHolder.addAppToHome(payload.appKey, livePageIndex, preferredCell)
                            if (added && app != null) {
                                onShowToast("Pinned '${app.label}' to Page ${livePageIndex + 1}")
                            } else if (app != null) {
                                onShowToast("'${app.label}' is already on this page")
                            }
                        }
                    }
                } else {
                    when (finalHover) {
                        is HoverTarget.DrawerApp -> {
                            stateHolder.mergeAppsIntoDrawerFolder(finalHover.appKey, payload.appKey)
                            onShowToast("Created Drawer folder")
                        }
                        is HoverTarget.DrawerFolder -> {
                            stateHolder.dropAppIntoFolder(finalHover.folderId, payload.appKey)
                            val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                            onShowToast("Added to $name")
                        }
                        else -> Unit
                    }
                }
            }

            is DragPayload.DrawerShortcut -> {
                val sc = liveState.pinnedShortcuts[payload.shortcutId]
                if (drag.promotedToHome || finalHover == HoverTarget.TopHomeDropZone) {
                    isDrawerOpen = false
                    drawerSearchQuery = ""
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
                                onShowToast("Added to $name")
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
                                onShowToast(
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
                                onShowToast("Moved shortcut into $name")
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
                        onShowToast("Removed from Home")
                    }
                    HoverTarget.TopUninstallZone -> {
                        appsByKey[payload.appKey]?.let { onUninstallApp(it) }
                    }
                    is HoverTarget.HomeApp -> {
                        stateHolder.mergeAppsIntoHomeFolder(
                            draggedAppKey = payload.appKey,
                            draggedHomeItemId = payload.itemId,
                            targetHomeItemId = finalHover.itemId,
                            targetAppKey = finalHover.appKey,
                            targetPageIndex = livePageIndex
                        )
                        onShowToast("Created folder")
                    }
                    is HoverTarget.HomeFolder -> {
                        stateHolder.dropAppIntoFolder(
                            folderId = finalHover.folderId,
                            appKey = payload.appKey,
                            draggedHomeItemId = payload.itemId
                        )
                        val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                        onShowToast("Added to $name")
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
                        onShowToast(if (wasLinked) "Unlinked from Home" else "Removed folder")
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
                        if (resizingWidgetId == payload.itemId) resizingWidgetId = null
                        stateHolder.removeHomeItem(payload.itemId)
                        onShowToast("Widget removed")
                    }
                    is HoverTarget.HomeFolder -> {
                        if (resizingWidgetId == payload.itemId) resizingWidgetId = null
                        if (stateHolder.moveHomeWidgetToFolder(payload.itemId, finalHover.folderId)) {
                            val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                            onShowToast("Placed widget inside $name")
                        }
                    }
                    is HoverTarget.HomeGridSlot -> {
                        val moved = stateHolder.moveHomeItemToCell(
                            itemId = payload.itemId,
                            targetPageIndex = livePageIndex,
                            targetCell = GridCell(finalHover.rect.col, finalHover.rect.row)
                        )
                        if (!moved) {
                            onShowToast("Not enough space there")
                        }
                    }
                    else -> {
                        if (payload.sourcePageIndex != livePageIndex) {
                            if (!stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)) {
                                onShowToast("Not enough space on Page ${livePageIndex + 1}")
                            }
                        }
                    }
                }
            }

            is DragPayload.HomeNotificationCard -> {
                when (finalHover) {
                    HoverTarget.TopRemoveZone -> {
                        if (resizingWidgetId == payload.itemId) resizingWidgetId = null
                        stateHolder.removeHomeItem(payload.itemId)
                        onShowToast("Notification widget removed")
                    }
                    is HoverTarget.HomeGridSlot -> {
                        val moved = stateHolder.moveHomeItemToCell(
                            itemId = payload.itemId,
                            targetPageIndex = livePageIndex,
                            targetCell = GridCell(finalHover.rect.col, finalHover.rect.row)
                        )
                        if (!moved) {
                            onShowToast("Not enough space there")
                        }
                    }
                    else -> {
                        if (payload.sourcePageIndex != livePageIndex) {
                            if (!stateHolder.moveHomeItemToPage(payload.itemId, livePageIndex)) {
                                onShowToast("Not enough space on Page ${livePageIndex + 1}")
                            }
                        }
                    }
                }
            }

            is DragPayload.HomeLockShortcut -> {
                when (finalHover) {
                    HoverTarget.TopRemoveZone -> {
                        stateHolder.removeHomeItem(payload.itemId)
                        onShowToast("Lock shortcut removed")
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
                        syncPinnedShortcutsForPkg(pkg)
                        onShowToast("Shortcut removed")
                    }
                    is HoverTarget.HomeFolder -> {
                        if (stateHolder.dropPinnedShortcutIntoFolder(
                                folderId = finalHover.folderId,
                                shortcutId = payload.shortcutId,
                                draggedHomeItemId = payload.itemId
                            )
                        ) {
                            val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                            onShowToast("Moved shortcut into $name")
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
                    isDrawerOpen = false
                    drawerSearchQuery = ""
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
                                onShowToast("Added to $name")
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
                                onShowToast(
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
                                onShowToast("Moved contact into $name")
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
                        onShowToast("Contact removed from Home")
                    }
                    is HoverTarget.HomeFolder -> {
                        if (stateHolder.dropContactIntoFolder(
                                folderId = finalHover.folderId,
                                lookupKey = payload.lookupKey,
                                draggedHomeItemId = payload.itemId
                            )
                        ) {
                            val name = liveState.folders[finalHover.folderId]?.name ?: "folder"
                            onShowToast("Moved contact into $name")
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
                openFolderTarget = null
                val app = appsByKey[payload.appKey]
                val removeFromSrc = !payload.isSmartFolder
                val onHomeCanvas = payload.fromLocation == FolderLocation.HOME ||
                    drag.promotedToHome ||
                    finalHover == HoverTarget.TopHomeDropZone

                if (onHomeCanvas) {
                    isDrawerOpen = false
                    drawerSearchQuery = ""
                    when (finalHover) {
                        HoverTarget.TopRemoveZone -> {
                            if (removeFromSrc) {
                                stateHolder.removeAppFromFolder(payload.folderId, payload.appKey)
                                onShowToast("Removed from folder")
                            } else {
                                stateHolder.removeFromMostUsed(payload.appKey)
                                onShowToast("Removed from Most Used")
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
                                onShowToast("Moved to $name")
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
                            onShowToast("Created Home folder")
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
                                onShowToast(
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
                                onShowToast("Moved to $name")
                            }
                        }
                        is HoverTarget.DrawerApp -> {
                            if (removeFromSrc) {
                                stateHolder.removeAppFromFolder(payload.folderId, payload.appKey)
                            }
                            stateHolder.mergeAppsIntoDrawerFolder(finalHover.appKey, payload.appKey)
                            onShowToast("Created Drawer folder")
                        }
                        else -> {
                            if (removeFromSrc) {
                                stateHolder.removeAppFromFolder(payload.folderId, payload.appKey)
                                onShowToast("Moved '${app?.label ?: "app"}' out of folder")
                            }
                        }
                    }
                }
            }

            is DragPayload.FolderShortcut -> {
                openFolderTarget = null
                val sc = liveState.pinnedShortcuts[payload.shortcutId]
                val removeFromSrc = !payload.isSmartFolder
                val onHomeCanvas = payload.fromLocation == FolderLocation.HOME ||
                    drag.promotedToHome ||
                    finalHover == HoverTarget.TopHomeDropZone

                if (onHomeCanvas) {
                    isDrawerOpen = false
                    drawerSearchQuery = ""
                    when (finalHover) {
                        HoverTarget.TopRemoveZone -> {
                            val pkg = sc?.packageName.orEmpty()
                            if (removeFromSrc) {
                                stateHolder.removeShortcutFromFolder(payload.folderId, payload.shortcutId)
                                onShowToast("Removed shortcut from folder")
                            } else {
                                stateHolder.removeFromMostUsed(MostUsedKeys.forShortcut(payload.shortcutId))
                                onShowToast("Removed shortcut from Most Used")
                            }
                            syncPinnedShortcutsForPkg(pkg)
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
                                onShowToast("Moved shortcut into $name")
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
                                syncPinnedShortcutsForPkg(sc.packageName)
                                onShowToast(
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
                                onShowToast("Moved shortcut into $name")
                            }
                        }
                        else -> {
                            stateHolder.linkPinnedShortcutToDrawer(payload.shortcutId)
                            if (removeFromSrc) {
                                stateHolder.removeShortcutFromFolder(payload.folderId, payload.shortcutId)
                            }
                            if (sc != null) {
                                syncPinnedShortcutsForPkg(sc.packageName)
                                onShowToast("Moved '${sc.label}' to App Drawer")
                            }
                        }
                    }
                }
            }

            is DragPayload.FolderContact -> {
                openFolderTarget = null
                val contact = liveState.cachedContacts[payload.lookupKey]
                val removeFromSrc = !payload.isSmartFolder
                val onHomeCanvas = payload.fromLocation == FolderLocation.HOME ||
                    drag.promotedToHome ||
                    finalHover == HoverTarget.TopHomeDropZone

                if (onHomeCanvas) {
                    isDrawerOpen = false
                    drawerSearchQuery = ""
                    when (finalHover) {
                        HoverTarget.TopRemoveZone -> {
                            if (removeFromSrc) {
                                stateHolder.removeContactFromFolder(payload.folderId, payload.lookupKey)
                                onShowToast("Removed contact from folder")
                            } else {
                                stateHolder.removeFromMostUsed(MostUsedKeys.forContact(payload.lookupKey))
                                onShowToast("Removed contact from Most Used")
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
                                onShowToast("Moved contact into $name")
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
                                onShowToast(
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
                                onShowToast("Moved contact into $name")
                            }
                        }
                        else -> {
                            stateHolder.linkContactToDrawer(payload.lookupKey)
                            if (removeFromSrc) {
                                stateHolder.removeContactFromFolder(payload.folderId, payload.lookupKey)
                            }
                            if (contact != null) {
                                onShowToast("Moved '${contact.displayName}' to App Drawer")
                            }
                        }
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { rootSize = it }
    ) {
        HomeScreen(
            state = launcherState,
            pagerState = pagerState,
            appsByKey = appsByKey,
            shortcutIcons = shortcutIcons,
            cachedContactPhotos = cachedContactPhotos,
            appWidgetHost = appWidgetHost,
            appWidgetManager = appWidgetManager,
            notifications = visibleNotifications,
            hiddenOngoingCount = hiddenOngoingCount,
            hasNotificationAccess = hasNotificationAccess,
            weatherState = weatherState,
            hasCalendarPermission = hasCalendarPermission,
            upcomingCalendarEvents = upcomingCalendarEvents,
            resizingWidgetId = resizingWidgetId,
            draggedHomeItemId = draggedHomeItemId,
            hoverTarget = hoverTarget,
            isDropTargetActive = activeDrag?.isOverHomeCanvas == true && hoverTarget != HoverTarget.BottomCancelZone,
            isDragActive = activeDrag?.hasEnteredDragMode == true,
            onRegisterGridBounds = { pageIdx, rect ->
                pageGridBounds[pageIdx] = rect
            },
            onRegisterTileBounds = { pageIdx, itemId, rect ->
                homeTileBounds["$pageIdx:$itemId"] = rect
            },
            onUnregisterTileBounds = { pageIdx, itemId ->
                homeTileBounds.remove("$pageIdx:$itemId")
            },
            onLongPressEmptySpace = { isHomeMenuOpen = true },
            onLongPressClock = { isClockHideConfirmOpen = true },
            onOpenDrawer = {
                resizingWidgetId = null
                drawerAutoFocusSearch = false
                isDrawerOpen = true
            },
            onOpenSearch = {
                resizingWidgetId = null
                drawerSearchQuery = ""
                drawerAutoFocusSearch = true
                isDrawerOpen = true
            },
            onLaunchApp = { launchTrackedApp(it) },
            onLaunchPinnedShortcut = { launchTrackedPinnedShortcut(it) },
            onOpenContact = { openTrackedContact(it) },
            onFolderClick = { folder ->
                openFolderTarget = FolderContextTarget(folder.id, FolderLocation.HOME)
            },
            onStartHomeDrag = { payload, startPos ->
                if (payload !is DragPayload.HomeWidget && payload !is DragPayload.HomeNotificationCard) {
                    resizingWidgetId = null
                }
                activeDrag = ActiveDrag(payload = payload, currentPosition = startPos)
                showImmediateLongPressOverlay(payload)
            },
            onHomeDragDelta = { delta ->
                activeDrag = activeDrag?.let { current ->
                    val nextDist = current.totalDistancePx + delta.getDistance()
                    val next = current.copy(
                        currentPosition = current.currentPosition + delta,
                        totalDistancePx = nextDist
                    )
                    if (next.hasEnteredDragMode) {
                        dismissImmediateOverlays()
                    }
                    next
                }
            },
            onEndHomeDrag = { handleDragEnd(it) },
            onCancelHomeDrag = {
                val wasDragging = activeDrag?.hasEnteredDragMode == true
                activeDrag = null
                if (wasDragging) dismissImmediateOverlays()
            },
            onLongPressWidget = { widgetId -> resizingWidgetId = widgetId },
            onFinishResizeWidget = { resizingWidgetId = null },
            onResizeWidgetSpan = { id, newColSpan, newRowSpan ->
                if (!stateHolder.resizeWidgetSpan(id, newColSpan, newRowSpan)) {
                    onShowToast("Not enough grid space to resize")
                }
            },
            onResizeWidgetRect = { id, newRect ->
                stateHolder.resizeWidgetRect(id, newRect)
            },
            onOpenWidgetSettings = { appWidgetId ->
                resizingWidgetId = null
                onOpenWidgetSettings(appWidgetId)
            },
            onToggleHomeWidgetPadding = { itemId ->
                stateHolder.toggleHomeWidgetPadding(itemId)
            },
            onMoveWidgetToFolderClick = { widgetItemId ->
                movingWidgetToFolderId = widgetItemId
            },
            onRebindHomeWidgetClick = { widgetItem ->
                widgetItem.providerComponent?.let { comp ->
                    onRequestRebindWidget(comp, WidgetDestination.RebindHomeWidget(widgetItem.id))
                }
            },
            onRemoveHomeItem = { id ->
                if (resizingWidgetId == id) resizingWidgetId = null
                stateHolder.removeHomeItem(id)
            },
            onRefreshWeather = { weatherRefreshTick++ },
            onConfigureWeather = { isWeatherConfigOpen = true },
            onRequestLocationPermission = onRequestLocationPermission,
            onOpenWeatherDetails = {
                val loc = (weatherState as? WeatherUiState.Loaded)?.snapshot?.locationName
                onOpenWeatherDetails(loc)
            },
            onRequestCalendarPermission = onRequestCalendarPermission,
            onOpenCalendarEvent = onOpenCalendarEvent,
            onOpenCalendarApp = onOpenCalendarApp,
            onRequestNotificationAccess = onOpenNotificationAccessSettings,
            onOpenNotification = onOpenNotification,
            onTriggerNotificationAction = onTriggerNotificationAction,
            onSendDirectReply = onSendDirectReply,
            onDismissNotification = { key -> NotificationHub.dismiss(key) },
            onClearAllClearableNotifications = { NotificationHub.clearAllClearable() },
            onLockScreenClick = onLockScreen
        )

        if (isDrawerOpen) {
            val isDraggingOverHome = activeDrag?.isOverHomeCanvas == true
            val isDraggingDrawerAppInDrawer = activeDrag?.let {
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
                allApps = allApps,
                appsByKey = appsByKey,
                shortcutIcons = shortcutIcons,
                cachedContactPhotos = cachedContactPhotos,
                appShortcutSearchResults = appShortcutSearchResults,
                contactSearchResults = contactSearchResults,
                hasContactsPermission = hasContactsPermission,
                searchQuery = drawerSearchQuery,
                autoFocusSearch = drawerAutoFocusSearch,
                refreshKey = resumeTick,
                isDraggingOverHome = isDraggingOverHome,
                isDraggingDrawerAppInDrawer = isDraggingDrawerAppInDrawer,
                draggedAppKey = draggedDrawerAppKey,
                draggedShortcutId = draggedDrawerShortcutId,
                draggedContactLookupKey = draggedDrawerContactLookupKey,
                hoverTarget = hoverTarget,
                onSearchAutoFocusConsumed = { drawerAutoFocusSearch = false },
                onRegisterDrawerBounds = { key, rect ->
                    drawerTileBounds[key] = rect
                },
                onUnregisterDrawerBounds = { key ->
                    drawerTileBounds.remove(key)
                },
                onSearchQueryChange = { drawerSearchQuery = it },
                onClose = {
                    drawerSearchQuery = ""
                    drawerAutoFocusSearch = false
                    isDrawerOpen = false
                },
                onCreateDrawerFolder = { creatingFolderLocation = FolderLocation.DRAWER },
                onAddDrawerShortcut = { shortcutPickerDestination = PinDestination.DrawerTarget },
                onAddDrawerContact = { contactPickerDestination = PinDestination.DrawerTarget },
                onCreateContact = { onRequestCreateContact(null) },
                onOpenSettings = { isSettingsOpen = true },
                onBackupLayout = onBackupLayout,
                onRestoreLayout = onRestoreLayout,
                onRequestContactsPermission = onRequestContactsPermission,
                onLaunchApp = { app ->
                    if (drawerSearchQuery.isNotBlank()) {
                        stateHolder.recordRecentSearchItem(RecentSearchItem.App(app.key))
                    }
                    isDrawerOpen = false
                    drawerAutoFocusSearch = false
                    drawerSearchQuery = ""
                    launchTrackedApp(app)
                },
                onLaunchPinnedShortcut = { sc ->
                    if (drawerSearchQuery.isNotBlank()) {
                        stateHolder.recordRecentSearchItem(RecentSearchItem.Shortcut(sc.id))
                    }
                    isDrawerOpen = false
                    drawerAutoFocusSearch = false
                    drawerSearchQuery = ""
                    launchTrackedPinnedShortcut(sc)
                },
                onLaunchAvailableShortcut = { item ->
                    val cached = AppRepository.buildPinnedShortcutFromShortcutInfo(context, item.shortcutInfo)
                    val savedId = stateHolder.recordAppShortcutLaunch(cached)
                    if (drawerSearchQuery.isNotBlank()) {
                        stateHolder.recordRecentSearchItem(RecentSearchItem.Shortcut(savedId))
                    }
                    isDrawerOpen = false
                    drawerAutoFocusSearch = false
                    drawerSearchQuery = ""
                    if (!AppRepository.launchShortcutInfo(context, item.shortcutInfo)) {
                        onShowToast("Unable to open shortcut")
                    }
                },
                onPinAvailableShortcut = { item ->
                    pendingPinSearchShortcut = item
                },
                onOpenContact = { contact ->
                    if (drawerSearchQuery.isNotBlank()) {
                        stateHolder.recordRecentSearchContact(contact)
                    }
                    isDrawerOpen = false
                    drawerAutoFocusSearch = false
                    drawerSearchQuery = ""
                    openTrackedContact(contact)
                },
                onDialContact = { contact ->
                    if (drawerSearchQuery.isNotBlank()) {
                        stateHolder.recordRecentSearchContact(contact)
                    }
                    isDrawerOpen = false
                    drawerAutoFocusSearch = false
                    drawerSearchQuery = ""
                    dialTrackedContact(contact)
                },
                onMessageContact = { contact ->
                    if (drawerSearchQuery.isNotBlank()) {
                        stateHolder.recordRecentSearchContact(contact)
                    }
                    isDrawerOpen = false
                    drawerAutoFocusSearch = false
                    drawerSearchQuery = ""
                    messageTrackedContact(contact)
                },
                onLongPressContact = { contact ->
                    val inDrawer = launcherState.isContactInDrawer(contact.lookupKey)
                    contactMenuTarget = ContactMenuTarget(
                        contact = contact,
                        isInDrawer = inDrawer,
                        isMostUsedOnly = !inDrawer && (MostUsedKeys.forContact(contact.lookupKey) in launcherState.appUsageStats)
                    )
                },
                onFolderClick = { folder ->
                    if (drawerSearchQuery.isNotBlank()) {
                        stateHolder.recordRecentSearchItem(RecentSearchItem.Folder(folder.id))
                    }
                    openFolderTarget = FolderContextTarget(folder.id, FolderLocation.DRAWER)
                },
                onRemoveRecentSearchItem = { itemId ->
                    stateHolder.removeRecentSearchItem(itemId)
                    onShowToast("Removed from recent searches")
                },
                onClearRecentSearches = {
                    stateHolder.clearRecentSearchItems()
                    onShowToast("Recent searches cleared")
                },
                onStartDrag = { payload, startPos ->
                    activeDrag = ActiveDrag(payload = payload, currentPosition = startPos)
                    showImmediateLongPressOverlay(payload)
                },
                onDragDelta = { delta ->
                    activeDrag = activeDrag?.let { current ->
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
                            dismissImmediateOverlays()
                        }
                        next
                    }
                },
                onEndDrag = { handleDragEnd(it) },
                onCancelDrag = {
                    val wasDragging = activeDrag?.hasEnteredDragMode == true
                    activeDrag = null
                    if (wasDragging) dismissImmediateOverlays()
                }
            )
        }

        if (!launcherState.settings.transparentStatusBar) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(palette.systemBarColor)
            )
        }

        if (!launcherState.settings.transparentNavigationBar) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsBottomHeight(WindowInsets.navigationBars)
                    .background(palette.systemBarColor)
            )
        }

        // Top Remove / Uninstall drop targets when dragging a Home item (App, Folder, or Widget)
        activeDrag?.let { drag ->
            val isHomeDrag = drag.payload is DragPayload.HomeApp ||
                drag.payload is DragPayload.HomeFolder ||
                drag.payload is DragPayload.HomeWidget ||
                drag.payload is DragPayload.HomeNotificationCard ||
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

            // Bottom Cancel pill when dragging from Drawer onto Home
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
                    shortcutIcons = shortcutIcons,
                    cachedContacts = launcherState.cachedContacts,
                    cachedContactPhotos = cachedContactPhotos,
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

        val isLongPressHeld = activeDrag != null && activeDrag?.hasEnteredDragMode != true

        // In-window Open Folder overlay (rendered below AppLongPressMenuOverlay so folder app long-press pops above it)
        openFolderTarget?.let { target ->
            val folder = launcherState.resolveFolder(target.folderId, appsByKey.keys)
            if (folder == null) {
                openFolderTarget = null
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
                val heldFolderTileKey = when (val p = activeDrag?.payload) {
                    is DragPayload.FolderApp -> "folder_app:${p.folderId}:${p.appKey}"
                    is DragPayload.FolderShortcut -> "folder_sc:${p.folderId}:${p.shortcutId}"
                    is DragPayload.FolderContact -> "folder_contact:${p.folderId}:${p.lookupKey}"
                    else -> null
                }
                FolderOpenOverlay(
                    folder = folder,
                    isLinked = isLinked,
                    location = target.location,
                    isDraggingOutOfFolder = activeDrag?.isDraggingOutOfFolder == true,
                    heldFolderTileKey = heldFolderTileKey,
                    smartMostUsedEntries = smartEntries,
                    iconSizePercent = launcherState.settings.iconSizePercent,
                    iconShape = launcherState.settings.iconShape,
                    appsByKey = appsByKey,
                    pinnedShortcuts = launcherState.pinnedShortcuts,
                    shortcutIcons = shortcutIcons,
                    cachedContacts = launcherState.cachedContacts,
                    cachedContactPhotos = cachedContactPhotos,
                    appWidgetHost = appWidgetHost,
                    appWidgetManager = appWidgetManager,
                    onDismiss = { openFolderTarget = null },
                    onLaunchApp = { app ->
                        isDrawerOpen = false
                        drawerAutoFocusSearch = false
                        launchTrackedApp(app)
                    },
                    onLaunchPinnedShortcut = { sc ->
                        isDrawerOpen = false
                        drawerAutoFocusSearch = false
                        launchTrackedPinnedShortcut(sc)
                    },
                    onOpenContact = { contact ->
                        isDrawerOpen = false
                        drawerAutoFocusSearch = false
                        openTrackedContact(contact)
                    },
                    onStartFolderDrag = { payload, startPos ->
                        // Keep icon popup closed while holding so it never intercepts or cancels dragging out of the folder;
                        // releasing without dragging opens the item's options menu in handleDragEnd(wasShortLongPress = true).
                        dismissImmediateOverlays()
                        activeDrag = ActiveDrag(payload = payload, currentPosition = startPos)
                    },
                    onFolderDragDelta = { delta ->
                        activeDrag = activeDrag?.let { current ->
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
                    onEndFolderDrag = { handleDragEnd(it) },
                    onCancelFolderDrag = {
                        activeDrag = null
                    },
                    onRenameClick = { renameFolderId = folder.id },
                    onManageAppsClick = { manageAppsFolderId = folder.id },
                    onAddWidgetClick = {
                        widgetPickerDestination = WidgetDestination.FolderTarget(folder.id)
                    },
                    onAddShortcutClick = if (!isSmart) {
                        {
                            shortcutPickerDestination = PinDestination.FolderTarget(folder.id)
                        }
                    } else {
                        null
                    },
                    onAddContactClick = if (!isSmart) {
                        {
                            contactPickerDestination = PinDestination.FolderTarget(folder.id)
                        }
                    } else {
                        null
                    },
                    defaultRemoveWidgetPadding = launcherState.settings.removeWidgetPadding,
                    onResizeFolderWidget = { fwId, deltaDp ->
                        stateHolder.resizeFolderWidget(folder.id, fwId, deltaDp)
                    },
                    onOpenFolderWidgetSettings = { appWidgetId ->
                        onOpenWidgetSettings(appWidgetId)
                    },
                    onToggleFolderWidgetPadding = { fwId ->
                        stateHolder.toggleFolderWidgetPadding(folder.id, fwId)
                    },
                    onMoveFolderWidgetToHome = { fwId ->
                        if (stateHolder.moveFolderWidgetToHome(folder.id, fwId, currentPageIndex)) {
                            openFolderTarget = null
                            isDrawerOpen = false
                            onShowToast("Moved widget to Page ${currentPageIndex + 1}")
                        }
                    },
                    onRebindFolderWidget = { fw ->
                        fw.providerComponent?.let { comp ->
                            onRequestRebindWidget(
                                comp,
                                WidgetDestination.RebindFolderWidget(folder.id, fw.id)
                            )
                        }
                    },
                    onRemoveFolderWidget = { fwId ->
                        stateHolder.removeWidgetFromFolder(folder.id, fwId)
                    },
                    onLinkToggle = {
                        if (target.location == FolderLocation.DRAWER) {
                            if (stateHolder.linkFolderToHome(folder.id, currentPageIndex)) {
                                onShowToast("Pinned '${folder.name}' to Home Screen")
                            }
                        } else {
                            if (stateHolder.linkFolderToDrawer(folder.id)) {
                                onShowToast("Shown '${folder.name}' in App Drawer")
                            }
                        }
                    },
                    onDeleteOrUnlinkClick = {
                        openFolderTarget = null
                        if (isLinked || isSmart) {
                            if (target.location == FolderLocation.HOME) {
                                stateHolder.unlinkFolderFromHome(folder.id)
                                onShowToast("Removed '${folder.name}' from Home")
                            } else {
                                stateHolder.unlinkFolderFromDrawer(folder.id)
                                onShowToast("Hidden '${folder.name}' from Drawer")
                            }
                        } else {
                            stateHolder.deleteFolderEverywhere(folder.id)
                            onShowToast("Deleted '${folder.name}'")
                        }
                    },
                    onDeleteEverywhereClick = if (!isSmart) {
                        {
                            openFolderTarget = null
                            stateHolder.deleteFolderEverywhere(folder.id)
                            onShowToast("Deleted '${folder.name}'")
                        }
                    } else {
                        null
                    },
                    onResetMostUsedClick = if (isSmart) {
                        {
                            stateHolder.clearAppLaunchCounts()
                            onShowToast("Most-used history cleared")
                        }
                    } else {
                        null
                    }
                )
            }
        }

        // In-window App Long-Press overlay (appears immediately on hold, disappears seamlessly if dragged)
        appMenuTarget?.let { target ->
            val currentFolder = target.folderId?.let { launcherState.folders[it] }
            AppLongPressMenuOverlay(
                app = target.app,
                shortcuts = appMenuShortcuts,
                hasShortcutPermission = hasShortcutPermission,
                isOnHomeContext = target.homeItemId != null,
                inUserFolderName = currentFolder?.name,
                isPointerStillDown = isLongPressHeld,
                folders = launcherState.folders.values.sortedBy { it.name.lowercase() },
                onDismiss = { appMenuTarget = null },
                onLaunchShortcut = { shortcut ->
                    val cachedShortcut = AppRepository.buildPinnedShortcutFromShortcutInfo(context, shortcut.shortcutInfo)
                    stateHolder.recordAppShortcutLaunch(cachedShortcut)
                    openFolderTarget = null
                    isDrawerOpen = false
                    onLaunchShortcut(shortcut)
                },
                onPinShortcutToHome = { shortcut ->
                    val pinned = AppRepository.buildPinnedShortcutFromShortcutInfo(context, shortcut.shortcutInfo)
                    stateHolder.addPinnedShortcutToHome(pinned, currentPageIndex)
                    syncPinnedShortcutsForPkg(pinned.packageName)
                    onShowToast("Pinned '${pinned.label}' to Page ${currentPageIndex + 1}")
                },
                onPinShortcutToDrawer = { shortcut ->
                    val pinned = AppRepository.buildPinnedShortcutFromShortcutInfo(context, shortcut.shortcutInfo)
                    stateHolder.addPinnedShortcutToDrawer(pinned)
                    syncPinnedShortcutsForPkg(pinned.packageName)
                    onShowToast("Added '${pinned.label}' to App Drawer")
                },
                onPinShortcutToFolder = { shortcut, folderId ->
                    val pinned = AppRepository.buildPinnedShortcutFromShortcutInfo(context, shortcut.shortcutInfo)
                    if (stateHolder.addPinnedShortcutToFolder(pinned, folderId)) {
                        syncPinnedShortcutsForPkg(pinned.packageName)
                        val fName = launcherState.folders[folderId]?.name ?: "folder"
                        onShowToast("Added '${pinned.label}' to $fName")
                    }
                },
                onPinOrRemoveHome = {
                    if (target.homeItemId != null) {
                        stateHolder.removeHomeItem(target.homeItemId)
                    } else {
                        val added = stateHolder.addAppToHome(target.app.key, currentPageIndex)
                        onShowToast(
                            if (added) "Pinned '${target.app.label}' to Page ${currentPageIndex + 1}"
                            else "'${target.app.label}' is already on this page"
                        )
                    }
                },
                onRemoveFromCurrentFolder = if (currentFolder != null) {
                    {
                        stateHolder.removeAppFromFolder(currentFolder.id, target.app.key)
                        onShowToast("Removed from ${currentFolder.name}")
                    }
                } else {
                    null
                },
                onAddToFolder = { folderId ->
                    stateHolder.addAppToFolder(folderId, target.app.key)
                    val folderName = launcherState.folders[folderId]?.name ?: "folder"
                    onShowToast("Added to $folderName")
                },
                onAppInfo = { onOpenAppInfo(target.app) },
                onUninstall = { onUninstallApp(target.app) }
            )
        }

        // In-window Folder Long-Press overlay
        folderOptionsTarget?.let { target ->
            val folder = launcherState.resolveFolder(target.folderId, appsByKey.keys)
            if (folder == null) {
                folderOptionsTarget = null
            } else {
                val isSmart = SmartFolders.isSmartFolder(folder.id)
                FolderOptionsOverlay(
                    folder = folder,
                    location = target.location,
                    isLinked = launcherState.isFolderLinked(folder.id),
                    isPointerStillDown = isLongPressHeld,
                    onDismiss = { folderOptionsTarget = null },
                    onOpen = { openFolderTarget = target },
                    onAddWidget = {
                        widgetPickerDestination = WidgetDestination.FolderTarget(folder.id)
                    },
                    onRename = { renameFolderId = folder.id },
                    onManageApps = { manageAppsFolderId = folder.id },
                    onLinkToOther = {
                        if (target.location == FolderLocation.DRAWER) {
                            if (stateHolder.linkFolderToHome(folder.id, currentPageIndex)) {
                                onShowToast("Linked '${folder.name}' to Home Screen")
                            }
                        } else {
                            if (stateHolder.linkFolderToDrawer(folder.id)) {
                                onShowToast("Linked '${folder.name}' to App Drawer")
                            }
                        }
                    },
                    onUnlinkCurrent = {
                        if (target.location == FolderLocation.HOME) {
                            stateHolder.unlinkFolderFromHome(folder.id)
                            onShowToast("Removed from Home")
                        } else {
                            stateHolder.unlinkFolderFromDrawer(folder.id)
                            onShowToast("Hidden from Drawer")
                        }
                    },
                    onDeleteEverywhere = {
                        stateHolder.deleteFolderEverywhere(folder.id)
                        onShowToast("Deleted '${folder.name}'")
                    },
                    onResetMostUsed = if (isSmart) {
                        {
                            stateHolder.clearAppLaunchCounts()
                            onShowToast("Most-used history cleared")
                        }
                    } else {
                        null
                    }
                )
            }
        }

        // In-window Lock Screen Shortcut Long-Press overlay
        lockOptionsItemId?.let { lockId ->
            LockShortcutOptionsOverlay(
                hasAccessibilityEnabled = hasLockAccessibility,
                isPointerStillDown = isLongPressHeld,
                onDismiss = { lockOptionsItemId = null },
                onLockNow = onLockScreen,
                onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                onRemoveFromHome = { stateHolder.removeHomeItem(lockId) }
            )
        }

        // In-window Pinned Shortcut Long-Press overlay (Home, Folder & Drawer shortcuts)
        shortcutMenuTarget?.let { target ->
            val sc = launcherState.pinnedShortcuts[target.shortcutId]
            if (sc == null) {
                shortcutMenuTarget = null
            } else {
                val parentIcon = appsByKey.values.firstOrNull { it.packageName == sc.packageName }?.icon
                PinnedShortcutOptionsOverlay(
                    shortcut = sc,
                    icon = shortcutIcons[sc.id],
                    parentAppIcon = parentIcon,
                    iconShape = launcherState.settings.iconShape,
                    isOnHomeContext = target.homeItemId != null,
                    isInDrawerContext = target.isInDrawer,
                    isAlreadyInDrawer = launcherState.isShortcutInDrawer(sc.id),
                    isMostUsedOnly = target.isMostUsedOnly,
                    isPointerStillDown = isLongPressHeld,
                    folders = launcherState.folders.values.sortedBy { it.name.lowercase() },
                    onDismiss = { shortcutMenuTarget = null },
                    onOpen = {
                        openFolderTarget = null
                        isDrawerOpen = false
                        launchTrackedPinnedShortcut(sc)
                    },
                    onMoveToHome = when {
                        target.folderId != null -> {
                            {
                                if (stateHolder.moveFolderShortcutToHome(target.folderId, sc.id, currentPageIndex)) {
                                    openFolderTarget = null
                                    isDrawerOpen = false
                                    onShowToast("Moved '${sc.label}' to Page ${currentPageIndex + 1}")
                                }
                            }
                        }
                        target.isInDrawer || target.isMostUsedOnly -> {
                            {
                                val added = stateHolder.pinDrawerShortcutToHome(sc.id, currentPageIndex)
                                syncPinnedShortcutsForPkg(sc.packageName)
                                onShowToast(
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
                                syncPinnedShortcutsForPkg(sc.packageName)
                                onShowToast("Added '${sc.label}' to App Drawer")
                            } else {
                                onShowToast("'${sc.label}' is already in App Drawer")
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
                            syncPinnedShortcutsForPkg(sc.packageName)
                            val fName = launcherState.folders[folderId]?.name ?: "folder"
                            onShowToast("Moved '${sc.label}' into $fName")
                        }
                    },
                    onRemove = {
                        val pkg = sc.packageName
                        when {
                            target.homeItemId != null -> {
                                stateHolder.removeHomeItem(target.homeItemId)
                                onShowToast("Removed '${sc.label}' from Home")
                            }
                            target.folderId != null -> {
                                stateHolder.removeShortcutFromFolder(target.folderId, sc.id)
                                onShowToast("Removed '${sc.label}' from folder")
                            }
                            target.isMostUsedOnly -> {
                                stateHolder.removeFromMostUsed(MostUsedKeys.forShortcut(sc.id))
                                onShowToast("Removed '${sc.label}' from Most Used")
                            }
                            target.isInDrawer -> {
                                stateHolder.removeShortcutFromDrawer(sc.id)
                                onShowToast("Removed '${sc.label}' from App Drawer")
                            }
                        }
                        syncPinnedShortcutsForPkg(pkg)
                    }
                )
            }
        }

        // In-window Contact Long-Press overlay (Home, Folder, Drawer, Most Used & Search contacts)
        contactMenuTarget?.let { target ->
            val contact = target.contact
            val usageKey = MostUsedKeys.forContact(contact.lookupKey)
            val isInMostUsed = usageKey in launcherState.appUsageStats
            val photo = cachedContactPhotos[contact.lookupKey]
                ?: contactSearchResults.firstOrNull { it.lookupKey == contact.lookupKey }?.photo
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
                folders = launcherState.folders.values.sortedBy { it.name.lowercase() },
                onDismiss = { contactMenuTarget = null },
                onOpenContact = {
                    openFolderTarget = null
                    isDrawerOpen = false
                    drawerAutoFocusSearch = false
                    drawerSearchQuery = ""
                    openTrackedContact(contact)
                },
                onDial = if (!contact.primaryPhone.isNullOrBlank()) {
                    {
                        openFolderTarget = null
                        isDrawerOpen = false
                        drawerAutoFocusSearch = false
                        drawerSearchQuery = ""
                        dialTrackedContact(contact)
                    }
                } else {
                    null
                },
                onMessage = if (!contact.primaryPhone.isNullOrBlank()) {
                    {
                        openFolderTarget = null
                        isDrawerOpen = false
                        drawerAutoFocusSearch = false
                        drawerSearchQuery = ""
                        messageTrackedContact(contact)
                    }
                } else {
                    null
                },
                onPinOrMoveToHome = if (target.homeItemId == null) {
                    {
                        if (target.folderId != null) {
                            if (stateHolder.moveFolderContactToHome(target.folderId, contact.lookupKey, currentPageIndex)) {
                                openFolderTarget = null
                                isDrawerOpen = false
                                onShowToast("Moved '${contact.displayName}' to Page ${currentPageIndex + 1}")
                            } else {
                                onShowToast("'${contact.displayName}' is already on this page")
                            }
                        } else {
                            val added = stateHolder.addContactToHome(contact, currentPageIndex)
                            onShowToast(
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
                        onShowToast("Added '${contact.displayName}' to App Drawer")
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
                        onShowToast("Added '${contact.displayName}' to $fName")
                    }
                },
                onRemove = if (canRemove) {
                    {
                        when {
                            target.homeItemId != null -> {
                                stateHolder.removeHomeItem(target.homeItemId)
                                onShowToast("Removed '${contact.displayName}' from Home")
                            }
                            target.folderId != null -> {
                                stateHolder.removeContactFromFolder(target.folderId, contact.lookupKey)
                                onShowToast("Removed '${contact.displayName}' from folder")
                            }
                            target.isInDrawer -> {
                                stateHolder.removeContactFromDrawer(contact.lookupKey)
                                onShowToast("Removed '${contact.displayName}' from App Drawer")
                            }
                            isInMostUsed -> {
                                stateHolder.removeFromMostUsed(usageKey)
                                onShowToast("Removed '${contact.displayName}' from Most Used")
                            }
                        }
                    }
                } else {
                    null
                }
            )
        }
    }

    // Pin an app shortcut directly from App Drawer search results
    pendingPinSearchShortcut?.let { item ->
        ConfirmExternalPinDialog(
            isWidget = false,
            title = item.label,
            sourceAppName = item.appName,
            previewIcon = item.icon,
            currentPageIndex = currentPageIndex,
            folders = launcherState.folders.values.sortedBy { it.name.lowercase() },
            onDismiss = { pendingPinSearchShortcut = null },
            onConfirm = { dest ->
                pendingPinSearchShortcut = null
                val pinned = AppRepository.buildPinnedShortcutFromShortcutInfo(context, item.shortcutInfo)
                when (dest) {
                    is PinDestination.HomePageTarget -> {
                        stateHolder.addPinnedShortcutToHome(pinned, dest.pageIndex)
                        onShowToast("Shortcut '${pinned.label}' added to Page ${dest.pageIndex + 1}")
                    }
                    is PinDestination.FolderTarget -> {
                        stateHolder.addPinnedShortcutToFolder(pinned, dest.folderId)
                        val fName = launcherState.folders[dest.folderId]?.name ?: "folder"
                        onShowToast("Shortcut '${pinned.label}' added to $fName")
                    }
                    PinDestination.DrawerTarget -> {
                        stateHolder.addPinnedShortcutToDrawer(pinned)
                        onShowToast("Shortcut '${pinned.label}' added to App Drawer")
                    }
                }
                syncPinnedShortcutsForPkg(pinned.packageName)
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
            onDismiss = onDismissSystemPinRequest,
            onConfirm = { dest -> onAcceptSystemPinRequest(req, dest) }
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
                        onShowToast("Shortcut '${sc.label}' added to Home")
                    }
                    is PinDestination.FolderTarget -> {
                        stateHolder.addPinnedShortcutToFolder(sc, dest.folderId)
                        val fName = launcherState.folders[dest.folderId]?.name ?: "folder"
                        onShowToast("Shortcut '${sc.label}' added to $fName")
                    }
                    PinDestination.DrawerTarget -> {
                        stateHolder.addPinnedShortcutToDrawer(sc)
                        onShowToast("Shortcut '${sc.label}' added to App Drawer")
                    }
                }
            }
        )
    }

    // Long-press empty wallpaper menu
    if (isHomeMenuOpen) {
        HomeBackgroundMenuDialog(
            currentPageIndex = currentPageIndex,
            pageCount = launcherState.pages.size,
            hasMostUsedFolderOnHome = launcherState.isFolderOnHome(SmartFolders.MOST_USED_ID),
            onDismiss = { isHomeMenuOpen = false },
            onAddWidget = { widgetPickerDestination = WidgetDestination.HomePageTarget(currentPageIndex) },
            onAddShortcut = { shortcutPickerDestination = PinDestination.HomePageTarget(currentPageIndex) },
            onAddContact = { contactPickerDestination = PinDestination.HomePageTarget(currentPageIndex) },
            onAddNotificationCard = {
                stateHolder.addNotificationCardToHome(currentPageIndex)
                onShowToast("Notification widget added")
            },
            onAddLockShortcut = {
                stateHolder.addLockShortcutToHome(currentPageIndex)
                onShowToast("Lock Screen shortcut added")
            },
            onAddMostUsedFolder = {
                if (stateHolder.linkFolderToHome(SmartFolders.MOST_USED_ID, currentPageIndex)) {
                    onShowToast("Most Used folder added")
                }
            },
            onAddFolder = { creatingFolderLocation = FolderLocation.HOME },
            onAddPage = {
                val newIdx = stateHolder.addHomePage()
                scope.launch { pagerState.animateScrollToPage(newIdx) }
            },
            onRemoveCurrentPage = {
                val targetPage = currentPageIndex
                if (stateHolder.removeHomePage(targetPage)) {
                    scope.launch {
                        pagerState.scrollToPage((targetPage - 1).coerceAtLeast(0))
                    }
                }
            },
            onChangeWallpaper = onChangeWallpaper,
            onOpenSettings = { isSettingsOpen = true }
        )
    }

    // Launcher Settings dialog
    if (isSettingsOpen) {
        LauncherSettingsDialog(
            settings = launcherState.settings,
            hasNotificationAccess = hasNotificationAccess,
            hasLockAccessibility = hasLockAccessibility,
            hasContactsPermission = hasContactsPermission,
            onDismiss = { isSettingsOpen = false },
            onToggleClockAndDate = { stateHolder.setShowClockAndDate(it) },
            onTogglePageIndicator = { stateHolder.setShowPageIndicator(it) },
            onHomeHorizontalMarginChange = { stateHolder.setHomeHorizontalMarginDp(it) },
            onHomeVerticalMarginChange = { stateHolder.setHomeVerticalMarginDp(it) },
            onIconTilePaddingChange = { stateHolder.setIconTilePaddingDp(it) },
            onResetLayoutSpacing = {
                stateHolder.resetLayoutSpacing()
                onShowToast("Margins & padding reset to defaults")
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
            onClearRecentSearches = {
                stateHolder.clearRecentSearchItems()
                onShowToast("Recent searches cleared")
            },
            onResetMostUsedHistory = {
                stateHolder.clearAppLaunchCounts()
                onShowToast("Most-used history cleared")
            },
            onIconSizePercentChange = { stateHolder.setIconSizePercent(it) },
            onIconShapeChange = { stateHolder.setIconShape(it) },
            onToggleReshapeLegacyIcons = { stateHolder.setReshapeLegacyIcons(it) },
            onToggleRemoveWidgetPadding = { stateHolder.setRemoveWidgetPadding(it) },
            onToggleTransparentStatusBar = { stateHolder.setTransparentStatusBar(it) },
            onToggleTransparentNavigationBar = { stateHolder.setTransparentNavigationBar(it) },
            onThemeModeChange = { stateHolder.setThemeMode(it) },
            onWallpaperThemeVariantChange = { stateHolder.setWallpaperThemeVariant(it) },
            onToggleHideOngoingNotifications = { stateHolder.setHideOngoingNotifications(it) },
            onToggleNotificationDynamicHeight = { stateHolder.setNotificationDynamicHeight(it) },
            onNotificationMaxHeightChange = { stateHolder.setNotificationMaxHeightDp(it) },
            onToggleNotificationSwipeToCancel = { stateHolder.setNotificationSwipeToCancel(it) },
            onToggleNotificationCloseButtonOnLeft = { stateHolder.setNotificationCloseButtonOnLeft(it) },
            onToggleShowWeatherInNotificationCard = { stateHolder.setShowWeatherInNotificationCard(it) },
            onConfigureWeatherClick = { isWeatherConfigOpen = true },
            onToggleShowCalendarInNotificationCard = { stateHolder.setShowCalendarInNotificationCard(it) },
            onCalendarEventCountChange = { stateHolder.setCalendarEventCount(it) },
            onHomeGridSizeChange = { cols, rows -> stateHolder.setHomeGridSize(cols, rows) },
            onDrawerColumnsChange = { cols -> stateHolder.setDrawerColumns(cols) },
            onOpenNotificationAccessSettings = onOpenNotificationAccessSettings,
            onOpenAccessibilitySettings = onOpenAccessibilitySettings,
            onRequestContactsPermission = onRequestContactsPermission,
            onBackupLayout = onBackupLayout,
            onRestoreLayout = onRestoreLayout,
            onOpenDefaultHomeSettings = onOpenDefaultHomeSettings,
            onRestartLauncher = onRestartLauncher
        )
    }

    // Google Weather API key & location dialog
    if (isWeatherConfigOpen) {
        WeatherConfigDialog(
            currentApiKey = launcherState.settings.weatherApiKey,
            currentManualLocation = launcherState.settings.weatherManualLocation,
            currentUseFahrenheit = launcherState.settings.weatherUseFahrenheit,
            hasLocationPermission = hasLocationPermission,
            onDismiss = { isWeatherConfigOpen = false },
            onRequestLocationPermission = onRequestLocationPermission,
            onSave = { key, location, fahrenheit ->
                stateHolder.setWeatherConfig(key, location, fahrenheit)
                weatherRefreshTick++
            }
        )
    }

    // Quick hide clock confirmation
    if (isClockHideConfirmOpen) {
        AlertDialog(
            onDismissRequest = { isClockHideConfirmOpen = false },
            title = { Text("Hide clock & date?") },
            text = { Text("You can re-enable it anytime via Long-press Home > Launcher settings.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        isClockHideConfirmOpen = false
                        stateHolder.setShowClockAndDate(false)
                    }
                ) {
                    Text("Hide")
                }
            },
            dismissButton = {
                TextButton(onClick = { isClockHideConfirmOpen = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Move Home widget into a folder dialog
    movingWidgetToFolderId?.let { widgetItemId ->
        PickFolderForWidgetDialog(
            folders = launcherState.folders.values.sortedBy { it.name.lowercase() },
            onDismiss = { movingWidgetToFolderId = null },
            onSelectFolder = { folder ->
                if (resizingWidgetId == widgetItemId) resizingWidgetId = null
                if (stateHolder.moveHomeWidgetToFolder(widgetItemId, folder.id)) {
                    onShowToast("Moved widget into ${folder.name}")
                }
            }
        )
    }

    // Create new folder dialog
    creatingFolderLocation?.let { location ->
        CreateOrEditFolderAppsDialog(
            title = if (location == FolderLocation.DRAWER) "New Drawer Folder" else "New Home Folder",
            initialName = "",
            allApps = allApps,
            initialSelectedKeys = emptySet(),
            confirmLabel = "Create",
            onDismiss = { creatingFolderLocation = null },
            onConfirm = { name, selectedKeys ->
                if (location == FolderLocation.DRAWER) {
                    stateHolder.createDrawerFolder(name, selectedKeys)
                } else {
                    stateHolder.createHomeFolder(name, selectedKeys, currentPageIndex)
                }
                creatingFolderLocation = null
            }
        )
    }

    // Manage apps in folder
    manageAppsFolderId?.let { folderId ->
        val folder = launcherState.folders[folderId]
        if (folder == null) {
            manageAppsFolderId = null
        } else {
            CreateOrEditFolderAppsDialog(
                title = "Apps in ${folder.name}",
                initialName = null,
                allApps = allApps,
                initialSelectedKeys = folder.appKeys.toSet(),
                confirmLabel = "Save",
                onDismiss = { manageAppsFolderId = null },
                onConfirm = { _, selectedKeys ->
                    stateHolder.updateFolderApps(folderId, selectedKeys)
                    manageAppsFolderId = null
                }
            )
        }
    }

    // Rename folder
    renameFolderId?.let { folderId ->
        val folder = launcherState.folders[folderId]
        if (folder == null) {
            renameFolderId = null
        } else {
            RenameFolderDialog(
                currentName = folder.name,
                onDismiss = { renameFolderId = null },
                onConfirm = { newName ->
                    stateHolder.renameFolder(folderId, newName)
                    renameFolderId = null
                }
            )
        }
    }

    // Widget picker dialog (Home page OR inside a Folder)
    widgetPickerDestination?.let { dest ->
        val pickerTitle = when (dest) {
            is WidgetDestination.HomePageTarget -> "Add Widget to Page ${dest.pageIndex + 1}"
            is WidgetDestination.FolderTarget -> {
                val fName = launcherState.folders[dest.folderId]?.name ?: "Folder"
                "Add Widget to $fName"
            }
            is WidgetDestination.RebindHomeWidget -> "Restore Widget"
            is WidgetDestination.RebindFolderWidget -> "Restore Folder Widget"
        }
        WidgetPickerDialog(
            title = pickerTitle,
            widgets = availableWidgets,
            isLoading = isLoadingWidgets,
            onDismiss = { widgetPickerDestination = null },
            onSelectWidget = { item ->
                widgetPickerDestination = null
                onRequestAddWidget(item, dest)
            }
        )
    }

    // Shortcut picker dialog (Home page, Folder, or App Drawer)
    shortcutPickerDestination?.let { dest ->
        val pickerTitle = when (dest) {
            is PinDestination.HomePageTarget -> "Add Shortcut to Page ${dest.pageIndex + 1}"
            is PinDestination.FolderTarget -> {
                val fName = launcherState.folders[dest.folderId]?.name ?: "Folder"
                "Add Shortcut to $fName"
            }
            PinDestination.DrawerTarget -> "Add Shortcut to App Drawer"
        }
        ShortcutPickerDialog(
            title = pickerTitle,
            appShortcuts = availableAppShortcuts,
            createActivities = availableCreateShortcuts,
            hasShortcutPermission = shortcutPickerHasHostPerm,
            isLoading = isLoadingShortcuts,
            onDismiss = { shortcutPickerDestination = null },
            onSelectAppShortcut = { item ->
                shortcutPickerDestination = null
                val pinned = AppRepository.buildPinnedShortcutFromShortcutInfo(context, item.shortcutInfo)
                when (dest) {
                    is PinDestination.HomePageTarget -> {
                        stateHolder.addPinnedShortcutToHome(pinned, dest.pageIndex)
                        onShowToast("Shortcut '${pinned.label}' added to Page ${dest.pageIndex + 1}")
                    }
                    is PinDestination.FolderTarget -> {
                        stateHolder.addPinnedShortcutToFolder(pinned, dest.folderId)
                        val fName = launcherState.folders[dest.folderId]?.name ?: "folder"
                        onShowToast("Shortcut '${pinned.label}' added to $fName")
                    }
                    PinDestination.DrawerTarget -> {
                        stateHolder.addPinnedShortcutToDrawer(pinned)
                        onShowToast("Shortcut '${pinned.label}' added to App Drawer")
                    }
                }
                syncPinnedShortcutsForPkg(pinned.packageName)
            },
            onSelectCreateActivity = { item ->
                shortcutPickerDestination = null
                onRequestCreateShortcutActivity(item, dest)
            }
        )
    }

    // Contact picker dialog (Home page, Folder, or App Drawer) with Create New Contact option
    contactPickerDestination?.let { dest ->
        val pickerTitle = when (dest) {
            is PinDestination.HomePageTarget -> "Add Contact to Page ${dest.pageIndex + 1}"
            is PinDestination.FolderTarget -> {
                val fName = launcherState.folders[dest.folderId]?.name ?: "Folder"
                "Add Contact to $fName"
            }
            PinDestination.DrawerTarget -> "Add Contact to App Drawer"
        }
        ContactPickerDialog(
            title = pickerTitle,
            contacts = availableContacts,
            hasContactsPermission = hasContactsPermission,
            isLoading = isLoadingContacts,
            iconShape = launcherState.settings.iconShape,
            onDismiss = { contactPickerDestination = null },
            onRequestPermission = onRequestContactsPermission,
            onCreateNewContact = {
                contactPickerDestination = null
                onRequestCreateContact(dest)
            },
            onSelectContact = { contact ->
                contactPickerDestination = null
                val cached = contact.toCachedContact()
                when (dest) {
                    is PinDestination.HomePageTarget -> {
                        val added = stateHolder.addContactToHome(cached, dest.pageIndex)
                        onShowToast(
                            if (added) "Contact '${cached.displayName}' added to Page ${dest.pageIndex + 1}"
                            else "'${cached.displayName}' is already on this page"
                        )
                    }
                    is PinDestination.FolderTarget -> {
                        stateHolder.addContactToFolder(cached, dest.folderId)
                        val fName = launcherState.folders[dest.folderId]?.name ?: "folder"
                        onShowToast("Contact '${cached.displayName}' added to $fName")
                    }
                    PinDestination.DrawerTarget -> {
                        val added = stateHolder.addContactToDrawer(cached)
                        onShowToast(
                            if (added) "Contact '${cached.displayName}' added to App Drawer"
                            else "'${cached.displayName}' is already in App Drawer"
                        )
                    }
                }
            }
        )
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
    gridBounds: Rect?,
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
        is DragPayload.HomeLockShortcut -> p.itemId
        is DragPayload.HomePinnedShortcut -> p.itemId
        is DragPayload.HomeContact -> p.itemId
        else -> null
    }

    // 3. Hit-test existing Home apps/folders for merging, swapping, or dropping into folders
    if (p !is DragPayload.DrawerFolder && p !is DragPayload.HomeNotificationCard) {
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
                    is HomeItem.LockScreenShortcut,
                    is HomeItem.PinnedShortcutRef,
                    is HomeItem.ContactRef -> Unit
                }
            }
        }
    }

    // 4. Snap to configurable sub-grid (0.5-cell) or full-cell slot for ghost placement preview
    if (gridBounds != null && gridBounds.width > 0f && gridBounds.height > 0f && gridBounds.contains(pos)) {
        val subCols = state.subColumns
        val subRows = state.subRows
        val iconSpan = HomeGridConfig.SUBGRID_SCALE
        val (colSpan, rowSpan) = when (val p = drag.payload) {
            is DragPayload.HomeWidget -> p.colSpan to p.rowSpan
            is DragPayload.HomeNotificationCard -> p.colSpan to p.rowSpan
            else -> iconSpan to iconSpan
        }
        val subCellW = gridBounds.width / subCols
        val subCellH = gridBounds.height / subRows
        val rawSubCol = floor((pos.x - gridBounds.left) / subCellW).toInt()
        val rawSubRow = floor((pos.y - gridBounds.top) / subCellH).toInt()

        val useSubSnap = state.settings.subGridPositioning ||
            drag.payload is DragPayload.HomeWidget ||
            drag.payload is DragPayload.HomeNotificationCard

        val centeredCol = rawSubCol - (colSpan / 2)
        val centeredRow = rawSubRow - (rowSpan / 2)
        val snappedCol = if (useSubSnap) centeredCol else (centeredCol / iconSpan) * iconSpan
        val snappedRow = if (useSubSnap) centeredRow else (centeredRow / iconSpan) * iconSpan

        val targetCol = snappedCol.coerceIn(0, (subCols - colSpan).coerceAtLeast(0))
        val targetRow = snappedRow.coerceIn(0, (subRows - rowSpan).coerceAtLeast(0))
        val slotRect = GridRect(targetCol, targetRow, colSpan, rowSpan)
        val canPlace = stateHolder.canPlaceOnPage(currentPageIndex, slotRect, ignoreItemId = excludedItemId)
        return HoverTarget.HomeGridSlot(slotRect, canPlace)
    }

    return null
}
