package com.anu.launcher

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.CalendarContract
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.LauncherState
import com.anu.launcher.service.NotificationHub
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.widget.WidgetRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import com.anu.launcher.data.LauncherLogger
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.isActive


private sealed interface PendingPackageEvent {
    data object Added : PendingPackageEvent
    data object Removed : PendingPackageEvent
    data class Changed(val components: Set<String>?) : PendingPackageEvent
}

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

    val anyHomeWidgetNeedsWeather = remember(
        launcherState.pages,
        launcherState.settings.showWeatherCalendarCard,
        launcherState.settings.showWeatherInNotificationCard
    ) {
        launcherState.pages.any { page ->
            page.items.any { item ->
                when (item) {
                    is HomeItem.WeatherCalendarWidget ->
                        item.showWeatherOverride ?: launcherState.settings.showWeatherInNotificationCard
                    is HomeItem.NotificationCard ->
                        (item.showWeatherCalendarOverride ?: launcherState.settings.showWeatherCalendarCard) &&
                            launcherState.settings.showWeatherInNotificationCard
                    else -> false
                }
            }
        }
    }
    val anyHomeWidgetNeedsCalendar = remember(
        launcherState.pages,
        launcherState.settings.showWeatherCalendarCard,
        launcherState.settings.showCalendarInNotificationCard
    ) {
        launcherState.pages.any { page ->
            page.items.any { item ->
                when (item) {
                    is HomeItem.WeatherCalendarWidget ->
                        item.showCalendarOverride ?: launcherState.settings.showCalendarInNotificationCard
                    is HomeItem.NotificationCard ->
                        (item.showWeatherCalendarOverride ?: launcherState.settings.showWeatherCalendarCard) &&
                            launcherState.settings.showCalendarInNotificationCard
                    else -> false
                }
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

    var weatherErrorRetryCount by remember { mutableIntStateOf(0) }
    var cachedLocationRecheckCount by remember { mutableIntStateOf(0) }
    var lastHandledWeatherScheduleTick by remember { mutableIntStateOf(0) }

    // Schedule automatic weather refresh on the configured interval (measured from last fetch,
    // including manual refreshes), 1 minute after sunrise/sunset to flip day/night icons,
    // and bounded backoff retries after boot-time transient errors or cached-location fallbacks.
    // Strictly pauses when the activity is stopped or the screen is off.
    LaunchedEffect(
        isActivityStarted,
        anyHomeWidgetNeedsWeather,
        launcherState.settings.weatherProvider,
        launcherState.settings.activeWeatherApiKey,
        launcherState.settings.weatherManualLocation,
        hasLocationPermission,
        weatherRefreshIntervalMs,
        ui.weatherState
    ) {
        if (!isActivityStarted || !isScreenInteractive() || !anyHomeWidgetNeedsWeather) {
            return@LaunchedEffect
        }
        if (launcherState.settings.activeWeatherApiKey.isBlank()) return@LaunchedEffect
        if (launcherState.settings.weatherManualLocation.isBlank() && !hasLocationPermission) return@LaunchedEffect

        when (val currentWeather = ui.weatherState) {
            is WeatherUiState.Loaded -> {
                val loaded = currentWeather.snapshot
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

                val isCachedRecheck = loaded.usedCachedLocationFallback && cachedLocationRecheckCount < 2
                if (isCachedRecheck) {
                    val recheckDelay = if (cachedLocationRecheckCount == 0) 30_000L else 90_000L
                    if (recheckDelay < remaining) remaining = recheckDelay
                }

                delay(remaining)
                if (isActivityStarted && isScreenInteractive()) {
                    if (isCachedRecheck) {
                        cachedLocationRecheckCount++
                    }
                    ui.weatherScheduleTick++
                }
            }
            is WeatherUiState.Error -> {
                if (!WeatherRepository.isNetworkAvailable(context)) {
                    return@LaunchedEffect
                }
                val retryDelaysMs = longArrayOf(15_000L, 35_000L, 75_000L, 180_000L)
                val attempt = weatherErrorRetryCount
                val retryDelayMs = if (attempt < retryDelaysMs.size) {
                    retryDelaysMs[attempt]
                } else {
                    weatherRefreshIntervalMs
                }
                delay(retryDelayMs)
                if (isActivityStarted && isScreenInteractive()) {
                    if (attempt < retryDelaysMs.size) {
                        weatherErrorRetryCount = attempt + 1
                    }
                    ui.weatherScheduleTick++
                }
            }
            else -> return@LaunchedEffect
        }
    }

    // Automatically retry weather once internet connectivity becomes validated after an offline error
    DisposableEffect(
        context,
        isActivityStarted,
        anyHomeWidgetNeedsWeather
    ) {
        if (!isActivityStarted || !anyHomeWidgetNeedsWeather) {
            return@DisposableEffect onDispose {}
        }
        val cm = context.applicationContext.getSystemService(ConnectivityManager::class.java)
            ?: return@DisposableEffect onDispose {}
        val mainHandler = Handler(Looper.getMainLooper())
        val retryRunnable = Runnable {
            if (isActivityStarted && isScreenInteractive() && ui.weatherState is WeatherUiState.Error) {
                weatherErrorRetryCount = 0
                ui.weatherScheduleTick++
            }
        }
        val networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                val online = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                if (!online) return
                mainHandler.removeCallbacks(retryRunnable)
                mainHandler.postDelayed(retryRunnable, 250L)
            }
        }
        val registered = runCatching {
            cm.registerDefaultNetworkCallback(networkCallback)
            true
        }.getOrDefault(false)
        onDispose {
            mainHandler.removeCallbacksAndMessages(null)
            if (registered) {
                runCatching { cm.unregisterNetworkCallback(networkCallback) }
            }
        }
    }

    val includeSunTimes = launcherState.settings.weatherShowSunrise || launcherState.settings.weatherShowSunset
    val includeOwmForecast = launcherState.settings.weatherShowHighLow || launcherState.settings.weatherShowPrecipitation

    val weatherFetchScope = rememberCoroutineScope()
    var activeWeatherDeferred by remember { mutableStateOf<Deferred<WeatherUiState>?>(null) }
    var activeWeatherKey by remember { mutableStateOf<Any?>(null) }
    var activeWeatherToken by remember { mutableLongStateOf(0L) }
    LaunchedEffect(anyHomeWidgetNeedsWeather) {
        if (!anyHomeWidgetNeedsWeather) {
            activeWeatherDeferred?.cancel()
            activeWeatherDeferred = null
            activeWeatherKey = null
        }
    }
    LaunchedEffect(
        isActivityStarted,
        anyHomeWidgetNeedsWeather,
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
        if (!isActivityStarted || !isScreenInteractive() || !anyHomeWidgetNeedsWeather) {
            return@LaunchedEffect
        }

        val activeKey = settings.activeWeatherApiKey
        val coreConfigKey = "${settings.weatherProvider.storageKey}|$activeKey|${settings.weatherUseFahrenheit}|${settings.weatherManualLocation}|$hasLocationPermission"
        val configKey = "$coreConfigKey|$includeSunTimes|$includeOwmForecast"
        val prevSnapshot = when (val cur = ui.weatherState) {
            is WeatherUiState.Loaded -> cur.snapshot
            is WeatherUiState.Error -> cur.previous
            is WeatherUiState.Loading -> cur.previous
            else -> null
        }

        val nowMs = System.currentTimeMillis()
        val isManualRefresh = ui.weatherRefreshTick != ui.lastHandledWeatherRefreshTick
        val isScheduledRefresh = ui.weatherScheduleTick != lastHandledWeatherScheduleTick
        val isInitialBootFetch = ui.lastWeatherFetchKey.isEmpty()
        val isConfigChanged = configKey != ui.lastWeatherFetchKey
        if (isManualRefresh || isConfigChanged) {
            weatherErrorRetryCount = 0
            cachedLocationRecheckCount = 0
        }

        if (activeKey.isBlank()) {
            ui.lastHandledWeatherRefreshTick = ui.weatherRefreshTick
            lastHandledWeatherScheduleTick = ui.weatherScheduleTick
            activeWeatherDeferred?.cancel()
            activeWeatherDeferred = null
            activeWeatherToken++
            ui.lastWeatherFetchKey = configKey
            ui.weatherState = WeatherUiState.MissingApiKey
            return@LaunchedEffect
        }

        if (settings.weatherManualLocation.isBlank() && !hasLocationPermission) {
            ui.lastHandledWeatherRefreshTick = ui.weatherRefreshTick
            lastHandledWeatherScheduleTick = ui.weatherScheduleTick
            activeWeatherDeferred?.cancel()
            activeWeatherDeferred = null
            activeWeatherToken++
            ui.lastWeatherFetchKey = configKey
            ui.weatherState = WeatherUiState.NeedsLocation
            return@LaunchedEffect
        }

        val inFlightSameConfig = activeWeatherDeferred?.isActive == true && activeWeatherKey == configKey
        val hydratedSnapshot = if (prevSnapshot == null && isInitialBootFetch && !inFlightSameConfig) {
            WeatherRepository.loadCachedSnapshot(
                context = context,
                provider = settings.weatherProvider,
                useFahrenheit = settings.weatherUseFahrenheit,
                manualLocation = settings.weatherManualLocation
            )
        } else {
            null
        }
        val effectiveSnapshot = prevSnapshot ?: hydratedSnapshot
        val crossedSunBoundary = effectiveSnapshot != null && listOfNotNull(
            effectiveSnapshot.sunriseEpochMillis,
            effectiveSnapshot.sunsetEpochMillis
        ).any { sunMs ->
            val triggerAt = sunMs + sunEventBufferMs
            effectiveSnapshot.fetchedAtMillis < triggerAt && nowMs >= triggerAt
        }
        val isCachedFallbackRecheck = isScheduledRefresh && effectiveSnapshot?.usedCachedLocationFallback == true
        val isStale = effectiveSnapshot == null ||
            (nowMs - effectiveSnapshot.fetchedAtMillis) >= weatherRefreshIntervalMs ||
            crossedSunBoundary ||
            isCachedFallbackRecheck

        if (
            hydratedSnapshot != null &&
            !isManualRefresh &&
            !isStale &&
            !hydratedSnapshot.usedCachedLocationFallback
        ) {
            ui.lastHandledWeatherRefreshTick = ui.weatherRefreshTick
            lastHandledWeatherScheduleTick = ui.weatherScheduleTick
            ui.lastWeatherFetchKey = configKey
            ui.weatherState = WeatherUiState.Loaded(hydratedSnapshot)
            val ageMins = ((nowMs - hydratedSnapshot.fetchedAtMillis) / 60_000L).coerceAtLeast(0L)
            LauncherLogger.d(
                "WeatherSync",
                "Using fresh cached weather snapshot (age=${ageMins}m), skipping reboot fetch"
            )
            return@LaunchedEffect
        }

        if (
            !isManualRefresh &&
            !isConfigChanged &&
            !isStale &&
            ui.weatherState is WeatherUiState.Loaded
        ) {
            lastHandledWeatherScheduleTick = ui.weatherScheduleTick
            return@LaunchedEffect
        }

        ui.lastHandledWeatherRefreshTick = ui.weatherRefreshTick
        lastHandledWeatherScheduleTick = ui.weatherScheduleTick

        val existingDeferred = activeWeatherDeferred
        val reuseInFlight = !isConfigChanged &&
            existingDeferred?.isActive == true &&
            activeWeatherKey == configKey
        val weatherDeferred = if (reuseInFlight && existingDeferred != null) {
            existingDeferred
        } else {
            if (activeWeatherKey != configKey) {
                activeWeatherDeferred?.cancel()
            }
            val fetchToken = activeWeatherToken + 1L
            activeWeatherToken = fetchToken
            val previousFetchKey = ui.lastWeatherFetchKey
            val isCoreConfigChanged = !isInitialBootFetch && !previousFetchKey.startsWith("$coreConfigKey|")
            val effectivePrevious = if (isCoreConfigChanged) null else effectiveSnapshot
            activeWeatherKey = configKey
            ui.lastWeatherFetchKey = configKey
            LauncherLogger.d(
                "WeatherSync",
                "Fetching weather provider=${settings.weatherProvider.storageKey} manual=$isManualRefresh cfgChanged=$isConfigChanged stale=$isStale sunBoundary=$crossedSunBoundary hasManualLoc=${settings.weatherManualLocation.isNotBlank()} hydratedCache=${hydratedSnapshot != null}"
            )
            ui.weatherState = WeatherUiState.Loading(previous = effectivePrevious)
            val created = weatherFetchScope.async {
                try {
                    val rawFetched = WeatherRepository.fetchCurrentWeather(
                        context = context,
                        apiKey = activeKey,
                        useFahrenheit = settings.weatherUseFahrenheit,
                        manualLocation = settings.weatherManualLocation,
                        previous = effectivePrevious,
                        forceFreshLocation = isManualRefresh || isCachedFallbackRecheck,
                        includeSunTimes = includeSunTimes,
                        provider = settings.weatherProvider,
                        includeForecastDetails = includeOwmForecast
                    )
                    val fetched = if (isManualRefresh && rawFetched is WeatherUiState.Error && rawFetched.isTransientNetworkError) {
                        rawFetched.copy(isTransientNetworkError = false)
                    } else {
                        rawFetched
                    }
                    if (isActive && activeWeatherToken == fetchToken) {
                        if (fetched is WeatherUiState.Loaded) {
                            weatherErrorRetryCount = 0
                            if (!fetched.snapshot.usedCachedLocationFallback) {
                                cachedLocationRecheckCount = 0
                            }
                        }
                        ui.weatherState = fetched
                        val weatherResultSummary = when (fetched) {
                            is WeatherUiState.Loaded -> "Loaded(unit=${fetched.snapshot.unitSymbol}, hasIcon=${fetched.snapshot.iconBitmap != null}, cachedLoc=${fetched.snapshot.usedCachedLocationFallback})"
                            is WeatherUiState.Error -> "Error(${fetched.message})"
                            WeatherUiState.MissingApiKey -> "MissingApiKey"
                            WeatherUiState.NeedsLocation -> "NeedsLocation"
                            is WeatherUiState.Loading -> "Loading"
                        }
                        LauncherLogger.d("WeatherSync", "Weather result: $weatherResultSummary")
                    }
                    fetched
                } finally {
                    if (activeWeatherToken == fetchToken) {
                        activeWeatherDeferred = null
                    }
                }
            }
            activeWeatherDeferred = created
            created
        }
        weatherDeferred.await()
    }

    var calendarScheduleTick by remember { mutableIntStateOf(0) }

    DisposableEffect(context, isActivityStarted, anyHomeWidgetNeedsCalendar, hasCalendarPermission) {
        if (!isActivityStarted || !anyHomeWidgetNeedsCalendar || !hasCalendarPermission) {
            return@DisposableEffect onDispose {}
        }
        val mainHandler = Handler(Looper.getMainLooper())
        val bumpRunnable = Runnable { calendarScheduleTick++ }
        val observer = object : ContentObserver(mainHandler) {
            override fun onChange(selfChange: Boolean) {
                mainHandler.removeCallbacks(bumpRunnable)
                mainHandler.postDelayed(bumpRunnable, 400L)
            }
        }
        val registered = runCatching {
            context.contentResolver.registerContentObserver(
                CalendarContract.Events.CONTENT_URI,
                true,
                observer
            )
            true
        }.getOrDefault(false)
        onDispose {
            mainHandler.removeCallbacks(bumpRunnable)
            if (registered) {
                runCatching { context.contentResolver.unregisterContentObserver(observer) }
            }
        }
    }

    LaunchedEffect(
        isActivityStarted,
        anyHomeWidgetNeedsCalendar,
        hasCalendarPermission,
        ui.upcomingCalendarEvents
    ) {
        if (!isActivityStarted || !isScreenInteractive() || !anyHomeWidgetNeedsCalendar || !hasCalendarPermission) {
            return@LaunchedEffect
        }
        val nowMs = System.currentTimeMillis()
        val earliestTimedEnd = ui.upcomingCalendarEvents
            .asSequence()
            .filterNot { it.allDay }
            .map { it.endMillis }
            .filter { it > nowMs }
            .minOrNull()
        val nowLdt = LocalDateTime.now()
        val untilMidnightMs = Duration.between(
            nowLdt,
            LocalDate.now().plusDays(1).atStartOfDay()
        ).toMillis().coerceAtLeast(1_000L)
        val untilEndMs = earliestTimedEnd?.let { (it - nowMs).coerceAtLeast(1_000L) }
        val waitMs = if (untilEndMs != null) minOf(untilEndMs, untilMidnightMs) else untilMidnightMs
        delay(waitMs + 500L)
        if (isActivityStarted && isScreenInteractive()) {
            calendarScheduleTick++
        }
    }

    LaunchedEffect(
        anyHomeWidgetNeedsCalendar,
        launcherState.settings.calendarEventCount,
        hasCalendarPermission,
        resumeTick,
        permissionTick,
        calendarScheduleTick
    ) {
        if (!anyHomeWidgetNeedsCalendar || !hasCalendarPermission) {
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

    val pendingPackageEvents = remember { LinkedHashMap<String, PendingPackageEvent>() }
    var packageChangeTick by remember { mutableIntStateOf(0) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val action = intent?.action ?: return
                val pkg = intent.data?.schemeSpecificPart.orEmpty()
                if (pkg == context.packageName) return
                if (
                    action == Intent.ACTION_PACKAGE_REMOVED &&
                    intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)
                ) {
                    return
                }
                if (pkg.isBlank()) {
                    ui.refreshTrigger++
                    ui.widgetPackageRefreshEpoch++
                    return
                }
                val incoming: PendingPackageEvent = when (action) {
                    Intent.ACTION_PACKAGE_ADDED -> PendingPackageEvent.Added
                    Intent.ACTION_PACKAGE_REMOVED -> PendingPackageEvent.Removed
                    Intent.ACTION_PACKAGE_CHANGED -> {
                        val changedComponents = intent.getStringArrayExtra(Intent.EXTRA_CHANGED_COMPONENT_NAME_LIST)
                            ?.filter { it.isNotBlank() }
                            ?.toSet()
                            ?.takeIf { it.isNotEmpty() }
                        PendingPackageEvent.Changed(changedComponents)
                    }
                    else -> return
                }
                synchronized(pendingPackageEvents) {
                    val existing = pendingPackageEvents[pkg]
                    pendingPackageEvents[pkg] = when {
                        existing == null -> incoming
                        incoming is PendingPackageEvent.Added -> PendingPackageEvent.Added
                        incoming is PendingPackageEvent.Removed -> PendingPackageEvent.Removed
                        existing is PendingPackageEvent.Added -> PendingPackageEvent.Added
                        existing is PendingPackageEvent.Removed -> PendingPackageEvent.Changed(null)
                        existing is PendingPackageEvent.Changed && incoming is PendingPackageEvent.Changed -> {
                            val merged = if (existing.components == null || incoming.components == null) {
                                null
                            } else {
                                existing.components + incoming.components
                            }
                            PendingPackageEvent.Changed(merged)
                        }
                        else -> incoming
                    }
                }
                packageChangeTick++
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

    LaunchedEffect(packageChangeTick) {
        if (packageChangeTick == 0) return@LaunchedEffect
        delay(150L)
        val batch = synchronized(pendingPackageEvents) {
            if (pendingPackageEvents.isEmpty()) {
                emptyMap()
            } else {
                LinkedHashMap(pendingPackageEvents).also { pendingPackageEvents.clear() }
            }
        }
        if (batch.isEmpty()) return@LaunchedEffect
        if (ui.allApps.isEmpty()) {
            ui.refreshTrigger++
            ui.widgetPackageRefreshEpoch++
            return@LaunchedEffect
        }

        fun hasWidgetForPackage(pkg: String): Boolean {
            val prefix = "$pkg/"
            return launcherState.pages.any { page ->
                page.items.any { it is HomeItem.Widget && it.providerComponent?.startsWith(prefix) == true }
            } || launcherState.folders.values.any { folder ->
                folder.widgets.any { it.providerComponent?.startsWith(prefix) == true }
            } || launcherState.smartHubWidgets.any { hw ->
                hw.slots.any { it.providerComponent?.startsWith(prefix) == true }
            } || launcherState.pinnedShortcuts.values.any { sc ->
                sc.popupWidgetProvider?.startsWith(prefix) == true
            }
        }

        var currentApps = ui.allApps
        var anyAppsChanged = false
        var shouldRefreshWidgets = false
        val updatedPackages = HashSet<String>()

        for ((pkg, event) in batch) {
            val existingForPkg = currentApps.filter { it.packageName == pkg }
            when (event) {
                PendingPackageEvent.Removed -> {
                    AppRepository.evictPackageCache(pkg)
                    updatedPackages.add(pkg)
                    shouldRefreshWidgets = true
                    if (existingForPkg.isNotEmpty()) {
                        currentApps = currentApps.filterNot { it.packageName == pkg }
                        anyAppsChanged = true
                    }
                    LauncherLogger.d(
                        "LauncherData",
                        "PACKAGE_REMOVED evicted pkg=$pkg (removed ${existingForPkg.size} launcher activities)"
                    )
                }
                PendingPackageEvent.Added -> {
                    val reloadedForPkg = AppRepository.loadLaunchableAppsForPackage(
                        context = context,
                        packageName = pkg,
                        iconShape = launcherState.settings.iconShape,
                        reshapeLegacyIcons = launcherState.settings.reshapeLegacyIcons,
                        normalizeIconSizes = launcherState.settings.normalizeIconSizes,
                        changedComponents = null,
                        existingPackageApps = existingForPkg
                    )
                    updatedPackages.add(pkg)
                    shouldRefreshWidgets = true
                    if (reloadedForPkg != null && (existingForPkg.isNotEmpty() || reloadedForPkg.isNotEmpty())) {
                        currentApps = (currentApps.filterNot { it.packageName == pkg } + reloadedForPkg)
                            .sortedBy { it.label.lowercase() }
                        anyAppsChanged = true
                    }
                    LauncherLogger.d(
                        "LauncherData",
                        "PACKAGE_ADDED reloaded pkg=$pkg (${reloadedForPkg?.size ?: 0} launcher activities)"
                    )
                }
                is PendingPackageEvent.Changed -> {
                    val reloadedForPkg = AppRepository.loadLaunchableAppsForPackage(
                        context = context,
                        packageName = pkg,
                        iconShape = launcherState.settings.iconShape,
                        reshapeLegacyIcons = launcherState.settings.reshapeLegacyIcons,
                        normalizeIconSizes = launcherState.settings.normalizeIconSizes,
                        changedComponents = event.components,
                        existingPackageApps = existingForPkg
                    )
                    if (reloadedForPkg != null) {
                        updatedPackages.add(pkg)
                        shouldRefreshWidgets = true
                        if (existingForPkg.isNotEmpty() || reloadedForPkg.isNotEmpty()) {
                            currentApps = (currentApps.filterNot { it.packageName == pkg } + reloadedForPkg)
                                .sortedBy { it.label.lowercase() }
                            anyAppsChanged = true
                        }
                        LauncherLogger.d(
                            "LauncherData",
                            "PACKAGE_CHANGED reloaded pkg=$pkg (${reloadedForPkg.size} launcher activities)"
                        )
                    } else if (event.components == null || hasWidgetForPackage(pkg)) {
                        shouldRefreshWidgets = true
                    }
                }
            }
        }

        if (anyAppsChanged) {
            ui.allApps = currentApps
            stateHolder.reconcileInstalledApps(currentApps)
        }
        if (updatedPackages.isNotEmpty() && launcherState.pinnedShortcuts.values.any { it.packageName in updatedPackages }) {
            ui.shortcutIcons = AppRepository.loadPinnedShortcutIcons(
                context = context,
                shortcuts = launcherState.pinnedShortcuts,
                iconShape = launcherState.settings.iconShape,
                reshapeLegacyIcons = launcherState.settings.reshapeLegacyIcons,
                normalizeIconSizes = launcherState.settings.normalizeIconSizes
            )
        }
        if (shouldRefreshWidgets) {
            ui.widgetPackageRefreshEpoch++
        }
    }

    LaunchedEffect(
        ui.refreshTrigger,
        launcherState.settings.iconShape,
        launcherState.settings.reshapeLegacyIcons,
        launcherState.settings.normalizeIconSizes
    ) {
        if (ui.refreshTrigger > 0) {
            delay(150L)
        }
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
        permissionTick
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
        ui.widgetPackageRefreshEpoch,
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

    LaunchedEffect(ui.appMenuTarget?.app?.key) {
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
                val createSc = AppRepository.loadCreateShortcutsForPackage(
                    context = context,
                    packageName = target.app.packageName,
                    iconShape = launcherState.settings.iconShape,
                    reshapeLegacyIcons = launcherState.settings.reshapeLegacyIcons,
                    normalizeIconSizes = launcherState.settings.normalizeIconSizes
                )
                val w = WidgetRepository.loadWidgetsForPackage(context, appWidgetManager, target.app.packageName)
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


