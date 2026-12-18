package com.anu.launcher.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import android.text.format.DateFormat
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import com.anu.launcher.model.WeatherProviderOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import java.io.File
import java.io.FileOutputStream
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
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.roundToInt

data class WeatherSnapshot(
    val temperatureDegrees: Double,
    val feelsLikeDegrees: Double?,
    val maxTempDegrees: Double?,
    val minTempDegrees: Double?,
    val unitSymbol: String,
    val conditionText: String,
    val iconBitmap: ImageBitmap?,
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

private data class ResolvedCoordinates(
    val latitude: Double,
    val longitude: Double,
    val displayName: String,
    val isCachedFallback: Boolean = false
)

@Serializable
private data class CachedWeatherSnapshotDto(
    val providerKey: String = "",
    val useFahrenheit: Boolean? = null,
    val manualLocation: String = "",
    val temperatureDegrees: Double? = null,
    val feelsLikeDegrees: Double? = null,
    val maxTempDegrees: Double? = null,
    val minTempDegrees: Double? = null,
    val unitSymbol: String = "",
    val conditionText: String = "",
    val hasIcon: Boolean = false,
    val humidityPercent: Int? = null,
    val rainProbabilityPercent: Int? = null,
    val windSpeedText: String? = null,
    val sunriseTimeText: String? = null,
    val sunsetTimeText: String? = null,
    val sunriseEpochMillis: Long? = null,
    val sunsetEpochMillis: Long? = null,
    val locationName: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val fetchedAtMillis: Long = 0L,
    val usedCachedLocationFallback: Boolean = false
)

@Serializable
private data class GoogleApiErrorEnvelope(val error: GoogleApiErrorBody? = null)

@Serializable
private data class GoogleApiErrorBody(val message: String? = null)

@Serializable
private data class GoogleTempDto(val degrees: Double? = null)

@Serializable
private data class GoogleConditionDescDto(val text: String? = null)

@Serializable
private data class GoogleConditionDto(
    val description: GoogleConditionDescDto? = null,
    val type: String? = null,
    val iconBaseUri: String? = null
)

@Serializable
private data class GooglePrecipProbDto(val percent: Int? = null)

@Serializable
private data class GooglePrecipDto(val probability: GooglePrecipProbDto? = null)

@Serializable
private data class GoogleHistoryDto(
    val maxTemperature: GoogleTempDto? = null,
    val minTemperature: GoogleTempDto? = null
)

@Serializable
private data class GoogleWindSpeedDto(val value: Double? = null, val unit: String? = null)

@Serializable
private data class GoogleWindDto(val speed: GoogleWindSpeedDto? = null)

@Serializable
private data class GoogleCurrentConditionsDto(
    val temperature: GoogleTempDto? = null,
    val feelsLikeTemperature: GoogleTempDto? = null,
    val weatherCondition: GoogleConditionDto? = null,
    val relativeHumidity: Int? = null,
    val precipitation: GooglePrecipDto? = null,
    val currentConditionsHistory: GoogleHistoryDto? = null,
    val wind: GoogleWindDto? = null
)

@Serializable
private data class GoogleSunEventsDto(
    val sunriseTime: String? = null,
    val sunsetTime: String? = null
)

@Serializable
private data class GoogleForecastDayDto(val sunEvents: GoogleSunEventsDto? = null)

@Serializable
private data class GoogleForecastDaysDto(val forecastDays: List<GoogleForecastDayDto> = emptyList())

@Serializable
private data class OwmErrorEnvelope(val message: String? = null)

@Serializable
private data class OwmOneCall4Envelope(val data: JsonElement? = null)

@Serializable
private data class OwmWeatherDescDto(
    val main: String? = null,
    val description: String? = null,
    val icon: String? = null
)

@Serializable
private data class OwmCurrentDataDto(
    val temp: Double? = null,
    @SerialName("feels_like") val feelsLike: Double? = null,
    val humidity: Int? = null,
    val weather: List<OwmWeatherDescDto> = emptyList(),
    @SerialName("wind_speed") val windSpeed: Double? = null,
    val sunrise: Long? = null,
    val sunset: Long? = null
)

@Serializable
private data class OwmDailyTempDto(val max: Double? = null, val min: Double? = null)

@Serializable
private data class OwmDailyDataDto(
    val pop: Double? = null,
    val temp: OwmDailyTempDto? = null
)

object WeatherRepository {

    private const val TAG = "WeatherRepository"
    private const val LAST_KNOWN_MAX_AGE_MS = 5L * 60L * 1000L // 5 min
    private const val LOCATION_PREFS_NAME = "weather_location_cache"
    private const val KEY_LAST_LAT_BITS = "last_lat_bits"
    private const val KEY_LAST_LON_BITS = "last_lon_bits"
    private const val KEY_LAST_NAME = "last_name"
    private const val KEY_LAST_SAVED_AT = "last_saved_at"
    private const val CACHED_LOCATION_MAX_AGE_MS = 14L * 24L * 60L * 60L * 1000L // 14 days
    private const val SNAPSHOT_PREFS_NAME = "weather_snapshot_cache"
    private const val KEY_SNAPSHOT_JSON = "snapshot_json"
    private const val CACHED_ICON_FILE_NAME = "weather_cached_icon.png"
    private const val CACHED_SNAPSHOT_MAX_AGE_MS = 24L * 60L * 60L * 1000L // 24 hours
    private val snapshotCacheLock = Any()

    private data class WeatherFetchKey(
        val provider: WeatherProviderOption,
        val apiKey: String,
        val useFahrenheit: Boolean,
        val manualLocation: String,
        val includeSunTimes: Boolean,
        val includeForecastDetails: Boolean
    )

    private val fetchScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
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

    @Volatile
    private var cachedSunEntry: CachedSunEntry? = null

    private data class CachedOwmForecast(
        val rainProbabilityPercent: Int? = null,
        val maxTempDegrees: Double? = null,
        val minTempDegrees: Double? = null
    )

    private data class CachedOwmForecastEntry(
        val cacheKey: String,
        val fetchedAtMillis: Long,
        val forecast: CachedOwmForecast
    )

    private const val OWM_FORECAST_CACHE_MS = 15L * 60L * 1000L

    @Volatile
    private var cachedOwmForecastEntry: CachedOwmForecastEntry? = null

    private val iconCache = LruCache<String, ImageBitmap>(32)
    private val reverseGeocodeCache = LruCache<String, String>(24)
    private suspend fun runLegacyGeocodeWithTimeout(
        timeoutMs: Long,
        block: () -> Address?
    ): Address? = withTimeoutOrNull(timeoutMs) {
        AtomicJsonFileStore.ioScope.async {
            runCatching(block).getOrNull()
        }.await()
    }

    private data class HttpResponse(
        val code: Int,
        val body: String
    )

    private fun httpGet(
        urlStr: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int
    ): HttpResponse {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                setRequestProperty("Accept", "application/json")
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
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
        provider: WeatherProviderOption,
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
            val dto = LauncherJson.codec.decodeFromString<CachedWeatherSnapshotDto>(rawJson)
            if (dto.providerKey != provider.storageKey) return@runCatching null
            if (dto.useFahrenheit != useFahrenheit) return@runCatching null
            if (!dto.manualLocation.trim().equals(manualLocation.trim(), ignoreCase = true)) {
                return@runCatching null
            }
            val fetchedAt = dto.fetchedAtMillis
            val ageMs = System.currentTimeMillis() - fetchedAt
            if (fetchedAt <= 0L || ageMs !in 0L..maxAgeMs) return@runCatching null

            val temp = dto.temperatureDegrees?.takeIf { it.isFinite() } ?: return@runCatching null
            val lat = dto.latitude?.takeIf { it.isFinite() } ?: return@runCatching null
            val lon = dto.longitude?.takeIf { it.isFinite() } ?: return@runCatching null

            val sunriseEpoch = dto.sunriseEpochMillis
            val sunsetEpoch = dto.sunsetEpochMillis
            val is24h = DateFormat.is24HourFormat(appCtx)
            val sunriseText = sunriseEpoch?.let { formatInstantLocalTime(Instant.ofEpochMilli(it), is24h) }
                ?: dto.sunriseTimeText?.takeIf { it.isNotBlank() }
            val sunsetText = sunsetEpoch?.let { formatInstantLocalTime(Instant.ofEpochMilli(it), is24h) }
                ?: dto.sunsetTimeText?.takeIf { it.isNotBlank() }

            val iconBitmap = if (dto.hasIcon) {
                synchronized(snapshotCacheLock) {
                    val iconFile = File(appCtx.filesDir, CACHED_ICON_FILE_NAME)
                    if (iconFile.isFile) {
                        runCatching { BitmapFactory.decodeFile(iconFile.absolutePath)?.asImageBitmap() }.getOrNull()
                    } else {
                        null
                    }
                }
            } else {
                null
            }

            WeatherSnapshot(
                temperatureDegrees = temp,
                feelsLikeDegrees = dto.feelsLikeDegrees?.takeIf { it.isFinite() },
                maxTempDegrees = dto.maxTempDegrees?.takeIf { it.isFinite() },
                minTempDegrees = dto.minTempDegrees?.takeIf { it.isFinite() },
                unitSymbol = dto.unitSymbol.ifBlank { if (useFahrenheit) "°F" else "°C" },
                conditionText = dto.conditionText.ifBlank { "Current weather" },
                iconBitmap = iconBitmap,
                humidityPercent = dto.humidityPercent,
                rainProbabilityPercent = dto.rainProbabilityPercent,
                windSpeedText = dto.windSpeedText?.takeIf { it.isNotBlank() },
                sunriseTimeText = sunriseText,
                sunsetTimeText = sunsetText,
                sunriseEpochMillis = sunriseEpoch,
                sunsetEpochMillis = sunsetEpoch,
                locationName = dto.locationName.ifBlank { "Local Weather" },
                latitude = lat,
                longitude = lon,
                fetchedAtMillis = fetchedAt,
                usedCachedLocationFallback = dto.usedCachedLocationFallback
            )
        }.onFailure { err ->
            LauncherLogger.w(TAG, "Failed to parse cached weather snapshot", err)
        }.getOrNull()
    }

    private fun saveCachedSnapshot(
        context: Context,
        snapshot: WeatherSnapshot,
        provider: WeatherProviderOption,
        useFahrenheit: Boolean,
        manualLocation: String
    ) {
        if (!snapshot.temperatureDegrees.isFinite() || !snapshot.latitude.isFinite() || !snapshot.longitude.isFinite()) {
            return
        }
        val appCtx = context.applicationContext
        synchronized(snapshotCacheLock) {
            runCatching {
                val iconFile = File(appCtx.filesDir, CACHED_ICON_FILE_NAME)
                val iconTmp = File(appCtx.filesDir, "$CACHED_ICON_FILE_NAME.tmp")
                var savedIcon = false
                val bmp = snapshot.iconBitmap?.let { runCatching { it.asAndroidBitmap() }.getOrNull() }
                if (bmp != null && !bmp.isRecycled) {
                    val compressed = runCatching {
                        FileOutputStream(iconTmp).use { fos ->
                            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
                            fos.flush()
                        }
                        if (!iconTmp.renameTo(iconFile)) {
                            iconTmp.copyTo(iconFile, overwrite = true)
                            runCatching { iconTmp.delete() }
                        }
                        true
                    }.getOrDefault(false)
                    if (compressed) {
                        savedIcon = true
                    } else {
                        runCatching { iconTmp.delete() }
                    }
                } else {
                    runCatching { if (iconFile.exists()) iconFile.delete() }
                }

                val dto = CachedWeatherSnapshotDto(
                    providerKey = provider.storageKey,
                    useFahrenheit = useFahrenheit,
                    manualLocation = manualLocation.trim(),
                    temperatureDegrees = snapshot.temperatureDegrees,
                    feelsLikeDegrees = snapshot.feelsLikeDegrees?.takeIf { it.isFinite() },
                    maxTempDegrees = snapshot.maxTempDegrees?.takeIf { it.isFinite() },
                    minTempDegrees = snapshot.minTempDegrees?.takeIf { it.isFinite() },
                    unitSymbol = snapshot.unitSymbol,
                    conditionText = snapshot.conditionText,
                    hasIcon = savedIcon,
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
                    .putString(KEY_SNAPSHOT_JSON, LauncherJson.codec.encodeToString(dto))
                    .apply()
            }.onFailure { err ->
                LauncherLogger.w(TAG, "Failed to save cached weather snapshot", err)
            }
        }
    }

    fun isNetworkAvailable(context: Context): Boolean {
        val cm = context.applicationContext.getSystemService(ConnectivityManager::class.java) ?: return true
        return runCatching {
            val network = cm.activeNetwork ?: return@runCatching false
            val caps = cm.getNetworkCapabilities(network) ?: return@runCatching false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }.getOrDefault(true)
    }

    private fun isTransientNetworkThrowable(t: Throwable): Boolean {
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
            cur = cur?.cause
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
        apiKey: String,
        useFahrenheit: Boolean,
        manualLocation: String,
        previous: WeatherSnapshot? = null,
        forceFreshLocation: Boolean = false,
        includeSunTimes: Boolean = false,
        provider: WeatherProviderOption = WeatherProviderOption.GOOGLE,
        includeForecastDetails: Boolean = false
    ): WeatherUiState {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return WeatherUiState.MissingApiKey
        }
        val trimmedLocation = manualLocation.trim()
        val requestKey = WeatherFetchKey(
            provider = provider,
            apiKey = trimmedKey,
            useFahrenheit = useFahrenheit,
            manualLocation = trimmedLocation,
            includeSunTimes = includeSunTimes,
            includeForecastDetails = includeForecastDetails
        )
        val appContext = context.applicationContext
        val deferred = synchronized(inFlightLock) {
            val existing = inFlightFetches[requestKey]
            if (existing != null && existing.isActive) {
                LauncherLogger.d(
                    TAG,
                    "Joining in-flight weather fetch provider=${provider.storageKey}"
                )
                existing
            } else {
                val created = fetchScope.async {
                    fetchCurrentWeatherInternal(
                        context = appContext,
                        trimmedKey = trimmedKey,
                        useFahrenheit = useFahrenheit,
                        manualLocation = trimmedLocation,
                        previous = previous,
                        forceFreshLocation = forceFreshLocation,
                        includeSunTimes = includeSunTimes,
                        provider = provider,
                        includeForecastDetails = includeForecastDetails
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
        trimmedKey: String,
        useFahrenheit: Boolean,
        manualLocation: String,
        previous: WeatherSnapshot?,
        forceFreshLocation: Boolean,
        includeSunTimes: Boolean,
        provider: WeatherProviderOption,
        includeForecastDetails: Boolean
    ): WeatherUiState = withContext(Dispatchers.IO) {

        if (!isNetworkAvailable(context)) {
            return@withContext WeatherUiState.Error(
                message = "No internet connection",
                previous = previous,
                isTransientNetworkError = true
            )
        }

        val coords = resolveLocation(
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

        if (provider == WeatherProviderOption.OPEN_WEATHER_MAP) {
            return@withContext fetchOpenWeatherMap(
                context = context,
                apiKey = trimmedKey,
                coords = coords,
                useFahrenheit = useFahrenheit,
                manualLocation = manualLocation.trim(),
                previous = previous,
                forceFresh = forceFreshLocation,
                includeForecastDetails = includeForecastDetails
            )
        }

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

        try {
            val response = httpGet(requestUrl, connectTimeoutMs = 8_000, readTimeoutMs = 8_000)
            val code = response.code
            val body = response.body

            if (code !in 200..299) {
                val apiMsg = runCatching {
                    LauncherJson.codec.decodeFromString<GoogleApiErrorEnvelope>(body).error?.message
                }.getOrNull()?.takeIf { it.isNotBlank() }
                return@withContext WeatherUiState.Error(
                    message = apiMsg ?: "Google Weather API error (HTTP $code)",
                    previous = previous,
                    isTransientNetworkError = code == 429 || code in 500..599
                )
            }

            val root = LauncherJson.codec.decodeFromString<GoogleCurrentConditionsDto>(body)
            val degrees = root.temperature?.degrees?.takeIf { it.isFinite() }
                ?: return@withContext WeatherUiState.Error("Weather data unavailable", previous = previous)

            val feelsLike = root.feelsLikeTemperature?.degrees?.takeIf { it.isFinite() }

            val condObj = root.weatherCondition
            val condText = condObj?.description?.text?.trim().orEmpty().ifEmpty {
                condObj?.type
                    ?.replace('_', ' ')
                    ?.lowercase()
                    ?.replaceFirstChar { it.uppercase() }
                    .orEmpty()
            }
            val iconBaseUri = condObj?.iconBaseUri?.trim().orEmpty()
            val iconBitmap = if (iconBaseUri.isNotEmpty()) {
                fetchIconBitmap(iconBaseUri)
            } else {
                null
            }

            val humidity = root.relativeHumidity?.takeIf { it in 0..100 }
            val rainProb = root.precipitation?.probability?.percent?.takeIf { it in 0..100 }

            val maxTemp = root.currentConditionsHistory?.maxTemperature?.degrees?.takeIf { it.isFinite() }
            val minTemp = root.currentConditionsHistory?.minTemperature?.degrees?.takeIf { it.isFinite() }

            val windObj = root.wind?.speed
            val windVal = windObj?.value?.takeIf { it.isFinite() }
            val windSpeedText = windVal?.let { speed ->
                val windUnit = when (windObj.unit) {
                    "MILES_PER_HOUR" -> "mph"
                    else -> "km/h"
                }
                "${speed.roundToInt()} $windUnit"
            }

            // Fetch & cache today's sunrise/sunset only when Sunrise or Sunset display is enabled
            val sunEvents = if (includeSunTimes) {
                fetchOrGetCachedSunTimes(
                    context = context,
                    apiKey = trimmedKey,
                    latitude = coords.latitude,
                    longitude = coords.longitude,
                    forceRefresh = forceFreshLocation
                )
            } else {
                CachedSunEvents()
            }

            val canReusePrevSun = includeSunTimes && isSameWeatherDayAndLocation(previous, coords)
            val snapshot = WeatherSnapshot(
                temperatureDegrees = degrees,
                feelsLikeDegrees = feelsLike,
                maxTempDegrees = maxTemp,
                minTempDegrees = minTemp,
                unitSymbol = unitSymbol,
                conditionText = condText.ifEmpty { "Current weather" },
                iconBitmap = iconBitmap,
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
                snapshot = snapshot,
                provider = WeatherProviderOption.GOOGLE,
                useFahrenheit = useFahrenheit,
                manualLocation = manualLocation.trim()
            )
            WeatherUiState.Loaded(snapshot)
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            val isTransient = isTransientNetworkThrowable(t)
            WeatherUiState.Error(
                message = if (isTransient) {
                    "No internet connection"
                } else {
                    t.localizedMessage?.takeIf { it.isNotBlank() } ?: "Unable to fetch weather"
                },
                previous = previous,
                isTransientNetworkError = isTransient
            )
        }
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
            val forecast = LauncherJson.codec.decodeFromString<GoogleForecastDaysDto>(response.body)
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

    private fun parseIsoInstant(iso: String?): Instant? {
        val raw = iso?.trim().orEmpty()
        if (raw.isEmpty()) return null
        return runCatching { Instant.parse(raw) }.getOrNull()
    }

    private fun formatInstantLocalTime(instant: Instant, is24Hour: Boolean): String? {
        return runCatching {
            CalendarRepository.formatLocalTime(instant.toEpochMilli(), is24Hour)
        }.getOrNull()
    }

    private inline fun <reified T> decodeOneCall4Record(body: String): T? {
        val envelope = LauncherJson.codec.decodeFromString<OwmOneCall4Envelope>(body)
        val recordObj = when (val dataEl = envelope.data) {
            is JsonObject -> dataEl
            is JsonArray -> dataEl.firstOrNull() as? JsonObject
            else -> null
        } ?: return null
        return LauncherJson.codec.decodeFromJsonElement<T>(recordObj)
    }

    private fun fetchOpenWeatherMap(
        context: Context,
        apiKey: String,
        coords: ResolvedCoordinates,
        useFahrenheit: Boolean,
        manualLocation: String,
        previous: WeatherSnapshot?,
        forceFresh: Boolean,
        includeForecastDetails: Boolean
    ): WeatherUiState {
        val units = if (useFahrenheit) "imperial" else "metric"
        val unitSymbol = if (useFahrenheit) "°F" else "°C"
        val requestUrl = Uri.Builder()
            .scheme("https")
            .authority("api.openweathermap.org")
            .appendEncodedPath("data/4.0/onecall/current")
            .appendQueryParameter("lat", String.format(Locale.US, "%.5f", coords.latitude))
            .appendQueryParameter("lon", String.format(Locale.US, "%.5f", coords.longitude))
            .appendQueryParameter("units", units)
            .appendQueryParameter("appid", apiKey)
            .build()
            .toString()

        try {
            val response = httpGet(requestUrl, connectTimeoutMs = 8_000, readTimeoutMs = 8_000)
            val code = response.code
            val body = response.body

            if (code !in 200..299) {
                val apiMsg = runCatching {
                    LauncherJson.codec.decodeFromString<OwmErrorEnvelope>(body).message
                }.getOrNull()?.takeIf { it.isNotBlank() }
                return WeatherUiState.Error(
                    message = apiMsg ?: "OpenWeatherMap One Call 4.0 error (HTTP $code)",
                    previous = previous,
                    isTransientNetworkError = code == 429 || code in 500..599
                )
            }

            val dataObj = decodeOneCall4Record<OwmCurrentDataDto>(body)
                ?: return WeatherUiState.Error("Weather data unavailable", previous = previous)
            val degrees = dataObj.temp?.takeIf { it.isFinite() }
                ?: return WeatherUiState.Error("Weather data unavailable", previous = previous)

            val feelsLike = dataObj.feelsLike?.takeIf { it.isFinite() }
            val humidity = dataObj.humidity?.takeIf { it in 0..100 }

            val firstCond = dataObj.weather.firstOrNull()
            val rawDesc = firstCond?.description?.trim().orEmpty()
                .ifEmpty { firstCond?.main?.trim().orEmpty() }
            val condText = rawDesc.split(" ").filter { it.isNotEmpty() }.joinToString(" ") { word ->
                word.replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString() }
            }
            val iconCode = firstCond?.icon?.trim().orEmpty()
            val iconBitmap = if (iconCode.isNotEmpty()) {
                fetchIconBitmap("https://openweathermap.org/img/wn/${iconCode}@2x.png")
            } else {
                null
            }

            val windVal = dataObj.windSpeed?.takeIf { it.isFinite() }
            val windSpeedText = windVal?.let { speed ->
                if (useFahrenheit) {
                    "${speed.roundToInt()} mph"
                } else {
                    "${(speed * 3.6).roundToInt()} km/h"
                }
            }

            val is24h = DateFormat.is24HourFormat(context)
            val sunriseSec = dataObj.sunrise?.takeIf { it > 0L }
            val sunsetSec = dataObj.sunset?.takeIf { it > 0L }
            val sunriseInstant = sunriseSec?.let { Instant.ofEpochSecond(it) }
            val sunsetInstant = sunsetSec?.let { Instant.ofEpochSecond(it) }

            val owmDaily = if (includeForecastDetails) {
                fetchOrGetCachedOwmDailyTimeline(
                    apiKey = apiKey,
                    latitude = coords.latitude,
                    longitude = coords.longitude,
                    units = units,
                    forceRefresh = forceFresh
                )
            } else {
                CachedOwmForecast()
            }

            val resolvedMaxTemp = owmDaily.maxTempDegrees?.let { maxOf(it, degrees) }
            val resolvedMinTemp = owmDaily.minTempDegrees?.let { minOf(it, degrees) }

            val canReusePrevSun = isSameWeatherDayAndLocation(previous, coords)
            val snapshot = WeatherSnapshot(
                temperatureDegrees = degrees,
                feelsLikeDegrees = feelsLike,
                maxTempDegrees = resolvedMaxTemp,
                minTempDegrees = resolvedMinTemp,
                unitSymbol = unitSymbol,
                conditionText = condText.ifEmpty { "Current weather" },
                iconBitmap = iconBitmap,
                humidityPercent = humidity,
                rainProbabilityPercent = owmDaily.rainProbabilityPercent,
                windSpeedText = windSpeedText,
                sunriseTimeText = sunriseInstant?.let { formatInstantLocalTime(it, is24h) } ?: if (canReusePrevSun) previous?.sunriseTimeText else null,
                sunsetTimeText = sunsetInstant?.let { formatInstantLocalTime(it, is24h) } ?: if (canReusePrevSun) previous?.sunsetTimeText else null,
                sunriseEpochMillis = sunriseInstant?.toEpochMilli() ?: if (canReusePrevSun) previous?.sunriseEpochMillis else null,
                sunsetEpochMillis = sunsetInstant?.toEpochMilli() ?: if (canReusePrevSun) previous?.sunsetEpochMillis else null,
                locationName = coords.displayName,
                latitude = coords.latitude,
                longitude = coords.longitude,
                fetchedAtMillis = System.currentTimeMillis(),
                usedCachedLocationFallback = coords.isCachedFallback
            )
            saveCachedSnapshot(
                context = context,
                snapshot = snapshot,
                provider = WeatherProviderOption.OPEN_WEATHER_MAP,
                useFahrenheit = useFahrenheit,
                manualLocation = manualLocation
            )
            return WeatherUiState.Loaded(snapshot)
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            val isTransient = isTransientNetworkThrowable(t)
            return WeatherUiState.Error(
                message = if (isTransient) {
                    "No internet connection"
                } else {
                    t.localizedMessage?.takeIf { it.isNotBlank() } ?: "Unable to fetch OpenWeatherMap One Call 4.0 weather"
                },
                previous = previous,
                isTransientNetworkError = isTransient
            )
        }
    }

    private fun fetchOrGetCachedOwmDailyTimeline(
        apiKey: String,
        latitude: Double,
        longitude: Double,
        units: String,
        forceRefresh: Boolean
    ): CachedOwmForecast {
        val dateKey = LocalDate.now().toString()
        val locKey = String.format(Locale.US, "%.1f,%.1f", latitude, longitude)
        val cacheKey = "$dateKey|$locKey|$units"
        val now = System.currentTimeMillis()
        val matchingEntry = cachedOwmForecastEntry?.takeIf { it.cacheKey == cacheKey }
        if (!forceRefresh && matchingEntry != null && (now - matchingEntry.fetchedAtMillis) < OWM_FORECAST_CACHE_MS) {
            return matchingEntry.forecast
        }
        val fallback = matchingEntry?.forecast ?: CachedOwmForecast()

        val urlStr = Uri.Builder()
            .scheme("https")
            .authority("api.openweathermap.org")
            .appendEncodedPath("data/4.0/onecall/timeline/1day")
            .appendQueryParameter("lat", String.format(Locale.US, "%.5f", latitude))
            .appendQueryParameter("lon", String.format(Locale.US, "%.5f", longitude))
            .appendQueryParameter("cnt", "1")
            .appendQueryParameter("units", units)
            .appendQueryParameter("appid", apiKey)
            .build()
            .toString()

        return try {
            val response = httpGet(urlStr, connectTimeoutMs = 6_000, readTimeoutMs = 6_000)
            if (response.code !in 200..299) {
                return fallback
            }
            val today = decodeOneCall4Record<OwmDailyDataDto>(response.body) ?: return fallback

            val popPercent = today.pop?.takeIf { it.isFinite() }?.let { p ->
                (p * 100.0).roundToInt().coerceIn(0, 100)
            }
            val maxT = today.temp?.max?.takeIf { it.isFinite() }
            val minT = today.temp?.min?.takeIf { it.isFinite() }

            val result = CachedOwmForecast(
                rainProbabilityPercent = popPercent,
                maxTempDegrees = maxT,
                minTempDegrees = minT
            )
            cachedOwmForecastEntry = CachedOwmForecastEntry(
                cacheKey = cacheKey,
                fetchedAtMillis = now,
                forecast = result
            )
            result
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            fallback
        }
    }

    private fun fetchIconBitmap(iconBaseUri: String): ImageBitmap? {
        val urlStr = if (iconBaseUri.endsWith(".png", ignoreCase = true)) {
            iconBaseUri
        } else {
            "$iconBaseUri.png"
        }
        iconCache.get(urlStr)?.let { return it }
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5_000
                readTimeout = 5_000
            }
            if (conn.responseCode in 200..299) {
                val bmp = conn.inputStream.use { BitmapFactory.decodeStream(it) }
                bmp?.asImageBitmap()?.also { iconCache.put(urlStr, it) }
            } else {
                runCatching { conn.errorStream?.close() }
                null
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            null
        } finally {
            conn?.disconnect()
        }
    }

    private suspend fun resolveLocation(
        context: Context,
        manualLocation: String,
        forceFreshLocation: Boolean
    ): ResolvedCoordinates? {
        if (manualLocation.isNotEmpty()) {
            // Check explicit "lat,lon" coordinates first
            val parts = manualLocation.split(',')
            if (parts.size == 2) {
                val lat = parts[0].trim().toDoubleOrNull()
                val lon = parts[1].trim().toDoubleOrNull()
                if (lat != null && lon != null && lat in -90.0..90.0 && lon in -180.0..180.0) {
                    val cityName = reverseGeocodeName(context, lat, lon)
                        ?: String.format(Locale.US, "%.2f, %.2f", lat, lon)
                    return ResolvedCoordinates(lat, lon, cityName)
                }
            }
            // Otherwise resolve city name using on-device Geocoder
            val addr = forwardGeocode(context, manualLocation) ?: return null
            val displayName = formatAddressName(addr) ?: manualLocation
            return ResolvedCoordinates(addr.latitude, addr.longitude, displayName)
        }

        if (!hasLocationPermission(context)) return null
        val cachedFallback = loadLastResolvedLocation(context)
        val loc = getDeviceLocation(
            context = context,
            forceFresh = forceFreshLocation,
            hasCachedFallback = cachedFallback != null
        )
        if (loc != null) {
            val nearbyCachedName = cachedFallback
                ?.takeIf {
                    abs(it.latitude - loc.latitude) < 0.15 &&
                        abs(it.longitude - loc.longitude) < 0.15 &&
                        it.displayName.isNotBlank() &&
                        it.displayName != "Local Weather"
                }
                ?.displayName
            val cityName = reverseGeocodeName(context, loc.latitude, loc.longitude)
                ?: nearbyCachedName
                ?: "Local Weather"
            saveLastResolvedLocation(context, loc.latitude, loc.longitude, cityName)
            return ResolvedCoordinates(
                latitude = loc.latitude,
                longitude = loc.longitude,
                displayName = cityName,
                isCachedFallback = false
            )
        }
        return cachedFallback
    }

    private fun saveLastResolvedLocation(
        context: Context,
        latitude: Double,
        longitude: Double,
        displayName: String
    ) {
        if (!latitude.isFinite() || !longitude.isFinite()) return
        runCatching {
            context.applicationContext
                .getSharedPreferences(LOCATION_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_LAST_LAT_BITS, latitude.toBits())
                .putLong(KEY_LAST_LON_BITS, longitude.toBits())
                .putString(KEY_LAST_NAME, displayName)
                .putLong(KEY_LAST_SAVED_AT, System.currentTimeMillis())
                .apply()
        }
    }

    private fun loadLastResolvedLocation(context: Context): ResolvedCoordinates? {
        return runCatching {
            val prefs = context.applicationContext
                .getSharedPreferences(LOCATION_PREFS_NAME, Context.MODE_PRIVATE)
            if (!prefs.contains(KEY_LAST_LAT_BITS) || !prefs.contains(KEY_LAST_LON_BITS)) {
                return@runCatching null
            }
            val savedAt = prefs.getLong(KEY_LAST_SAVED_AT, 0L)
            val ageMs = System.currentTimeMillis() - savedAt
            if (savedAt <= 0L || ageMs !in 0L..CACHED_LOCATION_MAX_AGE_MS) {
                return@runCatching null
            }
            val lat = Double.fromBits(prefs.getLong(KEY_LAST_LAT_BITS, 0L))
            val lon = Double.fromBits(prefs.getLong(KEY_LAST_LON_BITS, 0L))
            if (!lat.isFinite() || !lon.isFinite() || lat !in -90.0..90.0 || lon !in -180.0..180.0) {
                return@runCatching null
            }
            val name = prefs.getString(KEY_LAST_NAME, null)?.takeIf { it.isNotBlank() } ?: "Local Weather"
            ResolvedCoordinates(
                latitude = lat,
                longitude = lon,
                displayName = name,
                isCachedFallback = true
            )
        }.getOrNull()
    }

    @SuppressLint("MissingPermission")
    private suspend fun getDeviceLocation(
        context: Context,
        forceFresh: Boolean = false,
        hasCachedFallback: Boolean = false
    ): Location? {
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
        }.distinct()

        val bestLastKnown = providers
            .mapNotNull { provider -> runCatching { lm.getLastKnownLocation(provider) }.getOrNull() }
            .maxByOrNull { it.time }

        val isLastKnownFresh = bestLastKnown != null &&
            (System.currentTimeMillis() - bestLastKnown.time) in 0L..LAST_KNOWN_MAX_AGE_MS

        if (!forceFresh && isLastKnownFresh) {
            return bestLastKnown
        }

        val enabledProviders = providers
            .filterNot { it == LocationManager.PASSIVE_PROVIDER }
            .filter { provider ->
                runCatching {
                    lm.allProviders.contains(provider) && lm.isProviderEnabled(provider)
                }.getOrDefault(false)
            }

        if (enabledProviders.isEmpty()) {
            return bestLastKnown
        }

        val overallTimeoutMs = when {
            forceFresh -> 5_000L
            bestLastKnown != null || hasCachedFallback -> 3_000L
            else -> 6_000L
        }

        val fresh = withTimeoutOrNull(overallTimeoutMs) {
            coroutineScope {
                val winner = CompletableDeferred<Location?>()
                val remaining = AtomicInteger(enabledProviders.size)
                val jobs = enabledProviders.map { provider ->
                    launch {
                        var loc: Location? = null
                        try {
                            loc = requestSingleProviderLocation(context, lm, provider)
                        } finally {
                            if (loc != null) {
                                winner.complete(loc)
                            } else if (remaining.decrementAndGet() == 0) {
                                winner.complete(null)
                            }
                        }
                    }
                }
                try {
                    winner.await()
                } finally {
                    jobs.forEach { it.cancel() }
                }
            }
        }
        return fresh ?: bestLastKnown
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestSingleProviderLocation(
        context: Context,
        lm: LocationManager,
        provider: String
    ): Location? = suspendCancellableCoroutine { cont ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val signal = CancellationSignal()
            cont.invokeOnCancellation { signal.cancel() }
            runCatching {
                lm.getCurrentLocation(
                    provider,
                    signal,
                    ContextCompat.getMainExecutor(context)
                ) { location ->
                    if (cont.isActive) cont.resume(location)
                }
            }.onFailure {
                if (cont.isActive) cont.resume(null)
            }
        } else {
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    runCatching { lm.removeUpdates(this) }
                    if (cont.isActive) cont.resume(location)
                }

                @Deprecated("Deprecated in Android API 29")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

                override fun onProviderEnabled(provider: String) = Unit

                override fun onProviderDisabled(provider: String) = Unit
            }
            cont.invokeOnCancellation {
                runCatching { lm.removeUpdates(listener) }
            }
            runCatching {
                @Suppress("DEPRECATION")
                lm.requestSingleUpdate(provider, listener, Looper.getMainLooper())
            }.onFailure {
                runCatching { lm.removeUpdates(listener) }
                if (cont.isActive) cont.resume(null)
            }
        }
    }

    private suspend fun forwardGeocode(context: Context, query: String): Address? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.getDefault())
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            withTimeoutOrNull(5_000L) {
                suspendCancellableCoroutine { cont ->
                    runCatching {
                        geocoder.getFromLocationName(
                            query,
                            1,
                            object : Geocoder.GeocodeListener {
                                override fun onGeocode(addresses: MutableList<Address>) {
                                    if (cont.isActive) cont.resume(addresses.firstOrNull())
                                }

                                override fun onError(errorMessage: String?) {
                                    if (cont.isActive) cont.resume(null)
                                }
                            }
                        )
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
        } else {
            runLegacyGeocodeWithTimeout(5_000L) {
                @Suppress("DEPRECATION")
                geocoder.getFromLocationName(query, 1)?.firstOrNull()
            }
        }
    }

    private suspend fun reverseGeocodeName(
        context: Context,
        latitude: Double,
        longitude: Double
    ): String? {
        val locale = Locale.getDefault()
        val cacheKey = "${String.format(Locale.US, "%.2f,%.2f", latitude, longitude)}|${locale.toLanguageTag()}"
        reverseGeocodeCache.get(cacheKey)?.let { return it }
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, locale)
        val addr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            withTimeoutOrNull(4_000L) {
                suspendCancellableCoroutine<Address?> { cont ->
                    runCatching {
                        geocoder.getFromLocation(
                            latitude,
                            longitude,
                            1,
                            object : Geocoder.GeocodeListener {
                                override fun onGeocode(addresses: MutableList<Address>) {
                                    if (cont.isActive) cont.resume(addresses.firstOrNull())
                                }

                                override fun onError(errorMessage: String?) {
                                    if (cont.isActive) cont.resume(null)
                                }
                            }
                        )
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
        } else {
            runLegacyGeocodeWithTimeout(4_000L) {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
            }
        }
        return addr?.let(::formatAddressName)?.also { name ->
            reverseGeocodeCache.put(cacheKey, name)
        }
    }

    private fun formatAddressName(address: Address): String? {
        return listOfNotNull(
            address.locality?.trim()?.takeIf { it.isNotEmpty() },
            address.subAdminArea?.trim()?.takeIf { it.isNotEmpty() },
            address.adminArea?.trim()?.takeIf { it.isNotEmpty() },
            address.featureName?.trim()?.takeIf { it.isNotEmpty() }
        ).firstOrNull()
    }
}
