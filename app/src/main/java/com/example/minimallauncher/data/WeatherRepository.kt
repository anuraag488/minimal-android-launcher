package com.example.minimallauncher.data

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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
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
    val locationName: String,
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

    const val REFRESH_INTERVAL_MS = 30L * 60L * 1000L // 30 minutes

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
        previous: WeatherSnapshot? = null
    ): WeatherUiState = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return@withContext WeatherUiState.MissingApiKey
        }

        val coords = resolveLocation(context, manualLocation.trim())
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
                    locationName = coords.displayName,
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

    private fun fetchIconBitmap(iconBaseUri: String): ImageBitmap? {
        val candidates = listOf("$iconBaseUri.png")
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
        manualLocation: String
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
        val loc = getDeviceLocation(context) ?: return null
        val cityName = reverseGeocodeName(context, loc.latitude, loc.longitude) ?: "Local Weather"
        return ResolvedCoordinates(loc.latitude, loc.longitude, cityName)
    }

    @SuppressLint("MissingPermission")
    private suspend fun getDeviceLocation(context: Context): Location? {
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

        if (bestLastKnown != null) {
            return bestLastKnown
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val activeProvider = providers.firstOrNull { provider ->
                runCatching { lm.isProviderEnabled(provider) }.getOrDefault(false)
            } ?: return null

            return withTimeoutOrNull(7_000L) {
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
        }
        return null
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
