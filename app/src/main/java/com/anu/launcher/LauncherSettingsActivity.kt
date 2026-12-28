package com.anu.launcher

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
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
import com.anu.launcher.core.LauncherLogger
import com.anu.launcher.core.runQuietly
import com.anu.launcher.core.ui.LocalLockedAppKeys
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.ContactsRepository
import com.anu.launcher.data.IconStyleSlice
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.WeatherRepository
import com.anu.launcher.data.assignPinnedShortcutToGesture
import com.anu.launcher.data.setDirectCallContacts
import com.anu.launcher.feature.folder.LocalLauncherFolders
import com.anu.launcher.feature.settings.LauncherSettingsScreen
import com.anu.launcher.feature.settings.LauncherSettingsSection
import com.anu.launcher.feature.settings.LauncherSettingsUiCallbacks
import com.anu.launcher.feature.themeeditor.ThemeEditorScreen
import com.anu.launcher.model.AvailableAppShortcutItem
import com.anu.launcher.model.CreateShortcutActivityItem
import com.anu.launcher.model.HomeGestureSlot
import com.anu.launcher.service.LauncherAccessibilityService
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherTransitions
import com.anu.launcher.ui.theme.MinimalLauncherTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

class LauncherSettingsActivity : ComponentActivity() {

    internal lateinit var stateHolder: LauncherStateHolder
    internal lateinit var appWidgetManager: AppWidgetManager
    private val activityIoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var themeConfigTick by mutableIntStateOf(0)
    private var permissionTick by mutableIntStateOf(0)
    private var resumeTick by mutableIntStateOf(0)
    private var activeInitialSection by mutableStateOf<LauncherSettingsSection?>(null)
    private var activeOpenThemeEditor by mutableStateOf(false)
    private var intentDispatchTick by mutableIntStateOf(0)
    private var lastNightMode: Int = Configuration.UI_MODE_NIGHT_UNDEFINED
    internal var pendingBackupIncludeApiKeys: Boolean = false
    internal var pendingLogExportErrorsOnly: Boolean = false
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

    internal val deviceAuthHelper: DeviceAuthHelper by lazy {
        DeviceAuthHelper(
            activity = this,
            launchCredentialIntent = { intent -> deviceCredentialLauncher.launch(intent) },
            onShowToast = ::showToast
        )
    }

    internal val backupDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> handleSettingsBackupExport(uri) }

    internal val restoreDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> handleSettingsBackupImport(uri) }

    internal val exportLogsDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri -> handleSettingsLogExport(uri) }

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
        lastNightMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        enableEdgeToEdge()

        val (holder, _, manager) = LauncherContainer.from(this).getOrCreateSession()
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
        val dialogs = remember { SettingsDialogsState() }
        LaunchedEffect(navigationTick) {
            if (navigationTick > 1) {
                showThemeEditor = openThemeEditorInitially
                dialogs.dismissAll()
            }
        }

        var allApps by remember { mutableStateOf(LauncherContainer.from(applicationContext).cachedInstalledApps) }
        var shortcutIcons by remember { mutableStateOf<Map<String, ImageBitmap?>>(emptyMap()) }
        var cachedContactPhotos by remember { mutableStateOf<Map<String, ImageBitmap?>>(emptyMap()) }
        var availableAppShortcuts by remember { mutableStateOf<List<AvailableAppShortcutItem>>(emptyList()) }
        var availableCreateShortcuts by remember { mutableStateOf<List<CreateShortcutActivityItem>>(emptyList()) }
        var isLoadingShortcuts by remember { mutableStateOf(false) }

        val lastLoadedIconStyleRef = remember { arrayOfNulls<IconStyleSlice>(1) }
        LaunchedEffect(showThemeEditor, iconStyle, resumeTick) {
            if (showThemeEditor) return@LaunchedEffect
            val cached = LauncherContainer.from(applicationContext).cachedInstalledApps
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
                LauncherContainer.from(applicationContext).cachedInstalledApps = loaded
            }
        }
        LaunchedEffect(showThemeEditor, dialogs.showReorderFavourites, launcherState.pinnedShortcuts, iconStyle) {
            if (showThemeEditor && !dialogs.showReorderFavourites) return@LaunchedEffect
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
        LaunchedEffect(dialogs.showReorderFavourites, launcherState.cachedContacts, iconStyle.iconShape, permissionTick) {
            cachedContactPhotos = if (
                dialogs.showReorderFavourites &&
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
        LaunchedEffect(dialogs.gestureShortcutPickerSlot, iconStyle) {
            if (dialogs.gestureShortcutPickerSlot != null) {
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
        val hasShortcutPermission = remember(resumeTick, permissionTick) {
            AppRepository.hasShortcutPermission(this@LauncherSettingsActivity)
        }

        val settingsDispatch = remember(dialogs) {
            { cmd: LauncherCommand ->
                when (cmd) {
                    LauncherCommand.OpenThemeEditor -> showThemeEditor = true
                    LauncherCommand.OpenReorderFavourites -> dialogs.showReorderFavourites = true
                    LauncherCommand.OpenNotificationsSectionSettings -> dialogs.showNotificationsSectionSettings = true
                    LauncherCommand.OpenNotificationRules -> dialogs.showNotificationRules = true
                    LauncherCommand.OpenNotificationHistory -> dialogs.showNotificationHistory = true
                    LauncherCommand.OpenWeatherCalendarSectionSettings -> dialogs.showWeatherCalendarSectionSettings = true
                    LauncherCommand.ConfigureWeather -> dialogs.showWeatherConfig = true
                    LauncherCommand.OpenDrawerBarEditor -> dialogs.showDrawerBarEditor = true
                    LauncherCommand.OpenManageLockedApps -> dialogs.showManageLockedApps = true
                    LauncherCommand.OpenLogViewer -> dialogs.showLogViewer = true
                    LauncherCommand.RequestNotificationAccess ->
                        LauncherSystemIntentHelper.openNotificationAccessSettings(this@LauncherSettingsActivity, ::showToast)
                    LauncherCommand.RequestBackupLayout -> {
                        if (stateHolder.state.settings.hasAnyWeatherApiKey) {
                            dialogs.showBackupExportConfirm = true
                        } else {
                            startSettingsBackupExport(includeApiKeys = false)
                        }
                    }
                    LauncherCommand.RequestRestoreLayout -> startSettingsBackupImport()
                    else -> Unit
                }
            }
        }

        val uiCallbacks = remember(dialogs) {
            LauncherSettingsUiCallbacks(
                onPickGestureShortcut = { slot -> dialogs.gestureShortcutPickerSlot = slot },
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
                onExportDebugLogs = ::startSettingsDebugLogExport,
                onExportErrorLogs = ::startSettingsErrorLogExport,
                onClearCrashLog = ::clearSettingsSavedLogs,
                onOpenDefaultHomeSettings = {
                    LauncherSystemIntentHelper.openDefaultHomeSettings(this@LauncherSettingsActivity)
                },
                onRestartLauncher = {
                    LauncherContainer.from(this@LauncherSettingsActivity).requestLauncherRestart()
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

            LauncherSettingsDialogsHost(
                context = this@LauncherSettingsActivity,
                dialogs = dialogs,
                stateHolder = stateHolder,
                allApps = allApps,
                appsByKey = appsByKey,
                appIconByPackage = appIconByPackage,
                shortcutIcons = shortcutIcons,
                cachedContactPhotos = cachedContactPhotos,
                availableAppShortcuts = availableAppShortcuts,
                availableCreateShortcuts = availableCreateShortcuts,
                isLoadingShortcuts = isLoadingShortcuts,
                hasLockAccessibility = hasLockAccessibility,
                hasLocationPermission = hasLocationPermission,
                hasShortcutPermission = hasShortcutPermission,
                onAuthenticateUser = { title, subtitle, ok ->
                    deviceAuthHelper.authenticate(title, subtitle, ok)
                },
                onRequestLocationPermission = {
                    locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                },
                onOpenAccessibilitySettings = {
                    LauncherSystemIntentHelper.openAccessibilitySettings(this@LauncherSettingsActivity, ::showToast)
                },
                onStartBackupExport = ::startSettingsBackupExport,
                onStartDebugLogExport = ::startSettingsDebugLogExport,
                onLaunchGestureCreateShortcut = ::launchGestureCreateShortcut,
                onShowToast = ::showToast
            )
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
        super.onConfigurationChanged(newConfig)
        val newNightMode = newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK
        if (newNightMode != lastNightMode) {
            lastNightMode = newNightMode
            themeConfigTick++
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

    internal fun runIoTask(block: suspend () -> Unit) {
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

    internal fun showToast(message: String) {
        Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show()
    }

    companion object {
        internal const val TAG = "LauncherSettingsAct"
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
