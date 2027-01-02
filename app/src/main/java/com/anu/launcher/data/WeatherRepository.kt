package com.anu.launcher.data
import com.anu.launcher.core.LauncherLogger
import com.anu.launcher.core.AppCoroutineScopes


import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.text.format.DateFormat
import androidx.core.content.ContextCompat
import com.anu.launcher.model.WeatherProviderOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.io.InterruptedIOException
import java.net.ConnectException
import java.io.File
import java.net.HttpURLConnection
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.time.Instant
import java.util.Locale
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

object WeatherRepository {

    private const val TAG = "WeatherRepository"
    private const val SNAPSHOT_CACHE_FILE = "weather_snapshot_cache.json"
    private const val SNAPSHOT_CACHE_TEMP = "weather_snapshot_cache.json.tmp"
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

    fun clearMemoryCaches() {
        WeatherGeocoder.clearMemoryCaches()
        WeatherProviderRegistry.clearMemoryCaches()
        WeatherForecastRepository.clearMemoryCache()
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
                val file = File(appCtx.filesDir, SNAPSHOT_CACHE_FILE)
                if (!file.exists() || file.length() > 512L * 1024L) null else file.readText(Charsets.UTF_8)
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
            val sunriseText = cached.sunriseEpochMillis?.let { WeatherProviderSupport.formatInstantLocalTime(Instant.ofEpochMilli(it), is24h) }
                ?: cached.sunriseTimeText?.takeIf { it.isNotBlank() }
            val sunsetText = cached.sunsetEpochMillis?.let { WeatherProviderSupport.formatInstantLocalTime(Instant.ofEpochMilli(it), is24h) }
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
                AtomicJsonFileStore.writeAtomicUtf8(
                    targetFile = File(appCtx.filesDir, SNAPSHOT_CACHE_FILE),
                    tempFile = File(appCtx.filesDir, SNAPSHOT_CACHE_TEMP),
                    payload = LauncherJson.encodeToString(payload)
                )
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

        WeatherProviderRegistry.adapterFor(provider).fetchCurrent(
            WeatherCurrentRequest(
                context = context,
                coords = coords,
                apiKey = trimmedKey,
                useFahrenheit = useFahrenheit,
                manualLocation = manualLocation,
                previous = previous,
                forceFreshLocation = forceFreshLocation,
                includeSunTimes = includeSunTimes,
                includeDailySummary = includeDailySummary
            )
        )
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

    internal fun parseIsoInstant(iso: String?): Instant? {
        val raw = iso?.trim().orEmpty()
        if (raw.isEmpty()) return null
        return runCatching { Instant.parse(raw) }.getOrNull()
    }

    internal fun cacheAndLoad(
        context: Context,
        provider: WeatherProviderOption,
        snapshot: WeatherSnapshot,
        useFahrenheit: Boolean,
        manualLocation: String
    ): WeatherUiState.Loaded {
        saveCachedSnapshot(context, provider, snapshot, useFahrenheit, manualLocation.trim())
        return WeatherUiState.Loaded(snapshot)
    }

}
