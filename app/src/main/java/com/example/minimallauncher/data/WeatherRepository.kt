package com.example.minimallauncher.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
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

    const val REFRESH_INTERVAL_MS = 60L * 60L * 1000L // 1 hour
    const val LOCATION_CHANGE_THRESHOLD_METERS = 10_000f // 10 km
    private const val LOCATION_LISTENER_MIN_TIME_MS = 5L * 60L * 1000L // 5 min
    private const val PASSIVE_LISTENER_MIN_TIME_MS = 60L * 1000L // 1 min
    private const val LAST_KNOWN_MAX_AGE_MS = 5L * 60L * 1000L // 5 min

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

    fun distanceMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Float {
        val results = FloatArray(1)
        Location.distanceBetween(lat1, lon1, lat2, lon2, results)
        return results[0]
    }

    /**
     * Registers low-power location updates with a 10 km minimum displacement so weather
     * refreshes dynamically while traveling. Returns a callback to unregister the listener.
     */
    @SuppressLint("MissingPermission")
    fun registerLocationChangeListener(
        context: Context,
        minDistanceMeters: Float = LOCATION_CHANGE_THRESHOLD_METERS,
        onLocationChanged: (Location) -> Unit
    ): () -> Unit {
        if (!hasLocationPermission(context)) return {}
        val lm = context.getSystemService(LocationManager::class.java) ?: return {}

        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                onLocationChanged(location)
            }

            @Deprecated("Deprecated in Android API")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

            override fun onProviderEnabled(provider: String) = Unit

            override fun onProviderDisabled(provider: String) = Unit
        }

        val registered = mutableListOf<String>()

        // 1. Passive provider (zero extra battery; piggybacks on Maps / system fixes)
        runCatching {
            if (lm.allProviders.contains(LocationManager.PASSIVE_PROVIDER)) {
                lm.requestLocationUpdates(
                    LocationManager.PASSIVE_PROVIDER,
                    PASSIVE_LISTENER_MIN_TIME_MS,
                    minDistanceMeters,
                    listener,
                    Looper.getMainLooper()
                )
                registered.add(LocationManager.PASSIVE_PROVIDER)
            }
        }

        // 2. Best low-power active provider (Fused on Android 12+, else Network)
        val activeCandidates = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.NETWORK_PROVIDER)
        }
        val activeProvider = activeCandidates.firstOrNull { provider ->
            runCatching {
                lm.allProviders.contains(provider) && lm.isProviderEnabled(provider)
            }.getOrDefault(false)
        }
        if (activeProvider != null) {
            runCatching {
                lm.requestLocationUpdates(
                    activeProvider,
                    LOCATION_LISTENER_MIN_TIME_MS,
                    minDistanceMeters,
                    listener,
                    Looper.getMainLooper()
                )
                registered.add(activeProvider)
            }
        }

        if (registered.isEmpty()) return {}
        return {
            runCatching { lm.removeUpdates(listener) }
        }
    }

    suspend fun getCurrentDeviceLocation(
        context: Context,
        forceFresh: Boolean = false
    ): Location? = withContext(Dispatchers.IO) {
        if (!hasLocationPermission(context)) return@withContext null
        getDeviceLocation(context, forceFresh = forceFresh)
    }

    suspend fun fetchCurrentWeather(
        context: Context,
        apiKey: String,
        useFahrenheit: Boolean,
        manualLocation: String,
        previous: WeatherSnapshot? = null,
        preResolvedLocation: Location? = null,
        forceFreshLocation: Boolean = false
    ): WeatherUiState = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return@withContext WeatherUiState.MissingApiKey
        }

        val coords = resolveLocation(
            context = context,
            manualLocation = manualLocation.trim(),
            preResolvedLocation = preResolvedLocation,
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
        manualLocation: String,
        preResolvedLocation: Location?,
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
        val loc = preResolvedLocation ?: getDeviceLocation(context, forceFresh = forceFreshLocation) ?: return null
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
