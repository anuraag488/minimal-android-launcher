package com.anu.launcher.data

import kotlin.math.roundToInt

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
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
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
    val iconBitmap: ImageBitmap?,
    val darkIconBitmap: ImageBitmap? = null,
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
    val hasIcon: Boolean = false,
    val hasDarkIcon: Boolean = false,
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
    val type: String? = null,
    val iconBaseUri: String? = null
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

private data class ResolvedCoordinates(
    val latitude: Double,
    val longitude: Double,
    val displayName: String,
    val isCachedFallback: Boolean = false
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
    private const val CACHED_DARK_ICON_FILE_NAME = "weather_cached_icon_dark.png"
    private const val CACHED_SNAPSHOT_MAX_AGE_MS = 24L * 60L * 60L * 1000L // 24 hours
    private const val MAX_HTTP_RESPONSE_BYTES = 512 * 1024
    private const val MAX_ICON_RESPONSE_BYTES = 256 * 1024
    private const val MAX_ICON_DIMENSION_PX = 512
    private val snapshotCacheLock = Any()

    private data class WeatherFetchKey(
        val apiKey: String,
        val useFahrenheit: Boolean,
        val manualLocation: String,
        val includeSunTimes: Boolean,
        val forceFreshLocation: Boolean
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

    private val iconCache = LruCache<String, ImageBitmap>(32)
    private val reverseGeocodeCache = LruCache<String, String>(24)

    fun clearMemoryCaches() {
        iconCache.evictAll()
        reverseGeocodeCache.evictAll()
        cachedSunEntry = null
    }

    fun cancelInFlightFetches() {
        val toCancel = synchronized(inFlightLock) {
            val matching = ArrayList(inFlightFetches.values)
            inFlightFetches.clear()
            matching
        }
        toCancel.forEach { it.cancel() }
    }
    private suspend fun runLegacyGeocodeWithTimeout(
        timeoutMs: Long,
        block: () -> Address?
    ): Address? = withTimeoutOrNull(timeoutMs) {
        AtomicJsonFileStore.ioScope.async {
            runCatching(block).getOrNull()
        }.await()
    }

    private val SECRET_QUERY_PARAM_REGEX = Regex(
        "([?&](?:key|appid|api_key)=)[^&\\s]+",
        RegexOption.IGNORE_CASE
    )

    private fun sanitizeErrorMessage(raw: String?, apiKey: String): String? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null
        var cleaned = SECRET_QUERY_PARAM_REGEX.replace(text, "$1<redacted>")
        if (apiKey.isNotBlank() && cleaned.contains(apiKey)) {
            cleaned = cleaned.replace(apiKey, "<redacted>")
        }
        return cleaned.takeIf { it.isNotBlank() }
    }

    private data class HttpResponse(
        val code: Int,
        val body: String
    )

    private fun readStreamBounded(stream: InputStream, maxBytes: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val read = stream.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) return null
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }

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
            if (cached.providerKey != "google") return@runCatching null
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

            val (iconBitmap, darkIconBitmap) = synchronized(snapshotCacheLock) {
                val lightBmp = if (cached.hasIcon) {
                    loadCachedIconFile(File(appCtx.filesDir, CACHED_ICON_FILE_NAME))
                } else {
                    null
                }
                val darkBmp = if (cached.hasDarkIcon) {
                    loadCachedIconFile(File(appCtx.filesDir, CACHED_DARK_ICON_FILE_NAME))
                } else {
                    null
                }
                lightBmp to darkBmp
            }

            WeatherSnapshot(
                temperatureDegrees = cached.temperatureDegrees,
                feelsLikeDegrees = cached.feelsLikeDegrees?.takeIf { it.isFinite() },
                maxTempDegrees = cached.maxTempDegrees?.takeIf { it.isFinite() },
                minTempDegrees = cached.minTempDegrees?.takeIf { it.isFinite() },
                unitSymbol = cached.unitSymbol.ifBlank { if (useFahrenheit) "°F" else "°C" },
                conditionText = cached.conditionText.ifBlank { "Current weather" },
                conditionType = cached.conditionType?.takeIf { it.isNotBlank() },
                isDaytime = cached.isDaytime,
                iconBitmap = iconBitmap,
                darkIconBitmap = darkIconBitmap,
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

    private fun loadCachedIconFile(iconFile: File): ImageBitmap? {
        if (!iconFile.isFile) return null
        return runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(iconFile.absolutePath, boundsOpts)
            val outW = boundsOpts.outWidth
            val outH = boundsOpts.outHeight
            if (outW <= 0 || outH <= 0) return@runCatching null
            var sample = 1
            while (outW / sample > MAX_ICON_DIMENSION_PX || outH / sample > MAX_ICON_DIMENSION_PX) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(iconFile.absolutePath, decodeOpts)?.asImageBitmap()
        }.getOrNull()
    }

    private fun saveCachedIconFile(appCtx: Context, fileName: String, imageBitmap: ImageBitmap?): Boolean {
        val iconFile = File(appCtx.filesDir, fileName)
        val iconTmp = File(appCtx.filesDir, "$fileName.tmp")
        val bmp = imageBitmap?.let { runCatching { it.asAndroidBitmap() }.getOrNull() }
        if (bmp == null || bmp.isRecycled) {
            try {
                if (iconFile.exists()) iconFile.delete()
            } catch (_: Throwable) {
            }
            return false
        }
        val compressed = try {
            FileOutputStream(iconTmp).use { fos ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
                fos.flush()
            }
            if (!iconTmp.renameTo(iconFile)) {
                iconTmp.copyTo(iconFile, overwrite = true)
                iconTmp.delete()
            }
            true
        } catch (_: Throwable) {
            try {
                iconTmp.delete()
            } catch (_: Throwable) {
            }
            false
        }
        return compressed
    }

    private fun saveCachedSnapshot(
        context: Context,
        snapshot: WeatherSnapshot,
        useFahrenheit: Boolean,
        manualLocation: String
    ) {
        if (!snapshot.temperatureDegrees.isFinite() || !snapshot.latitude.isFinite() || !snapshot.longitude.isFinite()) {
            return
        }
        val appCtx = context.applicationContext
        synchronized(snapshotCacheLock) {
            runCatching {
                val savedIcon = saveCachedIconFile(appCtx, CACHED_ICON_FILE_NAME, snapshot.iconBitmap)
                val savedDarkIcon = saveCachedIconFile(appCtx, CACHED_DARK_ICON_FILE_NAME, snapshot.darkIconBitmap)

                val payload = CachedWeatherSnapshotPayload(
                    providerKey = "google",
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
                    hasIcon = savedIcon,
                    hasDarkIcon = savedDarkIcon,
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
        apiKey: String,
        useFahrenheit: Boolean,
        manualLocation: String,
        previous: WeatherSnapshot? = null,
        forceFreshLocation: Boolean = false,
        includeSunTimes: Boolean = false
    ): WeatherUiState {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return WeatherUiState.MissingApiKey
        }
        val trimmedLocation = manualLocation.trim()
        val requestKey = WeatherFetchKey(
            apiKey = trimmedKey,
            useFahrenheit = useFahrenheit,
            manualLocation = trimmedLocation,
            includeSunTimes = includeSunTimes,
            forceFreshLocation = forceFreshLocation
        )
        val appContext = context.applicationContext
        val deferred = synchronized(inFlightLock) {
            val existing = inFlightFetches[requestKey]
            if (existing != null && existing.isActive) {
                LauncherLogger.d(TAG, "Joining in-flight weather fetch")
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
                        includeSunTimes = includeSunTimes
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
        includeSunTimes: Boolean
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
                val apiMsg = sanitizeErrorMessage(
                    runCatching {
                        LauncherJson.decodeFromString<GoogleWeatherErrorEnvelope>(body).error?.message
                    }.getOrNull(),
                    trimmedKey
                )
                return@withContext WeatherUiState.Error(
                    message = apiMsg ?: "Google Weather API error (HTTP $code)",
                    previous = previous,
                    isTransientNetworkError = code == 429 || code in 500..599
                )
            }

            val root = LauncherJson.decodeFromString<GoogleCurrentConditionsResponse>(body)
            val degrees = root.temperature?.degrees ?: Double.NaN
            if (!degrees.isFinite()) {
                return@withContext WeatherUiState.Error("Weather data unavailable", previous = previous)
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
            val iconBaseUri = condObj?.iconBaseUri?.trim().orEmpty()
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

            // Fetch light + dark condition icons & optional sunrise/sunset in parallel
            val (iconBitmap, darkIconBitmap, sunEvents) = coroutineScope {
                val iconDeferred = async {
                    if (iconBaseUri.isNotEmpty()) fetchIconBitmap(iconBaseUri, darkVariant = false) else null
                }
                val darkIconDeferred = async {
                    if (iconBaseUri.isNotEmpty()) fetchIconBitmap(iconBaseUri, darkVariant = true) else null
                }
                val sunDeferred = async {
                    if (includeSunTimes) {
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
                }
                Triple(iconDeferred.await(), darkIconDeferred.await(), sunDeferred.await())
            }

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
                iconBitmap = iconBitmap,
                darkIconBitmap = darkIconBitmap,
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
                    sanitizeErrorMessage(t.localizedMessage, trimmedKey) ?: "Unable to fetch weather"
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

    private fun buildIconUrl(iconBaseUri: String, darkVariant: Boolean): String {
        val stripped = iconBaseUri
            .removeSuffix(".png")
            .removeSuffix(".PNG")
            .removeSuffix("_dark")
        return if (darkVariant) "${stripped}_dark.png" else "$stripped.png"
    }

    private fun fetchIconBitmap(iconBaseUri: String, darkVariant: Boolean = false): ImageBitmap? {
        val urlStr = buildIconUrl(iconBaseUri, darkVariant)
        iconCache.get(urlStr)?.let { return it }
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5_000
                readTimeout = 5_000
            }
            if (conn.responseCode in 200..299) {
                val bytes = conn.inputStream.use { readStreamBounded(it, MAX_ICON_RESPONSE_BYTES) }
                    ?: return null
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
                val outW = boundsOpts.outWidth
                val outH = boundsOpts.outHeight
                if (outW <= 0 || outH <= 0) return null
                var sample = 1
                while (outW / sample > MAX_ICON_DIMENSION_PX || outH / sample > MAX_ICON_DIMENSION_PX) {
                    sample *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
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


