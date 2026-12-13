package com.anu.launcher.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.text.format.DateFormat
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import com.anu.launcher.model.WeatherProviderOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.coroutines.resume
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
    val fetchedAtMillis: Long
)

sealed interface WeatherUiState {
    data object MissingApiKey : WeatherUiState
    data object NeedsLocation : WeatherUiState
    data class Loading(val previous: WeatherSnapshot? = null) : WeatherUiState
    data class Loaded(val snapshot: WeatherSnapshot) : WeatherUiState
    data class Error(val message: String, val previous: WeatherSnapshot? = null) : WeatherUiState
}

private data class ResolvedCoordinates(
    val latitude: Double,
    val longitude: Double,
    val displayName: String
)

object WeatherRepository {

    private const val LAST_KNOWN_MAX_AGE_MS = 5L * 60L * 1000L // 5 min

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

    fun refreshIntervalMillis(minutes: Int): Long =
        minutes.coerceIn(15, 360).toLong() * 60L * 1000L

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
    ): WeatherUiState = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return@withContext WeatherUiState.MissingApiKey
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

        var connection: HttpURLConnection? = null
        try {
            connection = (URL(requestUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/json")
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (code !in 200..299) {
                val apiMsg = runCatching {
                    JSONObject(body).optJSONObject("error")?.optString("message")
                }.getOrNull()?.takeIf { it.isNotBlank() }
                return@withContext WeatherUiState.Error(
                    message = apiMsg ?: "Google Weather API error (HTTP $code)",
                    previous = previous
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
            val iconBitmap = if (iconBaseUri.isNotEmpty()) {
                fetchIconBitmap(iconBaseUri)
            } else {
                null
            }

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

            WeatherUiState.Loaded(
                WeatherSnapshot(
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
                    sunriseTimeText = sunEvents.sunriseText ?: previous?.sunriseTimeText,
                    sunsetTimeText = sunEvents.sunsetText ?: previous?.sunsetTimeText,
                    sunriseEpochMillis = sunEvents.sunriseEpochMillis ?: previous?.sunriseEpochMillis,
                    sunsetEpochMillis = sunEvents.sunsetEpochMillis ?: previous?.sunsetEpochMillis,
                    locationName = coords.displayName,
                    latitude = coords.latitude,
                    longitude = coords.longitude,
                    fetchedAtMillis = System.currentTimeMillis()
                )
            )
        } catch (t: Throwable) {
            WeatherUiState.Error(
                message = t.localizedMessage?.takeIf { it.isNotBlank() } ?: "Unable to fetch weather",
                previous = previous
            )
        } finally {
            connection?.disconnect()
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
        val existingEntry = cachedSunEntry
        val existing = existingEntry?.events ?: CachedSunEvents()
        if (!forceRefresh && existingEntry?.cacheKey == cacheKey && (existing.sunriseText != null || existing.sunsetText != null)) {
            return existing
        }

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

        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 7_000
                readTimeout = 7_000
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode !in 200..299) {
                return existing
            }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val days = JSONObject(body).optJSONArray("forecastDays") ?: return existing
            val today = days.optJSONObject(0) ?: return existing
            val sunObj = today.optJSONObject("sunEvents") ?: return existing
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
        } catch (_: Throwable) {
            existing
        } finally {
            conn?.disconnect()
        }
    }

    private fun parseIsoInstant(iso: String?): Instant? {
        val raw = iso?.trim().orEmpty()
        if (raw.isEmpty()) return null
        return runCatching { Instant.parse(raw) }.getOrNull()
    }

    private fun formatInstantLocalTime(instant: Instant, is24Hour: Boolean): String? {
        return runCatching {
            val local = instant.atZone(ZoneId.systemDefault())
            val pattern = if (is24Hour) "HH:mm" else "h:mm a"
            DateTimeFormatter.ofPattern(pattern, Locale.getDefault()).format(local)
        }.getOrNull()
    }

    private fun fetchOpenWeatherMap(
        context: Context,
        apiKey: String,
        coords: ResolvedCoordinates,
        useFahrenheit: Boolean,
        previous: WeatherSnapshot?,
        forceFresh: Boolean,
        includeForecastDetails: Boolean
    ): WeatherUiState {
        val units = if (useFahrenheit) "imperial" else "metric"
        val unitSymbol = if (useFahrenheit) "°F" else "°C"
        val requestUrl = Uri.Builder()
            .scheme("https")
            .authority("api.openweathermap.org")
            .appendEncodedPath("data/2.5/weather")
            .appendQueryParameter("lat", String.format(Locale.US, "%.5f", coords.latitude))
            .appendQueryParameter("lon", String.format(Locale.US, "%.5f", coords.longitude))
            .appendQueryParameter("appid", apiKey)
            .appendQueryParameter("units", units)
            .build()
            .toString()

        var connection: HttpURLConnection? = null
        try {
            connection = (URL(requestUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/json")
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (code !in 200..299) {
                val apiMsg = runCatching {
                    JSONObject(body).optString("message")
                }.getOrNull()?.takeIf { it.isNotBlank() }
                return WeatherUiState.Error(
                    message = apiMsg ?: "OpenWeatherMap error (HTTP $code)",
                    previous = previous
                )
            }

            val root = JSONObject(body)
            val mainObj = root.optJSONObject("main")
            val degrees = mainObj?.optDouble("temp", Double.NaN) ?: Double.NaN
            if (degrees.isNaN()) {
                return WeatherUiState.Error("Weather data unavailable", previous = previous)
            }

            val feelsLike = mainObj?.optDouble("feels_like", Double.NaN)?.takeIf { !it.isNaN() }
            val currentMaxTemp = mainObj?.optDouble("temp_max", Double.NaN)?.takeIf { !it.isNaN() }
            val currentMinTemp = mainObj?.optDouble("temp_min", Double.NaN)?.takeIf { !it.isNaN() }
            val humidity = if (mainObj != null && mainObj.has("humidity") && !mainObj.isNull("humidity")) {
                mainObj.optInt("humidity", -1).takeIf { it in 0..100 }
            } else {
                null
            }

            val weatherArr = root.optJSONArray("weather")
            val firstCond = weatherArr?.optJSONObject(0)
            val rawDesc = firstCond?.optString("description")?.trim().orEmpty()
                .ifEmpty { firstCond?.optString("main")?.trim().orEmpty() }
            val condText = rawDesc.split(" ").filter { it.isNotEmpty() }.joinToString(" ") { word ->
                word.replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString() }
            }
            val iconCode = firstCond?.optString("icon")?.trim().orEmpty()
            val iconBitmap = if (iconCode.isNotEmpty()) {
                fetchIconBitmap("https://openweathermap.org/img/wn/${iconCode}@2x.png")
            } else {
                null
            }

            val windVal = root.optJSONObject("wind")?.optDouble("speed", Double.NaN)?.takeIf { !it.isNaN() }
            val windSpeedText = windVal?.let { speed ->
                if (useFahrenheit) {
                    "${speed.roundToInt()} mph"
                } else {
                    "${(speed * 3.6).roundToInt()} km/h"
                }
            }

            val is24h = DateFormat.is24HourFormat(context)
            val sysObj = root.optJSONObject("sys")
            val sunriseSec = sysObj?.optLong("sunrise", 0L)?.takeIf { it > 0L }
            val sunsetSec = sysObj?.optLong("sunset", 0L)?.takeIf { it > 0L }
            val sunriseInstant = sunriseSec?.let { Instant.ofEpochSecond(it) }
            val sunsetInstant = sunsetSec?.let { Instant.ofEpochSecond(it) }

            val owmForecast = if (includeForecastDetails) {
                fetchOrGetCachedOwmForecast(
                    apiKey = apiKey,
                    latitude = coords.latitude,
                    longitude = coords.longitude,
                    units = units,
                    forceRefresh = forceFresh
                )
            } else {
                CachedOwmForecast()
            }

            val resolvedMaxTemp = owmForecast.maxTempDegrees?.let { maxOf(it, degrees) } ?: currentMaxTemp
            val resolvedMinTemp = owmForecast.minTempDegrees?.let { minOf(it, degrees) } ?: currentMinTemp
            val owmCity = root.optString("name")?.trim().orEmpty()
            val resolvedLocationName = if (
                coords.displayName.isBlank() ||
                coords.displayName.matches(Regex("^-?\\d+(\\.\\d+)?,\\s*-?\\d+(\\.\\d+)?$"))
            ) {
                owmCity.ifEmpty { coords.displayName }
            } else {
                coords.displayName
            }

            return WeatherUiState.Loaded(
                WeatherSnapshot(
                    temperatureDegrees = degrees,
                    feelsLikeDegrees = feelsLike,
                    maxTempDegrees = resolvedMaxTemp,
                    minTempDegrees = resolvedMinTemp,
                    unitSymbol = unitSymbol,
                    conditionText = condText.ifEmpty { "Current weather" },
                    iconBitmap = iconBitmap,
                    humidityPercent = humidity,
                    rainProbabilityPercent = owmForecast.rainProbabilityPercent,
                    windSpeedText = windSpeedText,
                    sunriseTimeText = sunriseInstant?.let { formatInstantLocalTime(it, is24h) } ?: previous?.sunriseTimeText,
                    sunsetTimeText = sunsetInstant?.let { formatInstantLocalTime(it, is24h) } ?: previous?.sunsetTimeText,
                    sunriseEpochMillis = sunriseInstant?.toEpochMilli() ?: previous?.sunriseEpochMillis,
                    sunsetEpochMillis = sunsetInstant?.toEpochMilli() ?: previous?.sunsetEpochMillis,
                    locationName = resolvedLocationName,
                    latitude = coords.latitude,
                    longitude = coords.longitude,
                    fetchedAtMillis = System.currentTimeMillis()
                )
            )
        } catch (t: Throwable) {
            return WeatherUiState.Error(
                message = t.localizedMessage?.takeIf { it.isNotBlank() } ?: "Unable to fetch OpenWeatherMap weather",
                previous = previous
            )
        } finally {
            connection?.disconnect()
        }
    }

    private fun fetchOrGetCachedOwmForecast(
        apiKey: String,
        latitude: Double,
        longitude: Double,
        units: String,
        forceRefresh: Boolean
    ): CachedOwmForecast {
        val locKey = String.format(Locale.US, "%.1f,%.1f", latitude, longitude)
        val cacheKey = "$locKey|$units"
        val now = System.currentTimeMillis()
        val existingEntry = cachedOwmForecastEntry
        val existing = existingEntry?.forecast ?: CachedOwmForecast()
        if (!forceRefresh && existingEntry?.cacheKey == cacheKey && (now - existingEntry.fetchedAtMillis) < OWM_FORECAST_CACHE_MS) {
            return existing
        }

        val urlStr = Uri.Builder()
            .scheme("https")
            .authority("api.openweathermap.org")
            .appendEncodedPath("data/2.5/forecast")
            .appendQueryParameter("lat", String.format(Locale.US, "%.5f", latitude))
            .appendQueryParameter("lon", String.format(Locale.US, "%.5f", longitude))
            .appendQueryParameter("cnt", "8")
            .appendQueryParameter("appid", apiKey)
            .appendQueryParameter("units", units)
            .build()
            .toString()

        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6_000
                readTimeout = 6_000
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode !in 200..299) {
                return existing
            }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val list = JSONObject(body).optJSONArray("list") ?: return existing
            var popPercent: Int? = null
            var maxT: Double? = null
            var minT: Double? = null
            for (i in 0 until list.length()) {
                val entry = list.optJSONObject(i) ?: continue
                if (i == 0 && entry.has("pop") && !entry.isNull("pop")) {
                    val p = entry.optDouble("pop", Double.NaN)
                    if (!p.isNaN()) {
                        popPercent = (p * 100.0).roundToInt().coerceIn(0, 100)
                    }
                }
                val m = entry.optJSONObject("main") ?: continue
                val hi = m.optDouble("temp_max", Double.NaN).takeIf { !it.isNaN() }
                    ?: m.optDouble("temp", Double.NaN).takeIf { !it.isNaN() }
                val lo = m.optDouble("temp_min", Double.NaN).takeIf { !it.isNaN() }
                    ?: m.optDouble("temp", Double.NaN).takeIf { !it.isNaN() }
                if (hi != null) maxT = if (maxT == null) hi else maxOf(maxT, hi)
                if (lo != null) minT = if (minT == null) lo else minOf(minT, lo)
            }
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
        } catch (_: Throwable) {
            existing
        } finally {
            conn?.disconnect()
        }
    }

    private fun fetchIconBitmap(iconBaseUri: String): ImageBitmap? {
        val candidates = if (iconBaseUri.endsWith(".png", ignoreCase = true)) {
            listOf(iconBaseUri)
        } else {
            listOf("$iconBaseUri.png")
        }
        for (urlStr in candidates) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5_000
                    readTimeout = 5_000
                }
                if (conn.responseCode in 200..299) {
                    val bmp = conn.inputStream.use { BitmapFactory.decodeStream(it) }
                    if (bmp != null) return bmp.asImageBitmap()
                }
            } catch (_: Throwable) {
                // Ignore icon failure and fall back to vector icon
            } finally {
                conn?.disconnect()
            }
        }
        return null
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
        val loc = getDeviceLocation(context, forceFresh = forceFreshLocation) ?: return null
        val cityName = reverseGeocodeName(context, loc.latitude, loc.longitude) ?: "Local Weather"
        return ResolvedCoordinates(loc.latitude, loc.longitude, cityName)
    }

    @SuppressLint("MissingPermission")
    private suspend fun getDeviceLocation(
        context: Context,
        forceFresh: Boolean = false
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

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val activeProvider = providers
                .filterNot { it == LocationManager.PASSIVE_PROVIDER }
                .firstOrNull { provider ->
                    runCatching {
                        lm.allProviders.contains(provider) && lm.isProviderEnabled(provider)
                    }.getOrDefault(false)
                }

            if (activeProvider != null) {
                val timeoutMs = if (bestLastKnown != null) 4_500L else 7_000L
                val fresh = withTimeoutOrNull(timeoutMs) {
                    suspendCancellableCoroutine { cont ->
                        val signal = CancellationSignal()
                        cont.invokeOnCancellation { signal.cancel() }
                        runCatching {
                            lm.getCurrentLocation(
                                activeProvider,
                                signal,
                                ContextCompat.getMainExecutor(context)
                            ) { location ->
                                if (cont.isActive) cont.resume(location)
                            }
                        }.onFailure {
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                }
                if (fresh != null) {
                    return fresh
                }
            }
        }
        return bestLastKnown
    }

    private suspend fun forwardGeocode(context: Context, query: String): Address? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.getDefault())
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            withTimeoutOrNull(5_000L) {
                suspendCancellableCoroutine { cont ->
                    runCatching {
                        geocoder.getFromLocationName(query, 1) { list ->
                            if (cont.isActive) cont.resume(list.firstOrNull())
                        }
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
        } else {
            runCatching {
                @Suppress("DEPRECATION")
                geocoder.getFromLocationName(query, 1)?.firstOrNull()
            }.getOrNull()
        }
    }

    private suspend fun reverseGeocodeName(
        context: Context,
        latitude: Double,
        longitude: Double
    ): String? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.getDefault())
        val addr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            withTimeoutOrNull(4_000L) {
                suspendCancellableCoroutine<Address?> { cont ->
                    runCatching {
                        geocoder.getFromLocation(latitude, longitude, 1) { list ->
                            if (cont.isActive) cont.resume(list.firstOrNull())
                        }
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
        } else {
            runCatching {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
            }.getOrNull()
        }
        return addr?.let(::formatAddressName)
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
