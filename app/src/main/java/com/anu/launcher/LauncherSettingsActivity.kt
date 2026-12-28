package com.anu.launcher
import com.anu.launcher.ui.components.BackupExportConfirmDialog

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.ContactsRepository
import com.anu.launcher.data.LauncherLogger
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.NotificationHistoryStore
import com.anu.launcher.data.WeatherRepository
import com.anu.launcher.data.addOrUpdateNotificationRule
import com.anu.launcher.data.assignPinnedShortcutToGesture
import com.anu.launcher.data.deleteNotificationRule
import com.anu.launcher.data.hydrateShortcutIconAsync
import com.anu.launcher.data.setAppLocked
import com.anu.launcher.data.setDirectCallContacts
import com.anu.launcher.data.setPinnedDrawerItemOrder
import com.anu.launcher.data.setWeatherConfig
import com.anu.launcher.data.toggleNotificationRuleEnabled
import com.anu.launcher.data.togglePinAppInDrawer
import com.anu.launcher.data.togglePinContactInDrawer
import com.anu.launcher.data.togglePinShortcutInDrawer
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.CreateShortcutActivityItem
import com.anu.launcher.model.DrawerPinnedItemKeys
import com.anu.launcher.model.HomeGestureSlot
import com.anu.launcher.service.AppLockSessionStore
import com.anu.launcher.service.LauncherAccessibilityService
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.ui.components.LauncherCommand
import com.anu.launcher.ui.components.LauncherLogViewerDialog
import com.anu.launcher.ui.components.LauncherSettingsScreen
import com.anu.launcher.ui.components.LauncherSettingsSection
import com.anu.launcher.ui.components.LauncherSettingsUiCallbacks
import com.anu.launcher.ui.components.LocalLauncherDispatch
import com.anu.launcher.ui.components.LocalLauncherFolders
import com.anu.launcher.ui.components.LocalLockedAppKeys
import com.anu.launcher.ui.components.ManageLockedAppsDialog
import com.anu.launcher.ui.components.NotificationHistoryDialog
import com.anu.launcher.ui.components.NotificationRuleEditorSheetDialog
import com.anu.launcher.ui.components.NotificationRulesSheetDialog
import com.anu.launcher.ui.components.NotificationsWidgetSettingsDialog
import com.anu.launcher.ui.components.ReorderPinnedDrawerItemsDialog
import com.anu.launcher.ui.components.RuleEditorSheetSeed
import com.anu.launcher.ui.components.ShortcutPickerDialog
import com.anu.launcher.ui.components.ThemeEditorScreen
import com.anu.launcher.ui.components.WeatherCalendarWidgetSettingsDialog
import com.anu.launcher.ui.components.DrawerBarEditorDialog
import com.anu.launcher.ui.components.WeatherConfigDialog
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherTransitions
import com.anu.launcher.ui.theme.MinimalLauncherTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.time.LocalDateTime

class LauncherSettingsActivity : ComponentActivity() {

    private lateinit var stateHolder: LauncherStateHolder
    private lateinit var appWidgetManager: AppWidgetManager
    private val activityIoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var themeConfigTick by mutableIntStateOf(0)
    private var permissionTick by mutableIntStateOf(0)
    private var resumeTick by mutableIntStateOf(0)
    private var activeInitialSection by mutableStateOf<LauncherSettingsSection?>(null)
    private var activeOpenThemeEditor by mutableStateOf(false)
    private var intentDispatchTick by mutableIntStateOf(0)
    private var lastNightMode: Int = Configuration.UI_MODE_NIGHT_UNDEFINED
    private var pendingBackupIncludeApiKeys: Boolean = false
    private var pendingLogExportErrorsOnly: Boolean = false
    private var pendingGestureShortcutSlot: HomeGestureSlot? = null
    private var pendingGestureShortcutPkg: String = ""

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionTick++
        if (!granted) showToast("Location permission denied")
    }

    private val contactsPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionTick++
        if (!granted) showToast("Contacts permission denied")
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
        if (!granted) showToast("Storage permission needed to blur system wallpaper")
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

    private val backupDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> handleBackupExport(uri) }

    private val restoreDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> handleBackupImport(uri) }

    private val exportLogsDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri -> handleLogExport(uri) }

    private val createShortcutLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val slot = pendingGestureShortcutSlot
        val pkg = pendingGestureShortcutPkg
        pendingGestureShortcutSlot = null
        pendingGestureShortcutPkg = ""
        val resultData = result.data
        if (slot != null && result.resultCode == Activity.RESULT_OK && resultData != null) {
            val pinned = AppRepository.buildPinnedShortcutFromCreateResult(
                context = this,
                resultData = resultData,
                fallbackPackage = pkg
            )
            if (pinned != null) {
                stateHolder.assignPinnedShortcutToGesture(slot, pinned)
                showToast("Shortcut '${pinned.label}' set for ${slot.label}")
            } else {
                showToast("No shortcut returned")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LauncherLogger.init(this)
        lastNightMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        enableEdgeToEdge()

        val (holder, _, manager) = LauncherAppSession.getOrCreate(this)
        stateHolder = holder
        appWidgetManager = manager

        applyNavigationIntent(intent)

        setContent {
            if (!stateHolder.isStateLoaded) {
                Box(modifier = Modifier.fillMaxSize())
                return@setContent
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
                solidWindowBackground = true,
                themeRefreshTick = themeConfigTick + permissionTick,
                resumeTick = resumeTick
            ) {
                val palette = LocalLauncherPalette.current
                LaunchedEffect(palette.isDark) {
                    applySolidSystemBars(lightIcons = !palette.isDark)
                }
                SettingsActivityRoot(
                    initialSection = activeInitialSection,
                    openThemeEditorInitially = activeOpenThemeEditor,
                    navigationTick = intentDispatchTick
                )
            }
        }
    }

    private fun applyNavigationIntent(intent: Intent?) {
        activeInitialSection = intent?.getStringExtra(EXTRA_INITIAL_SECTION)
            ?.let { key -> LauncherSettingsSection.entries.firstOrNull { it.name == key } }
        activeOpenThemeEditor = intent?.getBooleanExtra(EXTRA_OPEN_THEME_EDITOR, false) == true
        intentDispatchTick++
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyNavigationIntent(intent)
    }

    @Composable
    private fun SettingsActivityRoot(
        initialSection: LauncherSettingsSection?,
        openThemeEditorInitially: Boolean,
        navigationTick: Int
    ) {
        val launcherState = stateHolder.state
        val iconStyle = stateHolder.iconStyleSlice
        var showThemeEditor by rememberSaveable { mutableStateOf(openThemeEditorInitially) }
        var showBackupExportConfirm by remember { mutableStateOf(false) }
        var showManageLockedApps by remember { mutableStateOf(false) }
        var showLogViewer by remember { mutableStateOf(false) }
        var showNotificationRules by remember { mutableStateOf(false) }
        var ruleEditorSeed by remember { mutableStateOf<RuleEditorSheetSeed?>(null) }
        var showNotificationHistory by remember { mutableStateOf(false) }
        var showNotificationsSectionSettings by remember { mutableStateOf(false) }
        var showWeatherCalendarSectionSettings by remember { mutableStateOf(false) }
        var showWeatherConfig by remember { mutableStateOf(false) }
        var showDrawerBarEditor by remember { mutableStateOf(false) }
        var showReorderFavourites by remember { mutableStateOf(false) }
        var gestureShortcutPickerSlot by remember { mutableStateOf<HomeGestureSlot?>(null) }
        LaunchedEffect(navigationTick) {
            if (navigationTick > 1) {
                showThemeEditor = openThemeEditorInitially
                showBackupExportConfirm = false
                showManageLockedApps = false
                showLogViewer = false
                showNotificationRules = false
                ruleEditorSeed = null
                showNotificationHistory = false
                showNotificationsSectionSettings = false
                showWeatherCalendarSectionSettings = false
                showWeatherConfig = false
                showDrawerBarEditor = false
                showReorderFavourites = false
                gestureShortcutPickerSlot = null
            }
        }

        var allApps by remember { mutableStateOf(LauncherAppSession.cachedInstalledApps) }
        var shortcutIcons by remember { mutableStateOf<Map<String, ImageBitmap?>>(emptyMap()) }
        var cachedContactPhotos by remember { mutableStateOf<Map<String, ImageBitmap?>>(emptyMap()) }
        var availableAppShortcuts by remember { mutableStateOf<List<AvailableAppShortcutItem>>(emptyList()) }
        var availableCreateShortcuts by remember { mutableStateOf<List<CreateShortcutActivityItem>>(emptyList()) }
        var isLoadingShortcuts by remember { mutableStateOf(false) }

        val lastLoadedIconStyleRef = remember { arrayOfNulls<com.anu.launcher.data.IconStyleSlice>(1) }
        LaunchedEffect(showThemeEditor, iconStyle, resumeTick) {
            if (showThemeEditor) return@LaunchedEffect
            val cached = LauncherAppSession.cachedInstalledApps
            val styleChanged = lastLoadedIconStyleRef[0] != null && lastLoadedIconStyleRef[0] != iconStyle
            if (!styleChanged && cached.isNotEmpty() && allApps.isEmpty()) {
                allApps = cached
                lastLoadedIconStyleRef[0] = iconStyle
            } else if (styleChanged || allApps.isEmpty()) {
                val loaded = AppRepository.loadLaunchableApps(
                    context = applicationContext,
                    iconShape = iconStyle.iconShape,
                    reshapeLegacyIcons = iconStyle.reshapeLegacyIcons,
                    normalizeIconSizes = iconStyle.normalizeIconSizes
                )
                allApps = loaded
                lastLoadedIconStyleRef[0] = iconStyle
                LauncherAppSession.cachedInstalledApps = loaded
            }
        }
        LaunchedEffect(showThemeEditor, showReorderFavourites, launcherState.pinnedShortcuts, iconStyle) {
            if (showThemeEditor && !showReorderFavourites) return@LaunchedEffect
            shortcutIcons = if (launcherState.pinnedShortcuts.isNotEmpty()) {
                AppRepository.loadPinnedShortcutIcons(
                    context = applicationContext,
                    shortcuts = launcherState.pinnedShortcuts,
                    iconShape = iconStyle.iconShape,
                    reshapeLegacyIcons = iconStyle.reshapeLegacyIcons,
                    normalizeIconSizes = iconStyle.normalizeIconSizes
                )
            } else {
                emptyMap()
            }
        }
        LaunchedEffect(showReorderFavourites, launcherState.cachedContacts, iconStyle.iconShape, permissionTick) {
            cachedContactPhotos = if (
                showReorderFavourites &&
                launcherState.cachedContacts.isNotEmpty() &&
                ContactsRepository.hasContactsPermission(applicationContext)
            ) {
                ContactsRepository.loadContactPhotos(
                    context = applicationContext,
                    contacts = launcherState.cachedContacts,
                    iconShape = iconStyle.iconShape
                )
            } else {
                emptyMap()
            }
        }
        LaunchedEffect(gestureShortcutPickerSlot, iconStyle) {
            if (gestureShortcutPickerSlot != null) {
                isLoadingShortcuts = true
                try {
                    val (appShortcuts, createShortcuts) = coroutineScope {
                        val scDeferred = async {
                            AppRepository.loadAllAvailableAppShortcuts(
                                context = applicationContext,
                                iconShape = iconStyle.iconShape,
                                reshapeLegacyIcons = iconStyle.reshapeLegacyIcons,
                                normalizeIconSizes = iconStyle.normalizeIconSizes
                            )
                        }
                        val createDeferred = async {
                            AppRepository.loadCreateShortcutActivities(
                                context = applicationContext,
                                iconShape = iconStyle.iconShape,
                                reshapeLegacyIcons = iconStyle.reshapeLegacyIcons,
                                normalizeIconSizes = iconStyle.normalizeIconSizes
                            )
                        }
                        scDeferred.await() to createDeferred.await()
                    }
                    availableAppShortcuts = appShortcuts
                    availableCreateShortcuts = createShortcuts
                } finally {
                    isLoadingShortcuts = false
                }
            } else {
                isLoadingShortcuts = false
                if (availableAppShortcuts.isNotEmpty()) availableAppShortcuts = emptyList()
                if (availableCreateShortcuts.isNotEmpty()) availableCreateShortcuts = emptyList()
            }
        }

        val appIconByPackage = remember(allApps) { AppRepository.buildAppIconByPackageMap(allApps) }
        val appsByKey = remember(allApps) { allApps.associateBy { it.key } }
        val isNotifServiceConnected by NotificationHub.isConnected.collectAsStateWithLifecycle()
        val hasNotificationAccess = remember(resumeTick, permissionTick, isNotifServiceConnected) {
            isNotifServiceConnected || NotificationHub.hasNotificationAccess(this@LauncherSettingsActivity)
        }
        val hasLockAccessibility by LauncherAccessibilityService.isConnected.collectAsStateWithLifecycle()
        val hasContactsPermission = remember(resumeTick, permissionTick) {
            ContactsRepository.hasContactsPermission(this@LauncherSettingsActivity)
        }
        val hasCallPhonePermission = remember(resumeTick, permissionTick) {
            ContactsRepository.hasCallPhonePermission(this@LauncherSettingsActivity)
        }
        val hasLocationPermission = remember(resumeTick, permissionTick) {
            WeatherRepository.hasLocationPermission(this@LauncherSettingsActivity)
        }

        val settingsDispatch = remember {
            { cmd: LauncherCommand ->
                when (cmd) {
                    LauncherCommand.OpenThemeEditor -> showThemeEditor = true
                    LauncherCommand.OpenReorderFavourites -> showReorderFavourites = true
                    LauncherCommand.OpenNotificationsSectionSettings -> showNotificationsSectionSettings = true
                    LauncherCommand.OpenNotificationRules -> showNotificationRules = true
                    LauncherCommand.OpenNotificationHistory -> showNotificationHistory = true
                    LauncherCommand.OpenWeatherCalendarSectionSettings -> showWeatherCalendarSectionSettings = true
                    LauncherCommand.ConfigureWeather -> showWeatherConfig = true
                    LauncherCommand.OpenDrawerBarEditor -> showDrawerBarEditor = true
                    LauncherCommand.OpenManageLockedApps -> showManageLockedApps = true
                    LauncherCommand.OpenLogViewer -> showLogViewer = true
                    LauncherCommand.RequestNotificationAccess ->
                        LauncherSystemIntentHelper.openNotificationAccessSettings(this@LauncherSettingsActivity, ::showToast)
                    LauncherCommand.RequestBackupLayout -> {
                        if (stateHolder.state.settings.hasAnyWeatherApiKey) {
                            showBackupExportConfirm = true
                        } else {
                            startBackupExport(includeApiKeys = false)
                        }
                    }
                    LauncherCommand.RequestRestoreLayout -> startBackupImport()
                    else -> Unit
                }
            }
        }

        val uiCallbacks = remember {
            LauncherSettingsUiCallbacks(
                onPickGestureShortcut = { slot -> gestureShortcutPickerSlot = slot },
                onOpenAccessibilitySettings = {
                    LauncherSystemIntentHelper.openAccessibilitySettings(this@LauncherSettingsActivity, ::showToast)
                },
                onRequestWallpaperBlurPermission = ::requestWallpaperBlurPermission,
                onRequestContactsPermission = {
                    contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                },
                onRequestCallPhonePermission = {
                    callPhonePermissionLauncher.launch(Manifest.permission.CALL_PHONE)
                },
                onAuthenticateUser = { title, subtitle, ok ->
                    deviceAuthHelper.authenticate(title, subtitle, ok)
                },
                onExportDebugLogs = ::startDebugLogExport,
                onExportErrorLogs = ::startErrorLogExport,
                onClearCrashLog = ::clearSavedLogs,
                onOpenDefaultHomeSettings = {
                    LauncherSystemIntentHelper.openDefaultHomeSettings(this@LauncherSettingsActivity)
                },
                onRestartLauncher = {
                    LauncherAppSession.requestLauncherRestart()
                    showToast("Restarting launcher…")
                    finish()
                },
                onShowToast = ::showToast
            )
        }

        BackHandler(enabled = showThemeEditor && !openThemeEditorInitially) {
            showThemeEditor = false
        }

        val transitions = LocalLauncherTransitions.current
        CompositionLocalProvider(
            LocalLauncherDispatch provides settingsDispatch,
            LocalLauncherFolders provides launcherState.folders,
            LocalLockedAppKeys provides stateHolder.appLockSlice.lockedAppKeys
        ) {
            Crossfade(
                targetState = showThemeEditor,
                animationSpec = transitions.effectsSpec(0.85f),
                label = "settings_theme_editor_nav"
            ) { inEditor ->
                if (inEditor) {
                    ThemeEditorScreen(
                        stateHolder = stateHolder,
                        onBack = {
                            if (openThemeEditorInitially) finish() else showThemeEditor = false
                        },
                        onShowToast = ::showToast
                    )
                } else {
                    LauncherSettingsScreen(
                        stateHolder = stateHolder,
                        initialExpandedSection = initialSection,
                        navigationTick = navigationTick,
                        hasNotificationAccess = hasNotificationAccess,
                        hasLockAccessibility = hasLockAccessibility,
                        hasContactsPermission = hasContactsPermission,
                        hasCallPhonePermission = hasCallPhonePermission,
                        uiCallbacks = uiCallbacks,
                        allApps = allApps,
                        appIconByPackage = appIconByPackage,
                        shortcutIcons = shortcutIcons,
                        onOpenThemeEditor = { showThemeEditor = true },
                        onClose = { finish() }
                    )
                }
            }

            // Sub-dialogs hosted cleanly inside LauncherSettingsActivity
            if (showManageLockedApps) {
                ManageLockedAppsDialog(
                    allApps = allApps,
                    lockedAppKeys = stateHolder.appLockSlice.lockedAppKeys,
                    iconShape = iconStyle.iconShape,
                    onToggleAppLocked = { app, nextLocked ->
                        if (nextLocked) {
                            if (!AppLockSessionStore.isDeviceSecure(this@LauncherSettingsActivity)) {
                                showToast("Set up a device screen lock in Android Settings first")
                            } else {
                                stateHolder.setAppLocked(app.key, true)
                            }
                        } else {
                            deviceAuthHelper.authenticate(
                                "Unlock ${app.label}",
                                "Verify identity to remove app lock"
                            ) {
                                stateHolder.setAppLocked(app.key, false)
                            }
                        }
                    },
                    onLockAllSessionsNow = {
                        AppLockSessionStore.lockAllNow()
                        showToast("All locked apps & hidden vault re-locked")
                    },
                    onDismiss = { showManageLockedApps = false }
                )
            }

            if (showLogViewer) {
                LauncherLogViewerDialog(
                    verboseLoggingEnabled = launcherState.settings.enableDebugLogging,
                    onExportDebugLogs = ::startDebugLogExport,
                    onShowToast = ::showToast,
                    onDismiss = { showLogViewer = false }
                )
            }

            if (showNotificationsSectionSettings) {
                NotificationsWidgetSettingsDialog(
                    stateHolder = stateHolder,
                    allApps = allApps,
                    onDismiss = { showNotificationsSectionSettings = false },
                    onOpenNotificationHistory = { showNotificationHistory = true },
                    onOpenNotificationRules = { showNotificationRules = true }
                )
            }

            if (showWeatherCalendarSectionSettings) {
                WeatherCalendarWidgetSettingsDialog(
                    stateHolder = stateHolder,
                    onDismiss = { showWeatherCalendarSectionSettings = false },
                    onConfigureWeatherClick = { showWeatherConfig = true }
                )
            }

            if (showWeatherConfig) {
                WeatherConfigDialog(
                    currentProvider = launcherState.settings.weatherProvider,
                    currentApiKey = launcherState.settings.weatherApiKey,
                    currentOpenWeatherApiKey = launcherState.settings.openWeatherApiKey,
                    currentManualLocation = launcherState.settings.weatherManualLocation,
                    currentUseFahrenheit = launcherState.settings.weatherUseFahrenheit,
                    currentUpdateIntervalMinutes = launcherState.settings.weatherUpdateIntervalMinutes,
                    currentShowFeelsLike = launcherState.settings.weatherShowFeelsLike,
                    currentShowHighLow = launcherState.settings.weatherShowHighLow,
                    currentShowHumidity = launcherState.settings.weatherShowHumidity,
                    currentShowPrecipitation = launcherState.settings.weatherShowPrecipitation,
                    currentShowWind = launcherState.settings.weatherShowWind,
                    currentShowSunrise = launcherState.settings.weatherShowSunrise,
                    currentShowSunset = launcherState.settings.weatherShowSunset,
                    currentIconStyle = launcherState.settings.weatherIconStyle,
                    currentTapAction = launcherState.settings.weatherTapAction,
                    currentTapAppKey = launcherState.settings.weatherTapAppKey,
                    allApps = allApps,
                    hasLocationPermission = hasLocationPermission,
                    onDismiss = { showWeatherConfig = false },
                    onRequestLocationPermission = {
                        locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    },
                    onSave = { provider, googleKey, owmKey, location, fahrenheit, intervalMinutes, showFeelsLike, showHighLow, showHumidity, showPrecipitation, showWind, showSunrise, showSunset, iconStyle, tapAction, tapAppKey ->
                        stateHolder.setWeatherConfig(
                            provider = provider,
                            apiKey = googleKey,
                            openWeatherApiKey = owmKey,
                            manualLocation = location,
                            useFahrenheit = fahrenheit,
                            updateIntervalMinutes = intervalMinutes,
                            showFeelsLike = showFeelsLike,
                            showHighLow = showHighLow,
                            showHumidity = showHumidity,
                            showPrecipitation = showPrecipitation,
                            showWind = showWind,
                            showSunrise = showSunrise,
                            showSunset = showSunset,
                            iconStyle = iconStyle,
                            tapAction = tapAction,
                            tapAppKey = tapAppKey
                        )
                        showToast("Weather settings saved")
                    }
                )
            }

            if (showDrawerBarEditor) {
                DrawerBarEditorDialog(
                    stateHolder = stateHolder,
                    hasLockAccessibility = hasLockAccessibility,
                    onOpenAccessibilitySettings = {
                        LauncherSystemIntentHelper.openAccessibilitySettings(this@LauncherSettingsActivity, ::showToast)
                    },
                    onShowToast = ::showToast,
                    onDismiss = { showDrawerBarEditor = false }
                )
            }

            if (showNotificationRules) {
                NotificationRulesSheetDialog(
                    rules = launcherState.notificationRules,
                    onDismiss = { showNotificationRules = false },
                    onCreateRule = { ruleEditorSeed = RuleEditorSheetSeed() },
                    onEditRule = { rule -> ruleEditorSeed = RuleEditorSheetSeed(existingRule = rule) },
                    onToggleRule = { id, enabled -> stateHolder.toggleNotificationRuleEnabled(id, enabled) },
                    onDeleteRule = { id ->
                        stateHolder.deleteNotificationRule(id)
                        showToast("Rule deleted")
                    }
                )
            }

            ruleEditorSeed?.let { seed ->
                val rawActiveNotifs by NotificationHub.notifications.collectAsStateWithLifecycle()
                val appLockSessionTick by AppLockSessionStore.sessionVersion.collectAsStateWithLifecycle()
                val liveRuleTestNotifs = remember(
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
                            if (launcherState.shouldRedactPackageNotification(item.packageName)) {
                                item.copy(
                                    title = item.appName.ifBlank { "Locked app" },
                                    text = "Content hidden — unlock app to view",
                                    messages = emptyList(),
                                    actions = emptyList()
                                )
                            } else {
                                item
                            }
                        }
                    }
                }
                NotificationRuleEditorSheetDialog(
                    seed = seed,
                    allApps = allApps,
                    activeNotifications = liveRuleTestNotifs,
                    onDismiss = { ruleEditorSeed = null },
                    onSave = { savedRule ->
                        stateHolder.addOrUpdateNotificationRule(savedRule)
                        ruleEditorSeed = null
                        showToast("Saved rule '${savedRule.name}'")
                    }
                )
            }

            if (showNotificationHistory) {
                LaunchedEffect(Unit) {
                    NotificationHistoryStore.ensureLoadedAsync(applicationContext)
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
                            if (launcherState.shouldRedactPackageNotification(entry.packageName)) {
                                entry.copy(
                                    title = entry.appName.ifBlank { "Locked app" },
                                    text = "Content hidden — unlock app to view",
                                    matchedRuleName = null,
                                    matchedRuleActions = null
                                )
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
                    onDismiss = { showNotificationHistory = false },
                    onOpenAppPackage = { pkg ->
                        val launchDirect = {
                            val launch = packageManager.getLaunchIntentForPackage(pkg)
                            if (launch != null) runQuietly { startActivity(launch) } else showToast("App not installed")
                        }
                        val live = stateHolder.state
                        val lockedKey = live.lockedAppKeys.firstOrNull { it.startsWith("$pkg/") }
                        val timeoutSec = live.settings.appLockTimeoutSeconds
                        if (lockedKey != null && !AppLockSessionStore.isPackageUnlocked(pkg, timeoutSec)) {
                            val appLabel = allApps.firstOrNull { it.packageName == pkg }?.label ?: pkg
                            deviceAuthHelper.authenticate(
                                title = "Unlock $appLabel",
                                subtitle = "Verify identity to open $appLabel"
                            ) {
                                AppLockSessionStore.markAppUnlocked(
                                    appKey = lockedKey,
                                    packageName = pkg,
                                    timeoutSeconds = stateHolder.state.settings.appLockTimeoutSeconds
                                )
                                launchDirect()
                            }
                        } else {
                            launchDirect()
                        }
                    },
                    onCreateRuleFromEntry = { entry ->
                        showNotificationHistory = false
                        ruleEditorSeed = RuleEditorSheetSeed(fromHistoryEntry = entry)
                    },
                    onDeleteEntry = { id -> NotificationHistoryStore.deleteEntry(applicationContext, id) },
                    onClearAll = {
                        NotificationHistoryStore.clearAll(applicationContext)
                        showToast("Notification history cleared")
                    },
                    onCopiedToast = ::showToast
                )
            }

            if (showReorderFavourites) {
                ReorderPinnedDrawerItemsDialog(
                    orderedTokens = launcherState.orderedPinnedDrawerItemTokens(),
                    appsByKey = appsByKey,
                    appIconByPackage = appIconByPackage,
                    pinnedShortcuts = launcherState.pinnedShortcuts,
                    shortcutIcons = shortcutIcons,
                    cachedContacts = launcherState.cachedContacts,
                    cachedContactPhotos = cachedContactPhotos,
                    iconShape = iconStyle.iconShape,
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
                    onDismiss = { showReorderFavourites = false }
                )
            }

            gestureShortcutPickerSlot?.let { slot ->
                ShortcutPickerDialog(
                    title = "Shortcut for ${slot.label}",
                    appShortcuts = availableAppShortcuts,
                    createActivities = availableCreateShortcuts,
                    appIconsByPackage = appIconByPackage,
                    hasShortcutPermission = remember(resumeTick, permissionTick) { AppRepository.hasShortcutPermission(this@LauncherSettingsActivity) },
                    isLoading = isLoadingShortcuts,
                    onDismiss = { gestureShortcutPickerSlot = null },
                    onSelectAppShortcut = { item ->
                        gestureShortcutPickerSlot = null
                        val pinned = AppRepository.buildPinnedShortcutFromShortcutInfo(this@LauncherSettingsActivity, item.shortcutInfo)
                        stateHolder.assignPinnedShortcutToGesture(slot, pinned)
                        stateHolder.hydrateShortcutIconAsync(this@LauncherSettingsActivity, item.shortcutInfo)
                        showToast("Shortcut '${pinned.label}' set for ${slot.label}")
                    },
                    onSelectCreateActivity = { item ->
                        gestureShortcutPickerSlot = null
                        launchGestureCreateShortcut(item, slot)
                    }
                )
            }

            if (showBackupExportConfirm) {
                BackupExportConfirmDialog(
                    hasSavedWeatherKey = launcherState.settings.hasAnyWeatherApiKey,
                    onDismiss = { showBackupExportConfirm = false },
                    onExport = { withKeys -> startBackupExport(includeApiKeys = withKeys) }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val curNightMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        if (curNightMode != lastNightMode) {
            lastNightMode = curNightMode
            themeConfigTick++
        }
        resumeTick++
    }

    override fun onPause() {
        stateHolder.flushPendingSave()
        super.onPause()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        com.anu.launcher.ui.components.SystemIconMaskUnitCache.invalidate()
        super.onConfigurationChanged(newConfig)
        val newNightMode = newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK
        if (newNightMode != lastNightMode) {
            lastNightMode = newNightMode
            themeConfigTick++
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            com.anu.launcher.ui.theme.WallpaperBlurRepository.clearPreviewThumbnailCache()
        }
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            ContactsRepository.clearMemoryCaches()
            WeatherRepository.clearMemoryCaches()
            AppRepository.invalidateShortcutSearchCache()
            com.anu.launcher.ui.theme.WallpaperBlurRepository.invalidateCache()
            AppRepository.clearRenderedIconCache()
            LauncherAppSession.cachedInstalledApps = emptyList()
        }
    }

    override fun onDestroy() {
        deviceAuthHelper.cancelAndClear()
        stateHolder.flushPendingSave()
        activityIoScope.cancel()
        super.onDestroy()
    }

    private fun applySolidSystemBars(lightIcons: Boolean) {
        val style = if (lightIcons) {
            SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        } else {
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                @Suppress("DEPRECATION")
                window.isStatusBarContrastEnforced = false
            }
        }
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = lightIcons
            isAppearanceLightNavigationBars = lightIcons
        }
    }

    private fun runIoTask(block: suspend () -> Unit) {
        activityIoScope.launch {
            try {
                block()
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                LauncherLogger.e(TAG, "Settings background task failed", t)
            }
        }
    }

    private fun requestWallpaperBlurPermission() {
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

    private fun launchGestureCreateShortcut(item: CreateShortcutActivityItem, slot: HomeGestureSlot) {
        pendingGestureShortcutSlot = slot
        pendingGestureShortcutPkg = item.packageName
        val intent = Intent(Intent.ACTION_CREATE_SHORTCUT).setComponent(ComponentName(item.packageName, item.activityName))
        try {
            createShortcutLauncher.launch(intent)
        } catch (t: Throwable) {
            if (t is kotlin.coroutines.cancellation.CancellationException) throw t
            pendingGestureShortcutSlot = null
            pendingGestureShortcutPkg = ""
            showToast("Unable to open shortcut creator")
        }
    }

    private fun startBackupExport(includeApiKeys: Boolean) {
        pendingBackupIncludeApiKeys = includeApiKeys
        val stamp = MainActivity.BACKUP_STAMP_FORMATTER.format(LocalDateTime.now())
        try {
            backupDocumentLauncher.launch("minimal-launcher-backup-$stamp.json")
        } catch (t: Throwable) {
            if (t is kotlin.coroutines.cancellation.CancellationException) throw t
            pendingBackupIncludeApiKeys = false
            showToast("Unable to open file picker")
        }
    }

    private fun startBackupImport() {
        val launchPicker = {
            try {
                restoreDocumentLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            } catch (t: Throwable) {
                if (t is kotlin.coroutines.cancellation.CancellationException) throw t
                showToast("Unable to open file picker")
            }
            Unit
        }
        val live = stateHolder.state
        if (live.lockedAppKeys.isNotEmpty() || live.settings.lockHiddenItemsVault) {
            deviceAuthHelper.authenticate(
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
        val stamp = MainActivity.LOG_STAMP_FORMATTER.format(LocalDateTime.now())
        try {
            exportLogsDocumentLauncher.launch("minimal-launcher-logs-$stamp.txt")
        } catch (t: Throwable) { if (t is kotlin.coroutines.cancellation.CancellationException) throw t; showToast("Unable to open file picker") }
    }

    private fun startErrorLogExport() {
        pendingLogExportErrorsOnly = true
        val stamp = MainActivity.LOG_STAMP_FORMATTER.format(LocalDateTime.now())
        try {
            exportLogsDocumentLauncher.launch("minimal-launcher-errors-$stamp.txt")
        } catch (t: Throwable) {
            if (t is kotlin.coroutines.cancellation.CancellationException) throw t
            pendingLogExportErrorsOnly = false
            showToast("Unable to open file picker")
        }
    }

    private fun clearSavedLogs() {
        val appCtx = applicationContext
        runIoTask {
            val msg = BackupAndLogFileOps.clearSavedLogsMessage(appCtx)
            runOnUiThread {
                if (!isDestroyed && !isFinishing) showToast(msg)
            }
        }
    }

    private fun handleBackupExport(uri: Uri?) {
        val includeApiKeys = pendingBackupIncludeApiKeys
        pendingBackupIncludeApiKeys = false
        if (uri == null) return
        showToast("Saving backup…")
        val resolver = applicationContext.contentResolver
        runIoTask {
            val res = BackupAndLogFileOps.exportBackupToUri(
                contentResolver = resolver,
                uri = uri,
                stateHolder = stateHolder,
                appWidgetManager = appWidgetManager,
                includeApiKeys = includeApiKeys
            )
            runOnUiThread {
                if (isDestroyed || isFinishing) return@runOnUiThread
                res.onSuccess {
                    showToast(if (includeApiKeys) "Backup saved (API keys included)" else "Backup saved (API keys excluded)")
                }.onFailure { err ->
                    LauncherLogger.e(TAG, "Backup export failed", err)
                    showToast("Backup failed: ${err.localizedMessage ?: "unknown error"}")
                }
            }
        }
    }

    private fun handleBackupImport(uri: Uri?) {
        if (uri == null) return
        showToast("Restoring backup…")
        val resolver = applicationContext.contentResolver
        runIoTask {
            val prepareResult = BackupAndLogFileOps.prepareRestoreFromUri(
                contentResolver = resolver,
                uri = uri,
                stateHolder = stateHolder,
                appWidgetManager = appWidgetManager
            )
            runOnUiThread {
                if (isDestroyed || isFinishing) return@runOnUiThread
                prepareResult.onSuccess { prepared ->
                    val summary = stateHolder.applyPreparedRestore(prepared)
                    showToast("Restored ${summary.pageCount} page(s), ${summary.folderCount} folder(s)")
                }.onFailure { err ->
                    LauncherLogger.e(TAG, "Backup restore failed", err)
                    showToast("Restore failed: ${err.localizedMessage ?: "invalid backup"}")
                }
            }
        }
    }

    private fun handleLogExport(uri: Uri?) {
        val errorsOnly = pendingLogExportErrorsOnly
        pendingLogExportErrorsOnly = false
        if (uri == null) return
        showToast(if (errorsOnly) "Exporting error logs…" else "Exporting debug logs…")
        val appCtx = applicationContext
        runIoTask {
            val res = BackupAndLogFileOps.exportLogsToUri(
                appContext = appCtx,
                contentResolver = appCtx.contentResolver,
                uri = uri,
                stateHolder = stateHolder,
                appWidgetManager = appWidgetManager,
                errorsOnly = errorsOnly
            )
            runOnUiThread {
                if (isDestroyed || isFinishing) return@runOnUiThread
                res.onSuccess {
                    showToast(if (errorsOnly) "Error logs saved" else "Debug logs saved")
                }.onFailure { err ->
                    LauncherLogger.e(TAG, "Log export failed", err)
                    showToast("Log export failed: ${err.localizedMessage ?: "unknown error"}")
                }
            }
        }
    }

    private fun showToast(message: String) {
        Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val TAG = "LauncherSettingsAct"
        private const val EXTRA_INITIAL_SECTION = "extra_initial_section"
        private const val EXTRA_OPEN_THEME_EDITOR = "extra_open_theme_editor"

        fun createIntent(
            context: Context,
            initialSection: LauncherSettingsSection? = null,
            openThemeEditor: Boolean = false
        ): Intent = Intent(context, LauncherSettingsActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (initialSection != null) putExtra(EXTRA_INITIAL_SECTION, initialSection.name)
            if (openThemeEditor) putExtra(EXTRA_OPEN_THEME_EDITOR, true)
        }

        fun launch(
            context: Context,
            initialSection: LauncherSettingsSection? = null,
            openThemeEditor: Boolean = false
        ) {
            val intent = createIntent(context, initialSection, openThemeEditor)
            runQuietly { context.startActivity(intent) }
        }
    }
}
