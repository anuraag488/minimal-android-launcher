package com.anu.launcher

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import android.util.DisplayMetrics
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.anu.launcher.data.AppRepository
import com.anu.launcher.data.CalendarRepository
import com.anu.launcher.data.ContactsRepository
import com.anu.launcher.data.WeatherRepository
import com.anu.launcher.data.WeatherUiState
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.data.toImageBitmap
import com.anu.launcher.data.toShapedIconBitmap
import com.anu.launcher.model.CreateShortcutActivityItem
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.WidgetProviderItem
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.widget.WidgetRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import com.anu.launcher.data.LauncherLogger
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.isActive


@Composable
internal fun LauncherDataEffects(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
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

    LaunchedEffect(
        launcherState.notificationRules,
        launcherState.settings.notificationHistoryEnabled,
        launcherState.settings.notificationHistoryLimit,
        launcherState.settings.hideOngoingNotifications
    ) {
        NotificationHub.updateConfig(
            newRules = launcherState.notificationRules,
            historyEnabled = launcherState.settings.notificationHistoryEnabled,
            historyLimit = launcherState.settings.notificationHistoryLimit,
            hideOngoing = launcherState.settings.hideOngoingNotifications
        )
    }

    val hasNotificationCardOnHome = remember(launcherState.pages) {
        launcherState.pages.any { page -> page.items.any { it is HomeItem.NotificationCard } }
    }
    val anyNotificationCardShowsWeatherCalendar = remember(
        launcherState.pages,
        launcherState.settings.showWeatherCalendarCard
    ) {
        launcherState.pages.any { page ->
            page.items.any {
                it is HomeItem.NotificationCard &&
                    (it.showWeatherCalendarOverride ?: launcherState.settings.showWeatherCalendarCard)
            }
        }
    }

    val weatherRefreshIntervalMs = WeatherRepository.refreshIntervalMillis(
        launcherState.settings.weatherUpdateIntervalMinutes
    )

    val powerManager = remember(context) {
        context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    }
    val isScreenInteractive: () -> Boolean = {
        powerManager?.isInteractive != false
    }
    val sunEventBufferMs = 60_000L

    // Schedule automatic weather refresh on the configured interval (measured from last fetch,
    // including manual refreshes) and 1 minute after sunrise/sunset to flip day/night icons.
    // Strictly pauses when the activity is stopped or the screen is off.
    LaunchedEffect(
        isActivityStarted,
        hasNotificationCardOnHome,
        anyNotificationCardShowsWeatherCalendar,
        launcherState.settings.showWeatherInNotificationCard,
        launcherState.settings.weatherProvider,
        launcherState.settings.activeWeatherApiKey,
        weatherRefreshIntervalMs,
        ui.weatherState
    ) {
        if (
            !isActivityStarted ||
            !isScreenInteractive() ||
            !hasNotificationCardOnHome ||
            !anyNotificationCardShowsWeatherCalendar ||
            !launcherState.settings.showWeatherInNotificationCard
        ) {
            return@LaunchedEffect
        }
        if (launcherState.settings.activeWeatherApiKey.isBlank()) return@LaunchedEffect
        val loaded = (ui.weatherState as? WeatherUiState.Loaded)?.snapshot ?: return@LaunchedEffect
        val nowMs = System.currentTimeMillis()
        val elapsed = (nowMs - loaded.fetchedAtMillis).coerceAtLeast(0L)
        var remaining = (weatherRefreshIntervalMs - elapsed).coerceAtLeast(1_000L)

        // Also wake 1 minute after today's sunrise or sunset if it arrives sooner than the interval
        listOfNotNull(loaded.sunriseEpochMillis, loaded.sunsetEpochMillis).forEach { sunMs ->
            val triggerAt = sunMs + sunEventBufferMs
            if (loaded.fetchedAtMillis < triggerAt) {
                val untilSun = (triggerAt - nowMs).coerceAtLeast(1_000L)
                if (untilSun < remaining) remaining = untilSun
            }
        }

        delay(remaining)
        if (isActivityStarted && isScreenInteractive()) {
            ui.weatherScheduleTick++
        }
    }

    val includeSunTimes = launcherState.settings.weatherShowSunrise || launcherState.settings.weatherShowSunset
    val includeOwmForecast = launcherState.settings.weatherShowHighLow || launcherState.settings.weatherShowPrecipitation

    val weatherFetchScope = rememberCoroutineScope()
    var activeWeatherDeferred by remember { mutableStateOf<Deferred<WeatherUiState>?>(null) }
    var activeWeatherKey by remember { mutableStateOf<Any?>(null) }
    var activeWeatherToken by remember { mutableStateOf(0L) }
    LaunchedEffect(
        isActivityStarted,
        hasNotificationCardOnHome,
        anyNotificationCardShowsWeatherCalendar,
        launcherState.settings.showWeatherInNotificationCard,
        launcherState.settings.weatherProvider,
        launcherState.settings.activeWeatherApiKey,
        launcherState.settings.weatherUseFahrenheit,
        launcherState.settings.weatherManualLocation,
        includeSunTimes,
        includeOwmForecast,
        weatherRefreshIntervalMs,
        hasLocationPermission,
        ui.weatherRefreshTick,
        ui.weatherScheduleTick,
        resumeTick
    ) {
        val settings = launcherState.settings
        if (!isActivityStarted || !isScreenInteractive() || !hasNotificationCardOnHome || !anyNotificationCardShowsWeatherCalendar || !settings.showWeatherInNotificationCard) {
            return@LaunchedEffect
        }

        val activeKey = settings.activeWeatherApiKey
        val configKey = "${settings.weatherProvider.storageKey}|$activeKey|${settings.weatherUseFahrenheit}|${settings.weatherManualLocation}|$hasLocationPermission|$includeSunTimes|$includeOwmForecast"
        val prevSnapshot = when (val cur = ui.weatherState) {
            is WeatherUiState.Loaded -> cur.snapshot
            is WeatherUiState.Error -> cur.previous
            is WeatherUiState.Loading -> cur.previous
            else -> null
        }

        val nowMs = System.currentTimeMillis()
        val isManualRefresh = ui.weatherRefreshTick != ui.lastHandledWeatherRefreshTick
        val isConfigChanged = configKey != ui.lastWeatherFetchKey
        val crossedSunBoundary = prevSnapshot != null && listOfNotNull(
            prevSnapshot.sunriseEpochMillis,
            prevSnapshot.sunsetEpochMillis
        ).any { sunMs ->
            val triggerAt = sunMs + sunEventBufferMs
            prevSnapshot.fetchedAtMillis < triggerAt && nowMs >= triggerAt
        }
        val isStale = prevSnapshot == null ||
            (nowMs - prevSnapshot.fetchedAtMillis) >= weatherRefreshIntervalMs ||
            crossedSunBoundary

        if (
            !isManualRefresh &&
            !isConfigChanged &&
            !isStale &&
            ui.weatherState is WeatherUiState.Loaded
        ) {
            return@LaunchedEffect
        }

        ui.lastHandledWeatherRefreshTick = ui.weatherRefreshTick

        if (activeKey.isBlank()) {
            ui.lastWeatherFetchKey = configKey
            ui.weatherState = WeatherUiState.MissingApiKey
            return@LaunchedEffect
        }

        if (settings.weatherManualLocation.isBlank() && !hasLocationPermission) {
            ui.lastWeatherFetchKey = configKey
            ui.weatherState = WeatherUiState.NeedsLocation
            return@LaunchedEffect
        }

        val reuseInFlight = !isManualRefresh &&
            !isConfigChanged &&
            activeWeatherDeferred?.isActive == true &&
            activeWeatherKey == configKey
        val weatherDeferred = if (reuseInFlight) {
            activeWeatherDeferred!!
        } else {
            activeWeatherDeferred?.cancel()
            val fetchToken = activeWeatherToken + 1L
            activeWeatherToken = fetchToken
            activeWeatherKey = configKey
            ui.lastWeatherFetchKey = configKey
            LauncherLogger.d(
                "WeatherSync",
                "Fetching weather provider=${settings.weatherProvider.storageKey} manual=$isManualRefresh cfgChanged=$isConfigChanged stale=$isStale sunBoundary=$crossedSunBoundary hasManualLoc=${settings.weatherManualLocation.isNotBlank()}"
            )
            ui.weatherState = WeatherUiState.Loading(previous = if (isConfigChanged) null else prevSnapshot)
            val created = weatherFetchScope.async {
                val fetched = WeatherRepository.fetchCurrentWeather(
                    context = context,
                    apiKey = activeKey,
                    useFahrenheit = settings.weatherUseFahrenheit,
                    manualLocation = settings.weatherManualLocation,
                    previous = if (isConfigChanged) null else prevSnapshot,
                    forceFreshLocation = isManualRefresh,
                    includeSunTimes = includeSunTimes,
                    provider = settings.weatherProvider,
                    includeForecastDetails = includeOwmForecast
                )
                if (isActive && activeWeatherToken == fetchToken) {
                    ui.weatherState = fetched
                    val weatherResultSummary = when (fetched) {
                        is WeatherUiState.Loaded -> "Loaded(unit=${fetched.snapshot.unitSymbol}, hasIcon=${fetched.snapshot.iconBitmap != null})"
                        is WeatherUiState.Error -> "Error(${fetched.message})"
                        WeatherUiState.MissingApiKey -> "MissingApiKey"
                        WeatherUiState.NeedsLocation -> "NeedsLocation"
                        is WeatherUiState.Loading -> "Loading"
                    }
                    LauncherLogger.d("WeatherSync", "Weather result: $weatherResultSummary")
                }
                fetched
            }
            activeWeatherDeferred = created
            created
        }
        weatherDeferred.await()
    }

    LaunchedEffect(
        hasNotificationCardOnHome,
        anyNotificationCardShowsWeatherCalendar,
        launcherState.settings.showCalendarInNotificationCard,
        launcherState.settings.calendarEventCount,
        hasCalendarPermission,
        resumeTick,
        permissionTick
    ) {
        if (!hasNotificationCardOnHome || !anyNotificationCardShowsWeatherCalendar || !launcherState.settings.showCalendarInNotificationCard || !hasCalendarPermission) {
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
        ui.isDrawerOpen && launcherState.settings.drawerHeightPercent >= 100 -> !palette.isDark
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
                LauncherLogger.d(
                    "LauncherData",
                    "Package broadcast action=${intent?.action} pkg=${intent?.data?.schemeSpecificPart ?: "unknown"}"
                )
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
        launcherState.settings.reshapeLegacyIcons,
        launcherState.settings.normalizeIconSizes
    ) {
        val loadedApps = AppRepository.loadLaunchableApps(
            context = context,
            iconShape = launcherState.settings.iconShape,
            reshapeLegacyIcons = launcherState.settings.reshapeLegacyIcons,
            normalizeIconSizes = launcherState.settings.normalizeIconSizes
        )
        ui.allApps = loadedApps
        stateHolder.reconcileInstalledApps(loadedApps)
        LauncherLogger.d(
            "LauncherData",
            "Loaded ${loadedApps.size} apps (shape=${launcherState.settings.iconShape.storageKey} reshape=${launcherState.settings.reshapeLegacyIcons} norm=${launcherState.settings.normalizeIconSizes})"
        )
    }

    LaunchedEffect(
        ui.refreshTrigger,
        launcherState.pinnedShortcuts,
        launcherState.settings.iconShape,
        launcherState.settings.reshapeLegacyIcons,
        launcherState.settings.normalizeIconSizes
    ) {
        ui.shortcutIcons = AppRepository.loadPinnedShortcutIcons(
            context = context,
            shortcuts = launcherState.pinnedShortcuts,
            iconShape = launcherState.settings.iconShape,
            reshapeLegacyIcons = launcherState.settings.reshapeLegacyIcons,
            normalizeIconSizes = launcherState.settings.normalizeIconSizes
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
        launcherState.settings.normalizeIconSizes,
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
            reshapeLegacyIcons = launcherState.settings.reshapeLegacyIcons,
            normalizeIconSizes = launcherState.settings.normalizeIconSizes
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
            ui.appMenuCreateShortcuts = emptyList()
            ui.appMenuWidgets = emptyList()
        } else {
            ui.hasShortcutPermission = AppRepository.hasShortcutPermission(context)
            val (shortcuts, createShortcuts, widgets) = withContext(Dispatchers.IO) {
                val sc = AppRepository.loadAppShortcuts(
                    context = context,
                    app = target.app,
                    iconShape = launcherState.settings.iconShape,
                    reshapeLegacyIcons = launcherState.settings.reshapeLegacyIcons,
                    normalizeIconSizes = launcherState.settings.normalizeIconSizes
                )
                val createSc = loadCreateShortcutsForPackage(
                    context = context,
                    packageName = target.app.packageName,
                    iconShape = launcherState.settings.iconShape,
                    reshapeLegacyIcons = launcherState.settings.reshapeLegacyIcons,
                    normalizeIconSizes = launcherState.settings.normalizeIconSizes
                )
                val w = loadWidgetsForPackage(context, appWidgetManager, target.app.packageName)
                Triple(sc, createSc, w)
            }
            if (ui.appMenuTarget?.app?.key == target.app.key) {
                ui.appMenuShortcuts = shortcuts
                ui.appMenuCreateShortcuts = createShortcuts
                ui.appMenuWidgets = widgets
            }
        }
    }

    LaunchedEffect(ui.widgetPickerDestination) {
        if (ui.widgetPickerDestination != null) {
            ui.isLoadingWidgets = true
            ui.availableWidgets = WidgetRepository.loadAvailableWidgets(context, appWidgetManager)
            ui.isLoadingWidgets = false
        } else {
            ui.isLoadingWidgets = false
            if (ui.availableWidgets.isNotEmpty()) {
                ui.availableWidgets = emptyList()
            }
        }
    }

    LaunchedEffect(ui.shortcutPickerDestination) {
        if (ui.shortcutPickerDestination != null) {
            ui.isLoadingShortcuts = true
            ui.shortcutPickerHasHostPerm = AppRepository.hasShortcutPermission(context)
            ui.availableAppShortcuts = AppRepository.loadAllAvailableAppShortcuts(
                context = context,
                iconShape = launcherState.settings.iconShape,
                reshapeLegacyIcons = launcherState.settings.reshapeLegacyIcons,
                normalizeIconSizes = launcherState.settings.normalizeIconSizes
            )
            ui.availableCreateShortcuts = AppRepository.loadCreateShortcutActivities(
                context = context,
                iconShape = launcherState.settings.iconShape,
                reshapeLegacyIcons = launcherState.settings.reshapeLegacyIcons,
                normalizeIconSizes = launcherState.settings.normalizeIconSizes
            )
            ui.isLoadingShortcuts = false
        } else {
            ui.isLoadingShortcuts = false
            if (ui.availableAppShortcuts.isNotEmpty()) {
                ui.availableAppShortcuts = emptyList()
            }
            if (ui.availableCreateShortcuts.isNotEmpty()) {
                ui.availableCreateShortcuts = emptyList()
            }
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
            ui.isLoadingContacts = false
            if (ui.availableContacts.isNotEmpty()) {
                ui.availableContacts = emptyList()
            }
        }
    }
}

private fun loadWidgetsForPackage(
    context: Context,
    appWidgetManager: AppWidgetManager,
    packageName: String
): List<WidgetProviderItem> {
    if (packageName.isBlank()) return emptyList()
    val pm = context.packageManager
    val density = context.resources.displayMetrics.density
    val providers = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        runCatching { appWidgetManager.getInstalledProvidersForPackage(packageName, null) }
            .getOrElse { appWidgetManager.installedProviders.filter { it.provider.packageName == packageName } }
    } else {
        appWidgetManager.installedProviders.filter { it.provider.packageName == packageName }
    }
    if (providers.isEmpty()) return emptyList()
    val appName = runCatching {
        pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
    }.getOrDefault(packageName)

    return providers.map { info ->
        val label = runCatching { info.loadLabel(pm).trim() }.getOrDefault("").ifEmpty { appName }
        val minWidthDp = (info.minWidth / density).coerceAtLeast(60f)
        val minHeightDp = (info.minHeight / density).coerceAtLeast(60f)
        val defaultHeightDp = (minHeightDp.toInt() + 24).coerceIn(110, 320)
        val colSpan = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.targetCellWidth > 0) {
            info.targetCellWidth.coerceIn(1, HomeGridConfig.MAX_COLUMNS)
        } else {
            ceil(minWidthDp / 85.0).toInt().coerceIn(2, HomeGridConfig.DEFAULT_COLUMNS)
        }
        val rowSpan = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.targetCellHeight > 0) {
            info.targetCellHeight.coerceIn(1, HomeGridConfig.MAX_ROWS)
        } else {
            ceil(minHeightDp / 95.0).toInt().coerceIn(1, 4)
        }
        val preview = runCatching {
            val d = info.loadPreviewImage(context, DisplayMetrics.DENSITY_MEDIUM)
                ?: info.loadIcon(context, DisplayMetrics.DENSITY_MEDIUM)
            d?.toImageBitmap(128)
        }.getOrNull()
        WidgetProviderItem(
            providerInfo = info,
            label = label,
            appName = appName,
            defaultHeightDp = defaultHeightDp,
            defaultColSpan = colSpan,
            defaultRowSpan = rowSpan,
            preview = preview
        )
    }.sortedBy { it.label.lowercase() }
}

private fun loadCreateShortcutsForPackage(
    context: Context,
    packageName: String,
    iconShape: IconShapeOption = IconShapeOption.SYSTEM,
    reshapeLegacyIcons: Boolean = false,
    normalizeIconSizes: Boolean = true
): List<CreateShortcutActivityItem> {
    if (packageName.isBlank()) return emptyList()
    val pm = context.packageManager
    val queryIntent = Intent(Intent.ACTION_CREATE_SHORTCUT).setPackage(packageName)
    val resolved = runCatching { pm.queryIntentActivities(queryIntent, 0) }.getOrDefault(emptyList())
    if (resolved.isEmpty()) return emptyList()
    val appName = runCatching {
        pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
    }.getOrDefault(packageName)
    return resolved.mapNotNull { ri ->
        val actInfo = ri.activityInfo ?: return@mapNotNull null
        if (!actInfo.exported) return@mapNotNull null
        val label = runCatching { ri.loadLabel(pm).toString().trim() }.getOrDefault("").ifEmpty { appName }
        val icon = runCatching {
            ri.loadIcon(pm).toShapedIconBitmap(
                sizePx = 96,
                iconShape = iconShape,
                reshapeLegacy = reshapeLegacyIcons,
                normalizeSize = normalizeIconSizes
            )
        }.getOrNull()
        CreateShortcutActivityItem(
            label = label,
            appName = appName,
            packageName = actInfo.packageName,
            activityName = actInfo.name,
            icon = icon
        )
    }.sortedBy { it.label.lowercase() }
}
