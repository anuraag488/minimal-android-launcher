package com.anu.launcher.data
import com.anu.launcher.core.LauncherLogger
import com.anu.launcher.core.AppCoroutineScopes

import kotlin.math.roundToInt

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.text.format.DateFormat
import androidx.core.content.ContextCompat
import com.anu.launcher.model.WeatherProviderOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.abs
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

data class WeatherSnapshot(
    val temperatureDegrees: Double,
    val feelsLikeDegrees: Double?,
    val maxTempDegrees: Double?,
    val minTempDegrees: Double?,
    val unitSymbol: String,
    val conditionText: String,
    val conditionType: String? = null,
    val isDaytime: Boolean? = null,
    val humidityPercent: Int?,
    val rainProbabilityPercent: Int?,
    val windSpeedText: String?,
    val sunriseTimeText: String? = null,
    val sunsetTimeText: String? = null,
    val sunriseEpochMillis: Long? = null,
    val sunsetEpochMillis: Long? = null,
    val locationName: String,
    val latitude: Double,
    val longitude: Double,
    val fetchedAtMillis: Long,
    val usedCachedLocationFallback: Boolean = false
)

sealed interface WeatherUiState {
    data object MissingApiKey : WeatherUiState
    data object NeedsLocation : WeatherUiState
    data class Loading(val previous: WeatherSnapshot? = null) : WeatherUiState
    data class Loaded(val snapshot: WeatherSnapshot) : WeatherUiState
    data class Error(
        val message: String,
        val previous: WeatherSnapshot? = null,
        val isTransientNetworkError: Boolean = false
    ) : WeatherUiState
}

@Serializable
private data class CachedWeatherSnapshotPayload(
    val providerKey: String = "google",
    val useFahrenheit: Boolean,
    val manualLocation: String = "",
    val temperatureDegrees: Double,
    val feelsLikeDegrees: Double? = null,
    val maxTempDegrees: Double? = null,
    val minTempDegrees: Double? = null,
    val unitSymbol: String = "",
    val conditionText: String = "",
    val conditionType: String? = null,
    val isDaytime: Boolean? = null,
    val humidityPercent: Int? = null,
    val rainProbabilityPercent: Int? = null,
    val windSpeedText: String? = null,
    val sunriseTimeText: String? = null,
    val sunsetTimeText: String? = null,
    val sunriseEpochMillis: Long? = null,
    val sunsetEpochMillis: Long? = null,
    val locationName: String = "",
    val latitude: Double,
    val longitude: Double,
    val fetchedAtMillis: Long,
    val usedCachedLocationFallback: Boolean = false
)

@Serializable
private data class GoogleWeatherErrorEnvelope(val error: GoogleWeatherErrorDetail? = null)

@Serializable
private data class GoogleWeatherErrorDetail(val message: String? = null)

@Serializable
private data class GoogleWeatherDegreesDto(val degrees: Double? = null)

@Serializable
private data class GoogleWeatherDescriptionDto(val text: String? = null)

@Serializable
private data class GoogleWeatherConditionDto(
    val description: GoogleWeatherDescriptionDto? = null,
    val type: String? = null
)

@Serializable
private data class GoogleWeatherProbDto(val percent: Int? = null)

@Serializable
private data class GoogleWeatherPrecipDto(val probability: GoogleWeatherProbDto? = null)

@Serializable
private data class GoogleWeatherHistoryDto(
    val maxTemperature: GoogleWeatherDegreesDto? = null,
    val minTemperature: GoogleWeatherDegreesDto? = null
)

@Serializable
private data class GoogleWeatherWindSpeedDto(val value: Double? = null, val unit: String? = null)

@Serializable
private data class GoogleWeatherWindDto(val speed: GoogleWeatherWindSpeedDto? = null)

@Serializable
private data class GoogleCurrentConditionsResponse(
    val isDaytime: Boolean? = null,
    val temperature: GoogleWeatherDegreesDto? = null,
    val feelsLikeTemperature: GoogleWeatherDegreesDto? = null,
    val weatherCondition: GoogleWeatherConditionDto? = null,
    val relativeHumidity: Int? = null,
    val precipitation: GoogleWeatherPrecipDto? = null,
    val currentConditionsHistory: GoogleWeatherHistoryDto? = null,
    val wind: GoogleWeatherWindDto? = null
)

@Serializable
private data class GoogleSunEventsDto(val sunriseTime: String? = null, val sunsetTime: String? = null)

@Serializable
private data class GoogleForecastDayDto(val sunEvents: GoogleSunEventsDto? = null)

@Serializable
private data class GoogleForecastResponse(val forecastDays: List<GoogleForecastDayDto> = emptyList())

@Serializable
private data class OpenMeteoCurrentDto(
    val temperature_2m: Double? = null,
    val relative_humidity_2m: Double? = null,
    val apparent_temperature: Double? = null,
    val is_day: Int? = null,
    val weather_code: Int? = null,
    val wind_speed_10m: Double? = null
)

@Serializable
private data class OpenMeteoDailyDto(
    val temperature_2m_max: List<Double?> = emptyList(),
    val temperature_2m_min: List<Double?> = emptyList(),
    val precipitation_probability_max: List<Double?> = emptyList(),
    val sunrise: List<Long?> = emptyList(),
    val sunset: List<Long?> = emptyList()
)

@Serializable
private data class OpenMeteoForecastResponse(
    val error: Boolean = false,
    val reason: String? = null,
    val current: OpenMeteoCurrentDto? = null,
    val daily: OpenMeteoDailyDto? = null
)

@Serializable
private data class OwmErrorEnvelope(
    val message: String? = null
)

@Serializable
private data class OwmWeatherConditionDto(
    val id: Int? = null,
    val main: String? = null,
    val description: String? = null,
    val icon: String? = null
)

@Serializable
private data class OwmCurrentDataItemDto(
    val dt: Long? = null,
    val sunrise: Long? = null,
    val sunset: Long? = null,
    val temp: Double? = null,
    val feels_like: Double? = null,
    val humidity: Double? = null,
    val wind_speed: Double? = null,
    val weather: List<OwmWeatherConditionDto> = emptyList()
)

@Serializable
private data class OwmOneCallCurrentResponse(
    val data: List<OwmCurrentDataItemDto> = emptyList()
)

@Serializable
private data class OwmDailyTempDto(
    val min: Double? = null,
    val max: Double? = null
)

@Serializable
private data class OwmDailyDataItemDto(
    val dt: Long? = null,
    val sunrise: Long? = null,
    val sunset: Long? = null,
    val temp: OwmDailyTempDto? = null,
    val pop: Double? = null
)

@Serializable
private data class OwmOneCallDailyResponse(
    val data: List<OwmDailyDataItemDto> = emptyList()
)






object WeatherRepository {

    private const val TAG = "WeatherRepository"
    private const val SNAPSHOT_PREFS_NAME = "weather_snapshot_cache"
    private const val KEY_SNAPSHOT_JSON = "snapshot_json"
    private const val CACHED_SNAPSHOT_MAX_AGE_MS = 24L * 60L * 60L * 1000L // 24 hours
    private const val MAX_HTTP_RESPONSE_BYTES = 512 * 1024
    private val snapshotCacheLock = Any()

    private data class WeatherFetchKey(
        val provider: WeatherProviderOption,
        val apiKey: String,
        val useFahrenheit: Boolean,
        val manualLocation: String,
        val includeSunTimes: Boolean,
        val includeDailySummary: Boolean,
        val forceFreshLocation: Boolean
    )

    private val fetchScope get() = AppCoroutineScopes.io
    private val inFlightLock = Any()
    private val inFlightFetches = HashMap<WeatherFetchKey, Deferred<WeatherUiState>>()

    private data class CachedSunEvents(
        val sunriseText: String? = null,
        val sunsetText: String? = null,
        val sunriseEpochMillis: Long? = null,
        val sunsetEpochMillis: Long? = null
    )

    private data class CachedSunEntry(
        val cacheKey: String,
        val events: CachedSunEvents
    )

    private data class CachedOwmDailySummary(
        val maxTempDegrees: Double? = null,
        val minTempDegrees: Double? = null,
        val rainProbabilityPercent: Int? = null
    )

    private data class CachedOwmDailyEntry(
        val cacheKey: String,
        val summary: CachedOwmDailySummary
    )

    @Volatile
    private var cachedSunEntry: CachedSunEntry? = null

    @Volatile
    private var cachedOwmDailyEntry: CachedOwmDailyEntry? = null



    fun clearMemoryCaches() {
        WeatherGeocoder.clearMemoryCaches()
        cachedSunEntry = null
        cachedOwmDailyEntry = null
        WeatherForecastRepository.clearMemoryCache()
    }

    private inline fun executeWeatherFetch(
        apiKeyToRedact: String,
        previous: WeatherSnapshot?,
        fallbackErrorMessage: String,
        block: () -> WeatherUiState
    ): WeatherUiState = try {
        block()
    } catch (t: Throwable) {
        if (t is CancellationException) throw t
        val isTransient = isTransientNetworkThrowable(t)
        WeatherUiState.Error(
            message = if (isTransient) {
                "No internet connection"
            } else {
                sanitizeErrorMessage(t.localizedMessage, apiKeyToRedact) ?: fallbackErrorMessage
            },
            previous = previous,
            isTransientNetworkError = isTransient
        )
    }

    fun cancelInFlightFetches() {
        val toCancel = synchronized(inFlightLock) {
            val matching = ArrayList(inFlightFetches.values)
            inFlightFetches.clear()
            matching
        }
        toCancel.forEach { it.cancel() }
    }

    private val SECRET_QUERY_PARAM_REGEX = Regex(
        "([?&](?:key|appid|api_key)=)[^&\\s]+",
        RegexOption.IGNORE_CASE
    )

    internal fun sanitizeErrorMessage(raw: String?, apiKey: String): String? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null
        var cleaned = SECRET_QUERY_PARAM_REGEX.replace(text, "$1<redacted>")
        if (apiKey.isNotBlank() && cleaned.contains(apiKey)) {
            cleaned = cleaned.replace(apiKey, "<redacted>")
        }
        return cleaned.takeIf { it.isNotBlank() }
    }

    internal data class HttpResponse(
        val code: Int,
        val body: String
    )

    private fun readStreamBounded(stream: InputStream, maxBytes: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val read = stream.read(buf)
            if (read < 0) break
            total += read
            if (total > maxBytes) return null
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }

    internal fun httpGet(
        urlStr: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int,
        headers: Map<String, String> = emptyMap()
    ): HttpResponse {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                setRequestProperty("Accept", "application/json")
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val bytes = stream?.use { readStreamBounded(it, MAX_HTTP_RESPONSE_BYTES) }
            if (stream != null && bytes == null) {
                throw IOException("HTTP response exceeded $MAX_HTTP_RESPONSE_BYTES bytes")
            }
            val body = bytes?.toString(Charsets.UTF_8).orEmpty()
            HttpResponse(code = code, body = body)
        } finally {
            connection?.disconnect()
        }
    }

    private fun isSameWeatherDayAndLocation(
        previous: WeatherSnapshot?,
        coords: ResolvedCoordinates
    ): Boolean {
        if (previous == null) return false
        if (abs(previous.latitude - coords.latitude) > 0.15 || abs(previous.longitude - coords.longitude) > 0.15) {
            return false
        }
        val zone = ZoneId.systemDefault()
        val prevDate = Instant.ofEpochMilli(previous.fetchedAtMillis).atZone(zone).toLocalDate()
        return prevDate == LocalDate.now(zone)
    }

    fun refreshIntervalMillis(minutes: Int): Long =
        minutes.coerceIn(15, 360).toLong() * 60L * 1000L

    suspend fun loadCachedSnapshot(
        context: Context,
        provider: WeatherProviderOption = WeatherProviderOption.GOOGLE,
        useFahrenheit: Boolean,
        manualLocation: String,
        maxAgeMs: Long = CACHED_SNAPSHOT_MAX_AGE_MS
    ): WeatherSnapshot? = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val rawJson = synchronized(snapshotCacheLock) {
            runCatching {
                appCtx
                    .getSharedPreferences(SNAPSHOT_PREFS_NAME, Context.MODE_PRIVATE)
                    .getString(KEY_SNAPSHOT_JSON, null)
            }.getOrNull()
        } ?: return@withContext null

        runCatching {
            val cached = LauncherJson.decodeFromString<CachedWeatherSnapshotPayload>(rawJson)
            if (cached.providerKey != provider.storageKey) return@runCatching null
            if (cached.useFahrenheit != useFahrenheit) return@runCatching null
            if (!cached.manualLocation.trim().equals(manualLocation.trim(), ignoreCase = true)) {
                return@runCatching null
            }
            val ageMs = System.currentTimeMillis() - cached.fetchedAtMillis
            if (cached.fetchedAtMillis <= 0L || ageMs !in 0L..maxAgeMs) return@runCatching null
            if (!cached.temperatureDegrees.isFinite() || !cached.latitude.isFinite() || !cached.longitude.isFinite()) {
                return@runCatching null
            }

            val is24h = DateFormat.is24HourFormat(appCtx)
            val sunriseText = cached.sunriseEpochMillis?.let { formatInstantLocalTime(Instant.ofEpochMilli(it), is24h) }
                ?: cached.sunriseTimeText?.takeIf { it.isNotBlank() }
            val sunsetText = cached.sunsetEpochMillis?.let { formatInstantLocalTime(Instant.ofEpochMilli(it), is24h) }
                ?: cached.sunsetTimeText?.takeIf { it.isNotBlank() }

            WeatherSnapshot(
                temperatureDegrees = cached.temperatureDegrees,
                feelsLikeDegrees = cached.feelsLikeDegrees?.takeIf { it.isFinite() },
                maxTempDegrees = cached.maxTempDegrees?.takeIf { it.isFinite() },
                minTempDegrees = cached.minTempDegrees?.takeIf { it.isFinite() },
                unitSymbol = cached.unitSymbol.ifBlank { if (useFahrenheit) "°F" else "°C" },
                conditionText = cached.conditionText.ifBlank { "Current weather" },
                conditionType = cached.conditionType?.takeIf { it.isNotBlank() },
                isDaytime = cached.isDaytime,
                humidityPercent = cached.humidityPercent,
                rainProbabilityPercent = cached.rainProbabilityPercent,
                windSpeedText = cached.windSpeedText?.takeIf { it.isNotBlank() },
                sunriseTimeText = sunriseText,
                sunsetTimeText = sunsetText,
                sunriseEpochMillis = cached.sunriseEpochMillis,
                sunsetEpochMillis = cached.sunsetEpochMillis,
                locationName = cached.locationName.ifBlank { "Local Weather" },
                latitude = cached.latitude,
                longitude = cached.longitude,
                fetchedAtMillis = cached.fetchedAtMillis,
                usedCachedLocationFallback = cached.usedCachedLocationFallback
            )
        }.onFailure { err ->
            LauncherLogger.w(TAG, "Failed to parse cached weather snapshot", err)
        }.getOrNull()
    }


    private fun saveCachedSnapshot(
        context: Context,
        provider: WeatherProviderOption,
        snapshot: WeatherSnapshot,
        useFahrenheit: Boolean,
        manualLocation: String
    ) {
        if (!snapshot.temperatureDegrees.isFinite() || !snapshot.latitude.isFinite() || !snapshot.longitude.isFinite()) {
            return
        }
        val appCtx = context.applicationContext
        synchronized(snapshotCacheLock) {
            try {

                val payload = CachedWeatherSnapshotPayload(
                    providerKey = provider.storageKey,
                    useFahrenheit = useFahrenheit,
                    manualLocation = manualLocation.trim(),
                    temperatureDegrees = snapshot.temperatureDegrees,
                    feelsLikeDegrees = snapshot.feelsLikeDegrees?.takeIf { it.isFinite() },
                    maxTempDegrees = snapshot.maxTempDegrees?.takeIf { it.isFinite() },
                    minTempDegrees = snapshot.minTempDegrees?.takeIf { it.isFinite() },
                    unitSymbol = snapshot.unitSymbol,
                    conditionText = snapshot.conditionText,
                    conditionType = snapshot.conditionType,
                    isDaytime = snapshot.isDaytime,
                    humidityPercent = snapshot.humidityPercent,
                    rainProbabilityPercent = snapshot.rainProbabilityPercent,
                    windSpeedText = snapshot.windSpeedText,
                    sunriseTimeText = snapshot.sunriseTimeText,
                    sunsetTimeText = snapshot.sunsetTimeText,
                    sunriseEpochMillis = snapshot.sunriseEpochMillis,
                    sunsetEpochMillis = snapshot.sunsetEpochMillis,
                    locationName = snapshot.locationName,
                    latitude = snapshot.latitude,
                    longitude = snapshot.longitude,
                    fetchedAtMillis = snapshot.fetchedAtMillis,
                    usedCachedLocationFallback = snapshot.usedCachedLocationFallback
                )
                appCtx
                    .getSharedPreferences(SNAPSHOT_PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_SNAPSHOT_JSON, LauncherJson.encodeToString(payload))
                    .apply()
            } catch (err: Throwable) {
                if (err is kotlin.coroutines.cancellation.CancellationException) throw err
                LauncherLogger.w(TAG, "Failed to save cached weather snapshot", err)
            }
        }
    }

    fun isNetworkAvailable(context: Context): Boolean {
        val cm = context.applicationContext.getSystemService(ConnectivityManager::class.java) ?: return true
        return runCatching {
            val network = cm.activeNetwork ?: return@runCatching false
            val caps = cm.getNetworkCapabilities(network) ?: return@runCatching false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(true)
    }

    internal fun isTransientNetworkThrowable(t: Throwable): Boolean {
        var cur: Throwable? = t
        repeat(4) {
            when (cur) {
                is UnknownHostException,
                is ConnectException,
                is SocketTimeoutException,
                is NoRouteToHostException,
                is SocketException,
                is InterruptedIOException -> return true
                null -> return false
            }
            cur = cur.cause
        }
        return false
    }

    fun hasLocationPermission(context: Context): Boolean {
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return coarse || fine
    }

    suspend fun fetchCurrentWeather(
        context: Context,
        provider: WeatherProviderOption = WeatherProviderOption.GOOGLE,
        apiKey: String,
        useFahrenheit: Boolean,
        manualLocation: String,
        previous: WeatherSnapshot? = null,
        forceFreshLocation: Boolean = false,
        includeSunTimes: Boolean = false,
        includeDailySummary: Boolean = true
    ): WeatherUiState {
        val trimmedKey = if (provider.requiresApiKey) apiKey.trim() else ""
        if (provider.requiresApiKey && trimmedKey.isEmpty()) {
            return WeatherUiState.MissingApiKey
        }
        val trimmedLocation = manualLocation.trim()
        val requestKey = WeatherFetchKey(
            provider = provider,
            apiKey = trimmedKey,
            useFahrenheit = useFahrenheit,
            manualLocation = trimmedLocation,
            includeSunTimes = includeSunTimes,
            includeDailySummary = includeDailySummary,
            forceFreshLocation = forceFreshLocation
        )
        val appContext = context.applicationContext
        val deferred = synchronized(inFlightLock) {
            val existing = inFlightFetches[requestKey]
            if (existing != null && existing.isActive) {
                LauncherLogger.d(TAG, "Joining in-flight weather fetch (${provider.storageKey})")
                existing
            } else {
                val created = fetchScope.async {
                    fetchCurrentWeatherInternal(
                        context = appContext,
                        provider = provider,
                        trimmedKey = trimmedKey,
                        useFahrenheit = useFahrenheit,
                        manualLocation = trimmedLocation,
                        previous = previous,
                        forceFreshLocation = forceFreshLocation,
                        includeSunTimes = includeSunTimes,
                        includeDailySummary = includeDailySummary
                    )
                }
                inFlightFetches[requestKey] = created
                created.invokeOnCompletion {
                    synchronized(inFlightLock) {
                        if (inFlightFetches[requestKey] === created) {
                            inFlightFetches.remove(requestKey)
                        }
                    }
                }
                created
            }
        }
        return deferred.await()
    }

    private suspend fun fetchCurrentWeatherInternal(
        context: Context,
        provider: WeatherProviderOption,
        trimmedKey: String,
        useFahrenheit: Boolean,
        manualLocation: String,
        previous: WeatherSnapshot?,
        forceFreshLocation: Boolean,
        includeSunTimes: Boolean,
        includeDailySummary: Boolean
    ): WeatherUiState = withContext(Dispatchers.IO) {

        if (!isNetworkAvailable(context)) {
            return@withContext WeatherUiState.Error(
                message = "No internet connection",
                previous = previous,
                isTransientNetworkError = true
            )
        }

        val coords = WeatherGeocoder.resolveLocation(
            context = context,
            manualLocation = manualLocation.trim(),
            forceFreshLocation = forceFreshLocation
        )
        if (coords == null) {
            return@withContext if (manualLocation.isBlank() && !hasLocationPermission(context)) {
                WeatherUiState.NeedsLocation
            } else if (manualLocation.isNotBlank()) {
                WeatherUiState.Error(
                    message = "Could not locate '$manualLocation'. Try a city name or 'lat,lon'.",
                    previous = previous
                )
            } else {
                WeatherUiState.Error(
                    message = "Location unavailable. Turn on Location or enter a city in Weather settings.",
                    previous = previous
                )
            }
        }

        when (provider) {
            WeatherProviderOption.GOOGLE -> fetchGoogleWeather(
                context = context,
                coords = coords,
                trimmedKey = trimmedKey,
                useFahrenheit = useFahrenheit,
                manualLocation = manualLocation,
                previous = previous,
                forceFreshLocation = forceFreshLocation,
                includeSunTimes = includeSunTimes
            )
            WeatherProviderOption.OPEN_METEO -> fetchOpenMeteoWeather(
                context = context,
                coords = coords,
                useFahrenheit = useFahrenheit,
                manualLocation = manualLocation,
                previous = previous
            )
            WeatherProviderOption.OPEN_WEATHER_MAP -> fetchOpenWeatherOneCall4(
                context = context,
                coords = coords,
                trimmedKey = trimmedKey,
                useFahrenheit = useFahrenheit,
                manualLocation = manualLocation,
                previous = previous,
                forceFreshLocation = forceFreshLocation,
                includeDailySummary = includeDailySummary
            )
        }
    }

    private suspend fun fetchGoogleWeather(
        context: Context,
        coords: ResolvedCoordinates,
        trimmedKey: String,
        useFahrenheit: Boolean,
        manualLocation: String,
        previous: WeatherSnapshot?,
        forceFreshLocation: Boolean,
        includeSunTimes: Boolean
    ): WeatherUiState {
        val unitsSystem = if (useFahrenheit) "IMPERIAL" else "METRIC"
        val unitSymbol = if (useFahrenheit) "°F" else "°C"

        val requestUrl = Uri.Builder()
            .scheme("https")
            .authority("weather.googleapis.com")
            .appendEncodedPath("v1/currentConditions:lookup")
            .appendQueryParameter("key", trimmedKey)
            .appendQueryParameter("location.latitude", String.format(Locale.US, "%.5f", coords.latitude))
            .appendQueryParameter("location.longitude", String.format(Locale.US, "%.5f", coords.longitude))
            .appendQueryParameter("unitsSystem", unitsSystem)
            .build()
            .toString()

        return executeWeatherFetch(trimmedKey, previous, "Unable to fetch weather") {
            coroutineScope {
            val sunDeferred = if (includeSunTimes) {
                async(Dispatchers.IO) {
                    fetchOrGetCachedSunTimes(
                        context = context,
                        apiKey = trimmedKey,
                        latitude = coords.latitude,
                        longitude = coords.longitude,
                        forceRefresh = forceFreshLocation
                    )
                }
            } else {
                null
            }
            val response = httpGet(requestUrl, connectTimeoutMs = 8_000, readTimeoutMs = 8_000)
            val code = response.code
            val body = response.body

            if (code !in 200..299) {
                val apiMsg = sanitizeErrorMessage(
                    runCatching {
                        LauncherJson.decodeFromString<GoogleWeatherErrorEnvelope>(body).error?.message
                    }.getOrNull(),
                    trimmedKey
                )
                sunDeferred?.cancel()
                return@coroutineScope WeatherUiState.Error(
                    message = apiMsg ?: "Google Weather API error (HTTP $code)",
                    previous = previous,
                    isTransientNetworkError = code == 429 || code in 500..599
                )
            }

            val root = LauncherJson.decodeFromString<GoogleCurrentConditionsResponse>(body)
            val degrees = root.temperature?.degrees ?: Double.NaN
            if (!degrees.isFinite()) {
                sunDeferred?.cancel()
                return@coroutineScope WeatherUiState.Error("Weather data unavailable", previous = previous)
            }

            val feelsLike = root.feelsLikeTemperature?.degrees?.takeIf { it.isFinite() }

            val condObj = root.weatherCondition
            val condText = condObj?.description?.text?.trim().orEmpty().ifEmpty {
                condObj?.type
                    ?.replace('_', ' ')
                    ?.lowercase()
                    ?.replaceFirstChar { it.uppercase() }
                    .orEmpty()
            }
            val conditionType = condObj?.type?.trim()?.takeIf { it.isNotEmpty() }
            val isDaytime = root.isDaytime
            val humidity = root.relativeHumidity?.takeIf { it in 0..100 }
            val rainProb = root.precipitation?.probability?.percent?.takeIf { it in 0..100 }
            val maxTemp = root.currentConditionsHistory?.maxTemperature?.degrees?.takeIf { it.isFinite() }
            val minTemp = root.currentConditionsHistory?.minTemperature?.degrees?.takeIf { it.isFinite() }

            val windObj = root.wind?.speed
            val windSpeedText = windObj?.value?.takeIf { it.isFinite() }?.let { speed ->
                val windUnit = when (windObj.unit) {
                    "MILES_PER_HOUR" -> "mph"
                    else -> "km/h"
                }
                "${speed.roundToInt()} $windUnit"
            }

            val sunEvents = sunDeferred?.await() ?: CachedSunEvents()

            val canReusePrevSun = includeSunTimes && isSameWeatherDayAndLocation(previous, coords)
            val snapshot = WeatherSnapshot(
                temperatureDegrees = degrees,
                feelsLikeDegrees = feelsLike,
                maxTempDegrees = maxTemp,
                minTempDegrees = minTemp,
                unitSymbol = unitSymbol,
                conditionText = condText.ifEmpty { "Current weather" },
                conditionType = conditionType,
                isDaytime = isDaytime,
                humidityPercent = humidity,
                rainProbabilityPercent = rainProb,
                windSpeedText = windSpeedText,
                sunriseTimeText = sunEvents.sunriseText ?: if (canReusePrevSun) previous?.sunriseTimeText else null,
                sunsetTimeText = sunEvents.sunsetText ?: if (canReusePrevSun) previous?.sunsetTimeText else null,
                sunriseEpochMillis = sunEvents.sunriseEpochMillis ?: if (canReusePrevSun) previous?.sunriseEpochMillis else null,
                sunsetEpochMillis = sunEvents.sunsetEpochMillis ?: if (canReusePrevSun) previous?.sunsetEpochMillis else null,
                locationName = coords.displayName,
                latitude = coords.latitude,
                longitude = coords.longitude,
                fetchedAtMillis = System.currentTimeMillis(),
                usedCachedLocationFallback = coords.isCachedFallback
            )
            saveCachedSnapshot(
                context = context,
                provider = WeatherProviderOption.GOOGLE,
                snapshot = snapshot,
                useFahrenheit = useFahrenheit,
                manualLocation = manualLocation.trim()
            )
            WeatherUiState.Loaded(snapshot)
            }
        }
    }

    private fun fetchOpenMeteoWeather(
        context: Context,
        coords: ResolvedCoordinates,
        useFahrenheit: Boolean,
        manualLocation: String,
        previous: WeatherSnapshot?
    ): WeatherUiState {
        val unitSymbol = if (useFahrenheit) "°F" else "°C"
        val tempUnitParam = if (useFahrenheit) "fahrenheit" else "celsius"
        val windUnitParam = if (useFahrenheit) "mph" else "kmh"
        val windLabel = if (useFahrenheit) "mph" else "km/h"

        val requestUrl = Uri.Builder()
            .scheme("https")
            .authority("api.open-meteo.com")
            .appendEncodedPath("v1/forecast")
            .appendQueryParameter("latitude", String.format(Locale.US, "%.5f", coords.latitude))
            .appendQueryParameter("longitude", String.format(Locale.US, "%.5f", coords.longitude))
            .appendQueryParameter("current", "temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code,wind_speed_10m")
            .appendQueryParameter("daily", "temperature_2m_max,temperature_2m_min,precipitation_probability_max,sunrise,sunset")
            .appendQueryParameter("temperature_unit", tempUnitParam)
            .appendQueryParameter("wind_speed_unit", windUnitParam)
            .appendQueryParameter("timeformat", "unixtime")
            .appendQueryParameter("timezone", "auto")
            .appendQueryParameter("forecast_days", "1")
            .build()
            .toString()

        return executeWeatherFetch("", previous, "Unable to fetch Open-Meteo weather") {
            val response = httpGet(requestUrl, connectTimeoutMs = 8_000, readTimeoutMs = 8_000)
            val code = response.code
            val body = response.body

            if (code !in 200..299) {
                val apiMsg = sanitizeErrorMessage(
                    runCatching {
                        LauncherJson.decodeFromString<OpenMeteoForecastResponse>(body).reason
                    }.getOrNull(),
                    ""
                )
                return@executeWeatherFetch WeatherUiState.Error(
                    message = apiMsg ?: "Open-Meteo API error (HTTP $code)",
                    previous = previous,
                    isTransientNetworkError = code == 429 || code in 500..599
                )
            }

            val root = LauncherJson.decodeFromString<OpenMeteoForecastResponse>(body)
            if (root.error) {
                return@executeWeatherFetch WeatherUiState.Error(
                    message = root.reason?.takeIf { it.isNotBlank() } ?: "Open-Meteo returned an error",
                    previous = previous
                )
            }
            val current = root.current
            val degrees = current?.temperature_2m ?: Double.NaN
            if (!degrees.isFinite()) {
                return@executeWeatherFetch WeatherUiState.Error("Weather data unavailable", previous = previous)
            }

            val feelsLike = current?.apparent_temperature?.takeIf { it.isFinite() }
            val humidity = current?.relative_humidity_2m?.takeIf { it.isFinite() }?.roundToInt()?.takeIf { it in 0..100 }
            val isDaytime = current?.is_day?.let { it != 0 }
            val (condText, condType) = mapWmoWeatherCode(current?.weather_code)
            val windSpeedText = current?.wind_speed_10m?.takeIf { it.isFinite() }?.let { speed ->
                "${speed.roundToInt()} $windLabel"
            }

            val daily = root.daily
            val maxTemp = daily?.temperature_2m_max?.firstOrNull()?.takeIf { it.isFinite() }
            val minTemp = daily?.temperature_2m_min?.firstOrNull()?.takeIf { it.isFinite() }
            val rainProb = daily?.precipitation_probability_max?.firstOrNull()
                ?.takeIf { it.isFinite() }
                ?.roundToInt()
                ?.takeIf { it in 0..100 }

            val is24h = DateFormat.is24HourFormat(context)
            val sunriseMs = daily?.sunrise?.firstOrNull()?.takeIf { it > 0L }?.let { it * 1000L }
            val sunsetMs = daily?.sunset?.firstOrNull()?.takeIf { it > 0L }?.let { it * 1000L }
            val sunriseText = sunriseMs?.let { formatInstantLocalTime(Instant.ofEpochMilli(it), is24h) }
            val sunsetText = sunsetMs?.let { formatInstantLocalTime(Instant.ofEpochMilli(it), is24h) }

            val snapshot = WeatherSnapshot(
                temperatureDegrees = degrees,
                feelsLikeDegrees = feelsLike,
                maxTempDegrees = maxTemp,
                minTempDegrees = minTemp,
                unitSymbol = unitSymbol,
                conditionText = condText,
                conditionType = condType,
                isDaytime = isDaytime,
                humidityPercent = humidity,
                rainProbabilityPercent = rainProb,
                windSpeedText = windSpeedText,
                sunriseTimeText = sunriseText,
                sunsetTimeText = sunsetText,
                sunriseEpochMillis = sunriseMs,
                sunsetEpochMillis = sunsetMs,
                locationName = coords.displayName,
                latitude = coords.latitude,
                longitude = coords.longitude,
                fetchedAtMillis = System.currentTimeMillis(),
                usedCachedLocationFallback = coords.isCachedFallback
            )
            saveCachedSnapshot(
                context = context,
                provider = WeatherProviderOption.OPEN_METEO,
                snapshot = snapshot,
                useFahrenheit = useFahrenheit,
                manualLocation = manualLocation.trim()
            )
            WeatherUiState.Loaded(snapshot)
        }
    }

    private suspend fun fetchOpenWeatherOneCall4(
        context: Context,
        coords: ResolvedCoordinates,
        trimmedKey: String,
        useFahrenheit: Boolean,
        manualLocation: String,
        previous: WeatherSnapshot?,
        forceFreshLocation: Boolean,
        includeDailySummary: Boolean
    ): WeatherUiState {
        val unitsParam = if (useFahrenheit) "imperial" else "metric"
        val unitSymbol = if (useFahrenheit) "°F" else "°C"

        val currentUrl = Uri.Builder()
            .scheme("https")
            .authority("api.openweathermap.org")
            .appendEncodedPath("data/4.0/onecall/current")
            .appendQueryParameter("lat", String.format(Locale.US, "%.5f", coords.latitude))
            .appendQueryParameter("lon", String.format(Locale.US, "%.5f", coords.longitude))
            .appendQueryParameter("units", unitsParam)
            .appendQueryParameter("appid", trimmedKey)
            .build()
            .toString()

        return executeWeatherFetch(trimmedKey, previous, "Unable to fetch OpenWeather data") {
            coroutineScope {
            val dailyDeferred = if (includeDailySummary) {
                async(Dispatchers.IO) {
                    fetchOrGetCachedOwmDailySummary(
                        apiKey = trimmedKey,
                        latitude = coords.latitude,
                        longitude = coords.longitude,
                        unitsParam = unitsParam,
                        forceRefresh = forceFreshLocation
                    )
                }
            } else {
                null
            }
            val response = httpGet(currentUrl, connectTimeoutMs = 8_000, readTimeoutMs = 8_000)
            val code = response.code
            val body = response.body

            if (code !in 200..299) {
                val apiMsg = sanitizeErrorMessage(
                    runCatching {
                        LauncherJson.decodeFromString<OwmErrorEnvelope>(body).message
                    }.getOrNull(),
                    trimmedKey
                )
                dailyDeferred?.cancel()
                return@coroutineScope WeatherUiState.Error(
                    message = apiMsg ?: "OpenWeather One Call 4.0 error (HTTP $code)",
                    previous = previous,
                    isTransientNetworkError = code == 429 || code in 500..599
                )
            }

            val root = LauncherJson.decodeFromString<OwmOneCallCurrentResponse>(body)
            val current = root.data.firstOrNull()
            val degrees = current?.temp ?: Double.NaN
            if (!degrees.isFinite()) {
                dailyDeferred?.cancel()
                return@coroutineScope WeatherUiState.Error("Weather data unavailable", previous = previous)
            }

            val feelsLike = current?.feels_like?.takeIf { it.isFinite() }
            val humidity = current?.humidity?.takeIf { it.isFinite() }?.roundToInt()?.takeIf { it in 0..100 }
            val windSpeedText = current?.wind_speed?.takeIf { it.isFinite() }?.let { rawSpeed ->
                if (useFahrenheit) {
                    "${rawSpeed.roundToInt()} mph"
                } else {
                    // OpenWeather metric returns wind speed in m/s; convert to km/h
                    "${(rawSpeed * 3.6).roundToInt()} km/h"
                }
            }

            val weatherEntry = current?.weather?.firstOrNull()
            val rawDesc = weatherEntry?.description?.trim().orEmpty()
                .ifEmpty { weatherEntry?.main?.trim().orEmpty() }
            val condText = rawDesc.replaceFirstChar { ch ->
                if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
            }.ifEmpty { "Current weather" }
            val condType = mapOwmConditionType(weatherEntry?.id, weatherEntry?.main)
            val iconCode = weatherEntry?.icon?.trim()?.takeIf { it.isNotEmpty() }

            val is24h = DateFormat.is24HourFormat(context)
            val sunriseMs = current?.sunrise?.takeIf { it > 0L }?.let { it * 1000L }
            val sunsetMs = current?.sunset?.takeIf { it > 0L }?.let { it * 1000L }
            val sunriseText = sunriseMs?.let { formatInstantLocalTime(Instant.ofEpochMilli(it), is24h) }
            val sunsetText = sunsetMs?.let { formatInstantLocalTime(Instant.ofEpochMilli(it), is24h) }
            val dtMs = current?.dt?.takeIf { it > 0L }?.let { it * 1000L }
            val isDaytime: Boolean? = when {
                iconCode?.endsWith("d") == true -> true
                iconCode?.endsWith("n") == true -> false
                dtMs != null && sunriseMs != null && sunsetMs != null -> dtMs in sunriseMs..sunsetMs
                else -> null
            }

            val dailySummary = dailyDeferred?.await() ?: CachedOwmDailySummary()

            val canReusePrevDaily = includeDailySummary && isSameWeatherDayAndLocation(previous, coords)
            val snapshot = WeatherSnapshot(
                temperatureDegrees = degrees,
                feelsLikeDegrees = feelsLike,
                maxTempDegrees = dailySummary.maxTempDegrees ?: if (canReusePrevDaily) previous?.maxTempDegrees else null,
                minTempDegrees = dailySummary.minTempDegrees ?: if (canReusePrevDaily) previous?.minTempDegrees else null,
                unitSymbol = unitSymbol,
                conditionText = condText,
                conditionType = condType,
                isDaytime = isDaytime,
                humidityPercent = humidity,
                rainProbabilityPercent = dailySummary.rainProbabilityPercent ?: if (canReusePrevDaily) previous?.rainProbabilityPercent else null,
                windSpeedText = windSpeedText,
                sunriseTimeText = sunriseText,
                sunsetTimeText = sunsetText,
                sunriseEpochMillis = sunriseMs,
                sunsetEpochMillis = sunsetMs,
                locationName = coords.displayName,
                latitude = coords.latitude,
                longitude = coords.longitude,
                fetchedAtMillis = System.currentTimeMillis(),
                usedCachedLocationFallback = coords.isCachedFallback
            )
            saveCachedSnapshot(
                context = context,
                provider = WeatherProviderOption.OPEN_WEATHER_MAP,
                snapshot = snapshot,
                useFahrenheit = useFahrenheit,
                manualLocation = manualLocation.trim()
            )
            WeatherUiState.Loaded(snapshot)
            }
        }
    }

    private fun fetchOrGetCachedOwmDailySummary(
        apiKey: String,
        latitude: Double,
        longitude: Double,
        unitsParam: String,
        forceRefresh: Boolean
    ): CachedOwmDailySummary {
        val dateKey = LocalDate.now().toString()
        val locKey = String.format(Locale.US, "%.1f,%.1f", latitude, longitude)
        val cacheKey = "$dateKey|$locKey|$unitsParam"
        val matchingCached = cachedOwmDailyEntry?.takeIf { it.cacheKey == cacheKey }?.summary
        if (!forceRefresh && matchingCached != null &&
            (matchingCached.maxTempDegrees != null || matchingCached.minTempDegrees != null || matchingCached.rainProbabilityPercent != null)
        ) {
            return matchingCached
        }
        val fallback = matchingCached ?: CachedOwmDailySummary()

        val urlStr = Uri.Builder()
            .scheme("https")
            .authority("api.openweathermap.org")
            .appendEncodedPath("data/4.0/onecall/timeline/1day")
            .appendQueryParameter("lat", String.format(Locale.US, "%.5f", latitude))
            .appendQueryParameter("lon", String.format(Locale.US, "%.5f", longitude))
            .appendQueryParameter("cnt", "1")
            .appendQueryParameter("units", unitsParam)
            .appendQueryParameter("appid", apiKey)
            .build()
            .toString()

        return try {
            val response = httpGet(urlStr, connectTimeoutMs = 7_000, readTimeoutMs = 7_000)
            if (response.code !in 200..299) {
                return fallback
            }
            val parsed = LauncherJson.decodeFromString<OwmOneCallDailyResponse>(response.body)
            val today = parsed.data.firstOrNull() ?: return fallback
            val result = CachedOwmDailySummary(
                maxTempDegrees = today.temp?.max?.takeIf { it.isFinite() },
                minTempDegrees = today.temp?.min?.takeIf { it.isFinite() },
                rainProbabilityPercent = today.pop
                    ?.takeIf { it.isFinite() }
                    ?.let { (it * 100.0).roundToInt().coerceIn(0, 100) }
            )
            if (result.maxTempDegrees != null || result.minTempDegrees != null || result.rainProbabilityPercent != null) {
                cachedOwmDailyEntry = CachedOwmDailyEntry(cacheKey = cacheKey, summary = result)
            }
            result
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            fallback
        }
    }

    internal fun mapWmoWeatherCode(code: Int?): Pair<String, String?> = when (code) {
        0 -> "Clear sky" to "CLEAR"
        1 -> "Mostly clear" to "MOSTLY_CLEAR"
        2 -> "Partly cloudy" to "PARTLY_CLOUDY"
        3 -> "Overcast" to "CLOUDY"
        45 -> "Fog" to "FOG"
        48 -> "Rime fog" to "FOG"
        51 -> "Light drizzle" to "DRIZZLE"
        53 -> "Drizzle" to "DRIZZLE"
        55 -> "Heavy drizzle" to "DRIZZLE"
        56, 57 -> "Freezing drizzle" to "ICE"
        61 -> "Light rain" to "RAIN"
        63 -> "Rain" to "RAIN"
        65 -> "Heavy rain" to "RAIN"
        66, 67 -> "Freezing rain" to "ICE"
        71 -> "Light snow" to "SNOW"
        73 -> "Snow" to "SNOW"
        75 -> "Heavy snow" to "SNOW"
        77 -> "Snow grains" to "SNOW"
        80 -> "Light showers" to "SHOWER"
        81 -> "Rain showers" to "SHOWER"
        82 -> "Heavy showers" to "SHOWER"
        85, 86 -> "Snow showers" to "SNOW"
        95 -> "Thunderstorm" to "THUNDERSTORM"
        96, 99 -> "Thunderstorm & hail" to "THUNDERSTORM"
        else -> "Current weather" to null
    }

    internal fun mapOwmConditionType(id: Int?, main: String?): String? = when {
        id == null -> main?.trim()?.uppercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
        id in 200..299 -> "THUNDERSTORM"
        id in 300..399 -> "DRIZZLE"
        id in 500..599 -> "RAIN"
        id in 600..699 -> "SNOW"
        id in 771..781 -> "WIND"
        id in 700..799 -> "FOG"
        id == 800 -> "CLEAR"
        id in 801..802 -> "PARTLY_CLOUDY"
        id in 803..804 -> "CLOUDY"
        else -> main?.trim()?.uppercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
    }

    private fun fetchOrGetCachedSunTimes(
        context: Context,
        apiKey: String,
        latitude: Double,
        longitude: Double,
        forceRefresh: Boolean
    ): CachedSunEvents {
        val is24h = DateFormat.is24HourFormat(context)
        val dateKey = LocalDate.now().toString()
        val locKey = String.format(Locale.US, "%.1f,%.1f", latitude, longitude)
        val cacheKey = "$dateKey|$locKey|$is24h"
        val matchingCached = cachedSunEntry?.takeIf { it.cacheKey == cacheKey }?.events
        if (!forceRefresh && matchingCached != null && (matchingCached.sunriseText != null || matchingCached.sunsetText != null)) {
            return matchingCached
        }
        val fallback = matchingCached ?: CachedSunEvents()

        val urlStr = Uri.Builder()
            .scheme("https")
            .authority("weather.googleapis.com")
            .appendEncodedPath("v1/forecast/days:lookup")
            .appendQueryParameter("key", apiKey)
            .appendQueryParameter("location.latitude", String.format(Locale.US, "%.5f", latitude))
            .appendQueryParameter("location.longitude", String.format(Locale.US, "%.5f", longitude))
            .appendQueryParameter("days", "1")
            .build()
            .toString()

        return try {
            val response = httpGet(urlStr, connectTimeoutMs = 7_000, readTimeoutMs = 7_000)
            if (response.code !in 200..299) {
                return fallback
            }
            val forecast = LauncherJson.decodeFromString<GoogleForecastResponse>(response.body)
            val sunObj = forecast.forecastDays.firstOrNull()?.sunEvents ?: return fallback
            val sunriseIso = sunObj.sunriseTime
            val sunsetIso = sunObj.sunsetTime
            val sunriseInstant = parseIsoInstant(sunriseIso)
            val sunsetInstant = parseIsoInstant(sunsetIso)
            val result = CachedSunEvents(
                sunriseText = sunriseInstant?.let { formatInstantLocalTime(it, is24h) },
                sunsetText = sunsetInstant?.let { formatInstantLocalTime(it, is24h) },
                sunriseEpochMillis = sunriseInstant?.toEpochMilli(),
                sunsetEpochMillis = sunsetInstant?.toEpochMilli()
            )
            if (result.sunriseText != null || result.sunsetText != null) {
                cachedSunEntry = CachedSunEntry(cacheKey = cacheKey, events = result)
            }
            result
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            fallback
        }
    }

    internal fun parseIsoInstant(iso: String?): Instant? {
        val raw = iso?.trim().orEmpty()
        if (raw.isEmpty()) return null
        return runCatching { Instant.parse(raw) }.getOrNull()
    }

    private fun formatInstantLocalTime(instant: Instant, is24Hour: Boolean): String? {
        return runCatching {
            CalendarRepository.formatLocalTime(instant.toEpochMilli(), is24Hour)
        }.getOrNull()
    }


}
