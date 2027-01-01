package com.anu.launcher
import com.anu.launcher.core.runQuietly

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.anu.launcher.data.CalendarRepository
import com.anu.launcher.data.WeatherRepository
import com.anu.launcher.data.WeatherUiState
import androidx.compose.runtime.mutableIntStateOf
import com.anu.launcher.data.LauncherStateHolder
import kotlinx.coroutines.delay
import com.anu.launcher.core.LauncherLogger
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.isActive
import com.anu.launcher.core.SharedMainHandler

private class WeatherSyncRuntimeState {
    var errorRetryCount: Int = 0
    var cachedLocationRecheckCount: Int = 0
    var lastHandledScheduleTick: Int = 0
    var activeDeferred: Deferred<WeatherUiState>? = null
    var activeKey: Any? = null
    var activeToken: Long = 0L
}

@Composable
internal fun LauncherWeatherSyncEffects(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    isActivityStarted: Boolean,
    resumeTick: Int,
    hasLocationPermission: Boolean,
    isScreenInteractive: () -> Boolean
) {
    val context = LocalContext.current
    val weatherSlice = stateHolder.weatherEffectsSlice
    val anyHomeWidgetNeedsWeather = weatherSlice.anyHomeWidgetNeedsWeather

    val weatherRefreshIntervalMs = WeatherRepository.refreshIntervalMillis(
        weatherSlice.updateIntervalMinutes
    )
    val sunEventBufferMs = 60_000L

    val weatherRuntime = remember { WeatherSyncRuntimeState() }

    // Schedule automatic weather refresh on the configured interval (measured from last fetch,
    // including manual refreshes), 1 minute after sunrise/sunset to flip day/night icons,
    // and bounded backoff retries after boot-time transient errors or cached-location fallbacks.
    // Strictly pauses when the activity is stopped or the screen is off.
    LaunchedEffect(
        isActivityStarted,
        anyHomeWidgetNeedsWeather,
        weatherSlice.provider,
        weatherSlice.activeApiKey,
        weatherSlice.manualLocation,
        hasLocationPermission,
        weatherRefreshIntervalMs,
        ui.weatherState
    ) {
        if (!isActivityStarted || !isScreenInteractive() || !anyHomeWidgetNeedsWeather) {
            return@LaunchedEffect
        }
        if (weatherSlice.provider.requiresApiKey && weatherSlice.activeApiKey.isBlank()) return@LaunchedEffect
        if (weatherSlice.manualLocation.isBlank() && !hasLocationPermission) return@LaunchedEffect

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

                val isCachedRecheck = loaded.usedCachedLocationFallback && weatherRuntime.cachedLocationRecheckCount < 2
                var wokeForCachedRecheck = false
                if (isCachedRecheck) {
                    val recheckDelay = if (weatherRuntime.cachedLocationRecheckCount == 0) 30_000L else 90_000L
                    if (recheckDelay < remaining) {
                        remaining = recheckDelay
                        wokeForCachedRecheck = true
                    }
                }

                delay(remaining)
                if (isActivityStarted && isScreenInteractive()) {
                    if (wokeForCachedRecheck) {
                        weatherRuntime.cachedLocationRecheckCount++
                    }
                    ui.weatherScheduleTick++
                }
            }
            is WeatherUiState.Error -> {
                if (!WeatherRepository.isNetworkAvailable(context)) {
                    return@LaunchedEffect
                }
                val retryDelaysMs = longArrayOf(15_000L, 35_000L, 75_000L, 180_000L)
                val attempt = weatherRuntime.errorRetryCount
                val retryDelayMs = if (attempt < retryDelaysMs.size) {
                    retryDelaysMs[attempt]
                } else {
                    weatherRefreshIntervalMs
                }
                delay(retryDelayMs)
                if (isActivityStarted && isScreenInteractive()) {
                    if (attempt < retryDelaysMs.size) {
                        weatherRuntime.errorRetryCount = attempt + 1
                    }
                    ui.weatherScheduleTick++
                }
            }
            else -> return@LaunchedEffect
        }
    }

    // Automatically retry weather once internet connectivity becomes validated after an offline error
    val weatherAppCtx = remember(context) { context.applicationContext }
    val isWeatherInError = ui.weatherState is WeatherUiState.Error
    DisposableEffect(
        weatherAppCtx,
        isActivityStarted,
        anyHomeWidgetNeedsWeather,
        isWeatherInError
    ) {
        if (!isActivityStarted || !anyHomeWidgetNeedsWeather || !isWeatherInError) {
            return@DisposableEffect onDispose {}
        }
        val cm = weatherAppCtx.getSystemService(ConnectivityManager::class.java)
            ?: return@DisposableEffect onDispose {}
        val retryRunnable = Runnable {
            if (isActivityStarted && isScreenInteractive() && ui.weatherState is WeatherUiState.Error) {
                weatherRuntime.errorRetryCount = 0
                ui.weatherScheduleTick++
            }
        }
        val networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                val online = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                if (!online) return
                SharedMainHandler.removeCallbacks(retryRunnable)
                SharedMainHandler.postDelayed(retryRunnable, 250L)
            }
        }
        val registered = runCatching {
            cm.registerDefaultNetworkCallback(networkCallback)
            true
        }.getOrDefault(false)
        onDispose {
            SharedMainHandler.removeCallbacks(retryRunnable)
            if (registered) {
                runQuietly { cm.unregisterNetworkCallback(networkCallback) }
            }
        }
    }

    // Event-driven recovery when device location providers are re-enabled while weather is
    // in error or relying on a cached location fallback (avoids waiting on fixed retry timers).
    val isUsingCachedLocationFallback =
        (ui.weatherState as? WeatherUiState.Loaded)?.snapshot?.usedCachedLocationFallback == true
    val shouldWatchLocationProviders =
        isActivityStarted &&
            anyHomeWidgetNeedsWeather &&
            weatherSlice.manualLocation.isBlank() &&
            hasLocationPermission &&
            (isWeatherInError || isUsingCachedLocationFallback)
    DisposableEffect(weatherAppCtx, shouldWatchLocationProviders) {
        if (!shouldWatchLocationProviders) {
            return@DisposableEffect onDispose {}
        }
        val lm = weatherAppCtx.getSystemService(LocationManager::class.java)
            ?: return@DisposableEffect onDispose {}
        val locationRetryRunnable = Runnable {
            val locationEnabled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching { lm.isLocationEnabled }.getOrDefault(false)
            } else {
                runCatching {
                    lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) ||
                        lm.isProviderEnabled(LocationManager.GPS_PROVIDER)
                }.getOrDefault(false)
            }
            if (locationEnabled && isActivityStarted && isScreenInteractive()) {
                weatherRuntime.errorRetryCount = 0
                weatherRuntime.cachedLocationRecheckCount = 0
                ui.weatherScheduleTick++
            }
        }
        val providerReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action != LocationManager.PROVIDERS_CHANGED_ACTION) return
                SharedMainHandler.removeCallbacks(locationRetryRunnable)
                SharedMainHandler.postDelayed(locationRetryRunnable, 400L)
            }
        }
        val registered = runCatching {
            ContextCompat.registerReceiver(
                weatherAppCtx,
                providerReceiver,
                IntentFilter(LocationManager.PROVIDERS_CHANGED_ACTION),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            true
        }.getOrDefault(false)
        onDispose {
            SharedMainHandler.removeCallbacks(locationRetryRunnable)
            if (registered) {
                runQuietly { weatherAppCtx.unregisterReceiver(providerReceiver) }
            }
        }
    }

    val includeSunTimes = weatherSlice.includeSunTimes

    val weatherFetchScope = rememberCoroutineScope()
    DisposableEffect(weatherRuntime) {
        onDispose {
            weatherRuntime.activeDeferred?.cancel()
            weatherRuntime.activeDeferred = null
        }
    }
    LaunchedEffect(anyHomeWidgetNeedsWeather) {
        if (!anyHomeWidgetNeedsWeather) {
            weatherRuntime.activeDeferred?.cancel()
            weatherRuntime.activeDeferred = null
            weatherRuntime.activeKey = null
            WeatherRepository.cancelInFlightFetches()
        }
    }
    LaunchedEffect(
        isActivityStarted,
        weatherSlice,
        weatherRefreshIntervalMs,
        hasLocationPermission,
        ui.weatherRefreshTick,
        ui.weatherScheduleTick,
        resumeTick
    ) {
        if (!isActivityStarted || !isScreenInteractive() || !anyHomeWidgetNeedsWeather) {
            return@LaunchedEffect
        }

        val provider = weatherSlice.provider
        val activeKey = weatherSlice.activeApiKey
        val includeDailySummary = weatherSlice.includeDailySummary
        val coreConfigKey = "${provider.storageKey}|$activeKey|${weatherSlice.useFahrenheit}|${weatherSlice.manualLocation}|$hasLocationPermission"
        val configKey = "$coreConfigKey|$includeSunTimes|$includeDailySummary"
        val prevSnapshot = when (val cur = ui.weatherState) {
            is WeatherUiState.Loaded -> cur.snapshot
            is WeatherUiState.Error -> cur.previous
            is WeatherUiState.Loading -> cur.previous
            else -> null
        }

        val nowMs = System.currentTimeMillis()
        val isManualRefresh = ui.weatherRefreshTick != ui.lastHandledWeatherRefreshTick
        val isScheduledRefresh = ui.weatherScheduleTick != weatherRuntime.lastHandledScheduleTick
        val isInitialBootFetch = ui.lastWeatherFetchKey.isEmpty()
        val isConfigChanged = configKey != ui.lastWeatherFetchKey
        if (isManualRefresh || isConfigChanged) {
            weatherRuntime.errorRetryCount = 0
            weatherRuntime.cachedLocationRecheckCount = 0
        }

        if (provider.requiresApiKey && activeKey.isBlank()) {
            ui.lastHandledWeatherRefreshTick = ui.weatherRefreshTick
            weatherRuntime.lastHandledScheduleTick = ui.weatherScheduleTick
            weatherRuntime.activeDeferred?.cancel()
            weatherRuntime.activeDeferred = null
            weatherRuntime.activeToken++
            ui.lastWeatherFetchKey = configKey
            ui.weatherState = WeatherUiState.MissingApiKey
            return@LaunchedEffect
        }

        if (weatherSlice.manualLocation.isBlank() && !hasLocationPermission) {
            ui.lastHandledWeatherRefreshTick = ui.weatherRefreshTick
            weatherRuntime.lastHandledScheduleTick = ui.weatherScheduleTick
            weatherRuntime.activeDeferred?.cancel()
            weatherRuntime.activeDeferred = null
            weatherRuntime.activeToken++
            ui.lastWeatherFetchKey = configKey
            ui.weatherState = WeatherUiState.NeedsLocation
            return@LaunchedEffect
        }

        val inFlightSameConfig = weatherRuntime.activeDeferred?.isActive == true && weatherRuntime.activeKey == configKey
        val hydratedSnapshot = if (prevSnapshot == null && isInitialBootFetch && !inFlightSameConfig) {
            WeatherRepository.loadCachedSnapshot(
                context = context.applicationContext,
                provider = provider,
                useFahrenheit = weatherSlice.useFahrenheit,
                manualLocation = weatherSlice.manualLocation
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
            weatherRuntime.lastHandledScheduleTick = ui.weatherScheduleTick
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
            weatherRuntime.lastHandledScheduleTick = ui.weatherScheduleTick
            return@LaunchedEffect
        }

        ui.lastHandledWeatherRefreshTick = ui.weatherRefreshTick
        weatherRuntime.lastHandledScheduleTick = ui.weatherScheduleTick

        val existingDeferred = weatherRuntime.activeDeferred
        val reuseInFlight = !isManualRefresh &&
            !isConfigChanged &&
            existingDeferred?.isActive == true &&
            weatherRuntime.activeKey == configKey
        val weatherDeferred = if (reuseInFlight) {
            existingDeferred
        } else {
            if (weatherRuntime.activeKey != configKey) {
                weatherRuntime.activeDeferred?.cancel()
            }
            val fetchToken = weatherRuntime.activeToken + 1L
            weatherRuntime.activeToken = fetchToken
            val previousFetchKey = ui.lastWeatherFetchKey
            val isCoreConfigChanged = !isInitialBootFetch && !previousFetchKey.startsWith("$coreConfigKey|")
            val effectivePrevious = if (isCoreConfigChanged) null else effectiveSnapshot
            weatherRuntime.activeKey = configKey
            ui.lastWeatherFetchKey = configKey
            LauncherLogger.d(
                "WeatherSync",
                "Fetching weather manual=$isManualRefresh cfgChanged=$isConfigChanged stale=$isStale sunBoundary=$crossedSunBoundary hasManualLoc=${weatherSlice.manualLocation.isNotBlank()} hydratedCache=${hydratedSnapshot != null}"
            )
            ui.weatherState = WeatherUiState.Loading(previous = effectivePrevious)
            val created = weatherFetchScope.async {
                try {
                    val rawFetched = WeatherRepository.fetchCurrentWeather(
                        context = context.applicationContext,
                        provider = provider,
                        apiKey = activeKey,
                        useFahrenheit = weatherSlice.useFahrenheit,
                        manualLocation = weatherSlice.manualLocation,
                        previous = effectivePrevious,
                        forceFreshLocation = isManualRefresh || isCachedFallbackRecheck,
                        includeSunTimes = includeSunTimes,
                        includeDailySummary = includeDailySummary
                    )
                    val fetched = if (isManualRefresh && rawFetched is WeatherUiState.Error && rawFetched.isTransientNetworkError) {
                        rawFetched.copy(isTransientNetworkError = false)
                    } else {
                        rawFetched
                    }
                    if (isActive && weatherRuntime.activeToken == fetchToken) {
                        if (fetched is WeatherUiState.Loaded) {
                            weatherRuntime.errorRetryCount = 0
                            if (!fetched.snapshot.usedCachedLocationFallback) {
                                weatherRuntime.cachedLocationRecheckCount = 0
                            }
                        }
                        ui.weatherState = fetched
                        val weatherResultSummary = when (fetched) {
                            is WeatherUiState.Loaded -> "Loaded(unit=${fetched.snapshot.unitSymbol}, cond=${fetched.snapshot.conditionType ?: fetched.snapshot.conditionText}, cachedLoc=${fetched.snapshot.usedCachedLocationFallback})"
                            is WeatherUiState.Error -> "Error(${fetched.message})"
                            WeatherUiState.MissingApiKey -> "MissingApiKey"
                            WeatherUiState.NeedsLocation -> "NeedsLocation"
                            is WeatherUiState.Loading -> "Loading"
                        }
                        LauncherLogger.d("WeatherSync", "Weather result: $weatherResultSummary")
                    }
                    fetched
                } finally {
                    if (weatherRuntime.activeToken == fetchToken) {
                        weatherRuntime.activeDeferred = null
                    }
                }
            }
            weatherRuntime.activeDeferred = created
            created
        }
        weatherDeferred.await()
    }
}

@Composable
internal fun LauncherCalendarSyncEffects(
    ui: LauncherUiState,
    stateHolder: LauncherStateHolder,
    isActivityStarted: Boolean,
    resumeTick: Int,
    systemTimeChangeTick: Int = 0,
    permissionTick: Int,
    hasCalendarPermission: Boolean,
    isScreenInteractive: () -> Boolean
) {
    val context = LocalContext.current
    val calendarSlice = stateHolder.calendarEffectsSlice
    val anyHomeWidgetNeedsCalendar = calendarSlice.anyHomeWidgetNeedsCalendar
    var calendarScheduleTick by remember { mutableIntStateOf(0) }

    val appCtx = context.applicationContext
    DisposableEffect(appCtx, isActivityStarted, anyHomeWidgetNeedsCalendar, hasCalendarPermission) {
        if (!isActivityStarted || !anyHomeWidgetNeedsCalendar || !hasCalendarPermission) {
            return@DisposableEffect onDispose {}
        }
        val resolver = appCtx.contentResolver
        val bumpRunnable = Runnable { calendarScheduleTick++ }
        val observer = object : ContentObserver(SharedMainHandler) {
            override fun onChange(selfChange: Boolean) {
                SharedMainHandler.removeCallbacks(bumpRunnable)
                SharedMainHandler.postDelayed(bumpRunnable, 400L)
            }
        }
        val registered = runCatching {
            resolver.registerContentObserver(
                CalendarContract.CONTENT_URI,
                true,
                observer
            )
            true
        }.getOrDefault(false)
        onDispose {
            SharedMainHandler.removeCallbacks(bumpRunnable)
            if (registered) {
                runQuietly { resolver.unregisterContentObserver(observer) }
            }
        }
    }

    LaunchedEffect(
        isActivityStarted,
        anyHomeWidgetNeedsCalendar,
        hasCalendarPermission,
        ui.upcomingCalendarEvents,
        ui.calendarBoundaryTick,
        systemTimeChangeTick
    ) {
        if (!isActivityStarted || !isScreenInteractive() || !anyHomeWidgetNeedsCalendar) {
            return@LaunchedEffect
        }
        val nowMs = System.currentTimeMillis()
        val earliestTimedStart = if (hasCalendarPermission) {
            ui.upcomingCalendarEvents
                .asSequence()
                .filterNot { it.allDay }
                .map { it.beginMillis }
                .filter { it > nowMs }
                .minOrNull()
        } else {
            null
        }
        val earliestTimedEnd = if (hasCalendarPermission) {
            ui.upcomingCalendarEvents
                .asSequence()
                .filterNot { it.allDay }
                .map { it.endMillis }
                .filter { it > nowMs }
                .minOrNull()
        } else {
            null
        }
        val zone = java.time.ZoneId.systemDefault()
        val nextMidnightMs = java.time.Instant.ofEpochMilli(nowMs)
            .atZone(zone)
            .toLocalDate()
            .plusDays(1)
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
        val nextReloadBoundaryMs = listOfNotNull(earliestTimedEnd, nextMidnightMs)
            .filter { it > nowMs }
            .minOrNull()
        val nextWakeMs = listOfNotNull(earliestTimedStart, nextReloadBoundaryMs)
            .filter { it > nowMs }
            .minOrNull() ?: return@LaunchedEffect
        val waitMs = (nextWakeMs - nowMs).coerceAtLeast(1_000L)
        delay(waitMs + 500L)
        if (isActivityStarted && isScreenInteractive()) {
            ui.calendarBoundaryTick++
            if (nextReloadBoundaryMs != null && nextWakeMs >= nextReloadBoundaryMs) {
                calendarScheduleTick++
            }
        }
    }

    LaunchedEffect(
        calendarSlice,
        hasCalendarPermission,
        isActivityStarted,
        resumeTick,
        permissionTick,
        calendarScheduleTick,
        systemTimeChangeTick
    ) {
        if (!calendarSlice.anyHomeWidgetNeedsCalendar || !hasCalendarPermission) {
            ui.upcomingCalendarEvents = emptyList()
            ui.calendarBoundaryTick++
            return@LaunchedEffect
        }
        if (!isActivityStarted) return@LaunchedEffect
        ui.upcomingCalendarEvents = CalendarRepository.loadUpcomingEvents(
            context = context.applicationContext,
            limit = calendarSlice.eventCount
        )
        ui.calendarBoundaryTick++
    }
}


