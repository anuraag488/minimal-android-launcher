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
import org.json.JSONObject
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
    private const val MAX_HTTP_RESPONSE_BYTES = 512 * 1024
    private const val MAX_ICON_RESPONSE_BYTES = 256 * 1024
    private const val MAX_ICON_DIMENSION_PX = 512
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

    fun clearMemoryCaches() {
        iconCache.evictAll()
        reverseGeocodeCache.evictAll()
        cachedSunEntry = null
        cachedOwmForecastEntry = null
    }

    fun cancelInFlightFetches(exceptProvider: WeatherProviderOption? = null) {
        val toCancel = synchronized(inFlightLock) {
            val matching = ArrayList<Deferred<WeatherUiState>>()
            val it = inFlightFetches.entries.iterator()
            while (it.hasNext()) {
                val entry = it.next()
                if (exceptProvider == null || entry.key.provider != exceptProvider) {
                    matching.add(entry.value)
                    it.remove()
                }
            }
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
            val obj = JSONObject(rawJson)
            if (obj.optString("providerKey") != provider.storageKey) return@runCatching null
            if (!obj.has("useFahrenheit") || obj.optBoolean("useFahrenheit") != useFahrenheit) {
                return@runCatching null
            }
            val savedManualLoc = obj.optString("manualLocation", "").trim()
            if (!savedManualLoc.equals(manualLocation.trim(), ignoreCase = true)) {
                return@runCatching null
            }
            val fetchedAt = obj.optLong("fetchedAtMillis", 0L)
            val ageMs = System.currentTimeMillis() - fetchedAt
            if (fetchedAt <= 0L || ageMs !in 0L..maxAgeMs) return@runCatching null

            val temp = obj.optDouble("temperatureDegrees", Double.NaN)
            val lat = obj.optDouble("latitude", Double.NaN)
            val lon = obj.optDouble("longitude", Double.NaN)
            if (!temp.isFinite() || !lat.isFinite() || !lon.isFinite()) return@runCatching null

            val sunriseEpoch = obj.optLongOrNull("sunriseEpochMillis")
            val sunsetEpoch = obj.optLongOrNull("sunsetEpochMillis")
            val is24h = DateFormat.is24HourFormat(appCtx)
            val sunriseText = sunriseEpoch?.let { formatInstantLocalTime(Instant.ofEpochMilli(it), is24h) }
                ?: obj.optStringOrNull("sunriseTimeText")
            val sunsetText = sunsetEpoch?.let { formatInstantLocalTime(Instant.ofEpochMilli(it), is24h) }
                ?: obj.optStringOrNull("sunsetTimeText")

            val iconBitmap = if (obj.optBoolean("hasIcon", false)) {
                synchronized(snapshotCacheLock) {
                    val iconFile = File(appCtx.filesDir, CACHED_ICON_FILE_NAME)
                    if (iconFile.isFile) {
                        runCatching {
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
                    } else {
                        null
                    }
                }
            } else {
                null
            }

            WeatherSnapshot(
                temperatureDegrees = temp,
                feelsLikeDegrees = obj.optDoubleOrNull("feelsLikeDegrees"),
                maxTempDegrees = obj.optDoubleOrNull("maxTempDegrees"),
                minTempDegrees = obj.optDoubleOrNull("minTempDegrees"),
                unitSymbol = obj.optString("unitSymbol").ifBlank { if (useFahrenheit) "°F" else "°C" },
                conditionText = obj.optString("conditionText").ifBlank { "Current weather" },
                iconBitmap = iconBitmap,
                humidityPercent = obj.optIntOrNull("humidityPercent"),
                rainProbabilityPercent = obj.optIntOrNull("rainProbabilityPercent"),
                windSpeedText = obj.optStringOrNull("windSpeedText"),
                sunriseTimeText = sunriseText,
                sunsetTimeText = sunsetText,
                sunriseEpochMillis = sunriseEpoch,
                sunsetEpochMillis = sunsetEpoch,
                locationName = obj.optString("locationName").ifBlank { "Local Weather" },
                latitude = lat,
                longitude = lon,
                fetchedAtMillis = fetchedAt,
                usedCachedLocationFallback = obj.optBoolean("usedCachedLocationFallback", false)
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

                val obj = JSONObject().apply {
                    put("providerKey", provider.storageKey)
                    put("useFahrenheit", useFahrenheit)
                    put("manualLocation", manualLocation.trim())
                    put("temperatureDegrees", snapshot.temperatureDegrees)
                    snapshot.feelsLikeDegrees?.takeIf { it.isFinite() }?.let { put("feelsLikeDegrees", it) }
                    snapshot.maxTempDegrees?.takeIf { it.isFinite() }?.let { put("maxTempDegrees", it) }
                    snapshot.minTempDegrees?.takeIf { it.isFinite() }?.let { put("minTempDegrees", it) }
                    put("unitSymbol", snapshot.unitSymbol)
                    put("conditionText", snapshot.conditionText)
                    put("hasIcon", savedIcon)
                    snapshot.humidityPercent?.let { put("humidityPercent", it) }
                    snapshot.rainProbabilityPercent?.let { put("rainProbabilityPercent", it) }
                    snapshot.windSpeedText?.let { put("windSpeedText", it) }
                    snapshot.sunriseTimeText?.let { put("sunriseTimeText", it) }
                    snapshot.sunsetTimeText?.let { put("sunsetTimeText", it) }
                    snapshot.sunriseEpochMillis?.let { put("sunriseEpochMillis", it) }
                    snapshot.sunsetEpochMillis?.let { put("sunsetEpochMillis", it) }
                    put("locationName", snapshot.locationName)
                    put("latitude", snapshot.latitude)
                    put("longitude", snapshot.longitude)
                    put("fetchedAtMillis", snapshot.fetchedAtMillis)
                    put("usedCachedLocationFallback", snapshot.usedCachedLocationFallback)
                }
                appCtx
                    .getSharedPreferences(SNAPSHOT_PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_SNAPSHOT_JSON, obj.toString())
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
                val apiMsg = sanitizeErrorMessage(
                    runCatching {
                        JSONObject(body).optJSONObject("error")?.optString("message")
                    }.getOrNull(),
                    trimmedKey
                )
                return@withContext WeatherUiState.Error(
                    message = apiMsg ?: "Google Weather API error (HTTP $code)",
                    previous = previous,
                    isTransientNetworkError = code == 429 || code in 500..599
                )
            }

            val root = JSONObject(body)
            val tempObj = root.optJSONObject("temperature")
            val degrees = tempObj?.optDouble("degrees", Double.NaN) ?: Double.NaN
            if (degrees.isNaN()) {
                return@withContext WeatherUiState.Error("Weather data unavailable", previous = previous)
            }

            val feelsLike = root.optJSONObject("feelsLikeTemperature")
                ?.optDouble("degrees", Double.NaN)
                ?.takeIf { !it.isNaN() }

            val condObj = root.optJSONObject("weatherCondition")
            val condText = condObj?.optJSONObject("description")
                ?.optString("text")
                ?.trim()
                .orEmpty()
                .ifEmpty {
                    condObj?.optString("type")
                        ?.replace('_', ' ')
                        ?.lowercase()
                        ?.replaceFirstChar { it.uppercase() }
                        .orEmpty()
                }
            val iconBaseUri = condObj?.optString("iconBaseUri")?.trim().orEmpty()

            val humidity = if (root.has("relativeHumidity") && !root.isNull("relativeHumidity")) {
                root.optInt("relativeHumidity", -1).takeIf { it in 0..100 }
            } else {
                null
            }

            val rainProb = root.optJSONObject("precipitation")
                ?.optJSONObject("probability")
                ?.optInt("percent", -1)
                ?.takeIf { it in 0..100 }

            val historyObj = root.optJSONObject("currentConditionsHistory")
            val maxTemp = historyObj?.optJSONObject("maxTemperature")
                ?.optDouble("degrees", Double.NaN)
                ?.takeIf { !it.isNaN() }
            val minTemp = historyObj?.optJSONObject("minTemperature")
                ?.optDouble("degrees", Double.NaN)
                ?.takeIf { !it.isNaN() }

            val windObj = root.optJSONObject("wind")?.optJSONObject("speed")
            val windVal = windObj?.optDouble("value", Double.NaN)?.takeIf { !it.isNaN() }
            val windSpeedText = windVal?.let { speed ->
                val windUnit = when (windObj.optString("unit")) {
                    "MILES_PER_HOUR" -> "mph"
                    else -> "km/h"
                }
                "${speed.roundToInt()} $windUnit"
            }

            // Fetch condition icon & optional sunrise/sunset in parallel
            val (iconBitmap, sunEvents) = coroutineScope {
                val iconDeferred = async {
                    if (iconBaseUri.isNotEmpty()) fetchIconBitmap(iconBaseUri) else null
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
                iconDeferred.await() to sunDeferred.await()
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
            val days = JSONObject(response.body).optJSONArray("forecastDays") ?: return fallback
            val today = days.optJSONObject(0) ?: return fallback
            val sunObj = today.optJSONObject("sunEvents") ?: return fallback
            val sunriseIso = sunObj.optString("sunriseTime")
            val sunsetIso = sunObj.optString("sunsetTime")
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

    private fun extractOneCall4Record(root: JSONObject): JSONObject? {
        return root.optJSONObject("data") ?: root.optJSONArray("data")?.optJSONObject(0)
    }

    private suspend fun fetchOpenWeatherMap(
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
                val apiMsg = sanitizeErrorMessage(
                    runCatching {
                        JSONObject(body).optString("message")
                    }.getOrNull(),
                    apiKey
                )
                return WeatherUiState.Error(
                    message = apiMsg ?: "OpenWeatherMap One Call 4.0 error (HTTP $code)",
                    previous = previous,
                    isTransientNetworkError = code == 429 || code in 500..599
                )
            }

            val root = JSONObject(body)
            val dataObj = extractOneCall4Record(root)
                ?: return WeatherUiState.Error("Weather data unavailable", previous = previous)
            val degrees = dataObj.optDouble("temp", Double.NaN)
            if (degrees.isNaN()) {
                return WeatherUiState.Error("Weather data unavailable", previous = previous)
            }

            val feelsLike = dataObj.optDouble("feels_like", Double.NaN).takeIf { !it.isNaN() }
            val humidity = if (dataObj.has("humidity") && !dataObj.isNull("humidity")) {
                dataObj.optInt("humidity", -1).takeIf { it in 0..100 }
            } else {
                null
            }

            val weatherArr = dataObj.optJSONArray("weather")
            val firstCond = weatherArr?.optJSONObject(0)
            val rawDesc = firstCond?.optString("description")?.trim().orEmpty()
                .ifEmpty { firstCond?.optString("main")?.trim().orEmpty() }
            val condText = rawDesc.split(" ").filter { it.isNotEmpty() }.joinToString(" ") { word ->
                word.replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString() }
            }
            val iconCode = firstCond?.optString("icon")?.trim().orEmpty()

            val windVal = dataObj.optDouble("wind_speed", Double.NaN).takeIf { !it.isNaN() }
            val windSpeedText = windVal?.let { speed ->
                if (useFahrenheit) {
                    "${speed.roundToInt()} mph"
                } else {
                    "${(speed * 3.6).roundToInt()} km/h"
                }
            }

            val is24h = DateFormat.is24HourFormat(context)
            val sunriseSec = dataObj.optLong("sunrise", 0L).takeIf { it > 0L }
            val sunsetSec = dataObj.optLong("sunset", 0L).takeIf { it > 0L }
            val sunriseInstant = sunriseSec?.let { Instant.ofEpochSecond(it) }
            val sunsetInstant = sunsetSec?.let { Instant.ofEpochSecond(it) }

            val (iconBitmap, owmDaily) = coroutineScope {
                val iconDeferred = async {
                    if (iconCode.isNotEmpty()) {
                        fetchIconBitmap("https://openweathermap.org/img/wn/${iconCode}@2x.png")
                    } else {
                        null
                    }
                }
                val dailyDeferred = async {
                    if (includeForecastDetails) {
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
                }
                iconDeferred.await() to dailyDeferred.await()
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
                    sanitizeErrorMessage(t.localizedMessage, apiKey) ?: "Unable to fetch OpenWeatherMap One Call 4.0 weather"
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
            val today = extractOneCall4Record(JSONObject(response.body)) ?: return fallback

            val popPercent = if (today.has("pop") && !today.isNull("pop")) {
                val p = today.optDouble("pop", Double.NaN)
                if (!p.isNaN()) (p * 100.0).roundToInt().coerceIn(0, 100) else null
            } else {
                null
            }
            val tempObj = today.optJSONObject("temp")
            val maxT = tempObj?.optDouble("max", Double.NaN)?.takeIf { !it.isNaN() }
            val minT = tempObj?.optDouble("min", Double.NaN)?.takeIf { !it.isNaN() }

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
