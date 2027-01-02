package com.anu.launcher.data

import android.annotation.SuppressLint
import android.content.Context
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
import android.os.SystemClock
import android.util.LruCache
import androidx.core.content.ContextCompat
import com.anu.launcher.core.AppCoroutineScopes
import com.anu.launcher.core.runQuietly
import kotlinx.coroutines.async
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

@Serializable
private data class OpenMeteoGeocodingResultDto(
    val name: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val admin1: String? = null
)

@Serializable
private data class OpenMeteoGeocodingResponse(
    val results: List<OpenMeteoGeocodingResultDto> = emptyList()
)

@Serializable
private data class NominatimAddressDto(
    val city: String? = null,
    val town: String? = null,
    val village: String? = null,
    val municipality: String? = null,
    val suburb: String? = null,
    val city_district: String? = null,
    val county: String? = null,
    val state_district: String? = null,
    val state: String? = null
)

@Serializable
private data class NominatimPlaceDto(
    val lat: String? = null,
    val lon: String? = null,
    val name: String? = null,
    val address: NominatimAddressDto? = null
)

@Serializable
private data class CachedLocationPayload(
    val latitude: Double,
    val longitude: Double,
    val displayName: String,
    val savedAtMillis: Long
)

internal data class ResolvedCoordinates(
    val latitude: Double,
    val longitude: Double,
    val displayName: String,
    val isCachedFallback: Boolean = false,
    val savedAtMillis: Long = 0L
)

/**
 * Location acquisition, cached coordinate fallback, and on-device / Open-Meteo / Nominatim
 * forward & reverse geocoding extracted from [WeatherRepository].
 */
internal object WeatherGeocoder {

    private const val LAST_KNOWN_MAX_AGE_MS = 2L * 60L * 60L * 1000L // 2 hours for city-level weather
    private const val AUTO_CACHED_LOCATION_TTL_MS = 4L * 60L * 60L * 1000L // 4 hours before waking active provider
    private const val LOCATION_CACHE_FILE = "weather_location_cache.json"
    private const val LOCATION_CACHE_TEMP = "weather_location_cache.json.tmp"
    private val locationCacheLock = Any()
    private const val CACHED_LOCATION_MAX_AGE_MS = 14L * 24L * 60L * 60L * 1000L // 14 days
    private const val GEOCODE_USER_AGENT = "MinimalLauncher/3.0 (https://github.com/anuraag488/minimal-android-launcher)"
    private const val NOMINATIM_MIN_INTERVAL_MS = 1_100L

    private val nominatimThrottleLock = Any()

    @Volatile
    private var lastNominatimRequestElapsedMs: Long = -NOMINATIM_MIN_INTERVAL_MS

    private val forwardGeocodeCache = LruCache<String, ResolvedCoordinates>(24)
    private val reverseGeocodeCache = LruCache<String, String>(24)

    fun clearMemoryCaches() {
        forwardGeocodeCache.evictAll()
        reverseGeocodeCache.evictAll()
    }

    private suspend fun runLegacyGeocodeWithTimeout(
        timeoutMs: Long,
        block: () -> Address?
    ): Address? {
        val deferred = AppCoroutineScopes.io.async {
            runCatching(block).getOrNull()
        }
        return try {
            withTimeoutOrNull(timeoutMs) { deferred.await() }
        } finally {
            if (deferred.isActive) deferred.cancel()
        }
    }

    suspend fun resolveLocation(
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
            // Resolve city name via on-device Geocoder, falling back to Open-Meteo / Nominatim on de-Googled ROMs
            return forwardGeocodeLocation(context, manualLocation)
        }

        if (!WeatherRepository.hasLocationPermission(context)) return null
        val cachedFallback = loadLastResolvedLocation(context)
        val hasRecentCachedLocation = cachedFallback != null &&
            cachedFallback.savedAtMillis > 0L &&
            (System.currentTimeMillis() - cachedFallback.savedAtMillis) in 0L..AUTO_CACHED_LOCATION_TTL_MS
        val loc = getDeviceLocation(
            context = context,
            forceFresh = forceFreshLocation,
            hasCachedFallback = cachedFallback != null,
            preferPassiveOnly = !forceFreshLocation && hasRecentCachedLocation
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
            val closeCachedName = cachedFallback
                ?.takeIf {
                    abs(it.latitude - loc.latitude) < 0.03 &&
                        abs(it.longitude - loc.longitude) < 0.03 &&
                        it.displayName.isNotBlank() &&
                        it.displayName != "Local Weather"
                }
                ?.displayName
            val cityName = if (!forceFreshLocation && !Geocoder.isPresent() && closeCachedName != null) {
                closeCachedName
            } else {
                reverseGeocodeName(context, loc.latitude, loc.longitude)
                    ?: nearbyCachedName
                    ?: "Local Weather"
            }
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
        val filesDir = context.applicationContext.filesDir
        synchronized(locationCacheLock) {
            runQuietly {
                val payload = CachedLocationPayload(
                    latitude = latitude,
                    longitude = longitude,
                    displayName = displayName,
                    savedAtMillis = System.currentTimeMillis()
                )
                AtomicJsonFileStore.writeAtomicUtf8(
                    targetFile = File(filesDir, LOCATION_CACHE_FILE),
                    tempFile = File(filesDir, LOCATION_CACHE_TEMP),
                    payload = LauncherJson.encodeToString(payload)
                )
            }
        }
    }

    private fun loadLastResolvedLocation(context: Context): ResolvedCoordinates? {
        val file = File(context.applicationContext.filesDir, LOCATION_CACHE_FILE)
        val payload = synchronized(locationCacheLock) {
            if (!file.exists() || file.length() > 64L * 1024L) return@synchronized null
            runCatching {
                LauncherJson.decodeFromString<CachedLocationPayload>(file.readText(Charsets.UTF_8))
            }.getOrNull()
        } ?: return null
        val ageMs = System.currentTimeMillis() - payload.savedAtMillis
        if (payload.savedAtMillis <= 0L || ageMs !in 0L..CACHED_LOCATION_MAX_AGE_MS) {
            return null
        }
        if (!payload.latitude.isFinite() || !payload.longitude.isFinite() ||
            payload.latitude !in -90.0..90.0 || payload.longitude !in -180.0..180.0
        ) {
            return null
        }
        val name = payload.displayName.takeIf { it.isNotBlank() } ?: "Local Weather"
        val isStillFreshForAuto = ageMs in 0L..AUTO_CACHED_LOCATION_TTL_MS
        return ResolvedCoordinates(
            latitude = payload.latitude,
            longitude = payload.longitude,
            displayName = name,
            isCachedFallback = !isStillFreshForAuto,
            savedAtMillis = payload.savedAtMillis
        )
    }

    @SuppressLint("MissingPermission")
    private suspend fun getDeviceLocation(
        context: Context,
        forceFresh: Boolean = false,
        hasCachedFallback: Boolean = false,
        preferPassiveOnly: Boolean = false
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

        if (!forceFresh && (isLastKnownFresh || preferPassiveOnly)) {
            return bestLastKnown
        }

        fun isProviderReady(provider: String): Boolean = runCatching {
            lm.allProviders.contains(provider) && lm.isProviderEnabled(provider)
        }.getOrDefault(false)

        // Battery-friendly city-level lookup: prefer FUSED (API 31+) or NETWORK without racing
        // hardware GPS in parallel; only fall back to GPS when no low-power provider is available
        // and we have no cached/last-known coordinates at all.
        val lowPowerProvider = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.NETWORK_PROVIDER)
        }.firstOrNull(::isProviderReady)

        val enabledProviders = when {
            lowPowerProvider != null -> listOf(lowPowerProvider)
            bestLastKnown == null && !hasCachedFallback && isProviderReady(LocationManager.GPS_PROVIDER) ->
                listOf(LocationManager.GPS_PROVIDER)
            else -> emptyList()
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
            try {
                lm.getCurrentLocation(
                    provider,
                    signal,
                    ContextCompat.getMainExecutor(context)
                ) { location ->
                    if (cont.isActive) cont.resume(location)
                }
            } catch (t: Throwable) {
                if (t is kotlin.coroutines.cancellation.CancellationException) throw t
                if (cont.isActive) cont.resume(null)
            }
        } else {
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    runQuietly { lm.removeUpdates(this) }
                    if (cont.isActive) cont.resume(location)
                }

                @Deprecated("Deprecated in Android API 29")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

                override fun onProviderEnabled(provider: String) = Unit

                override fun onProviderDisabled(provider: String) = Unit
            }
            cont.invokeOnCancellation {
                runQuietly { lm.removeUpdates(listener) }
            }
            try {
                @Suppress("DEPRECATION")
                lm.requestSingleUpdate(provider, listener, Looper.getMainLooper())
            } catch (t: Throwable) {
                if (t is kotlin.coroutines.cancellation.CancellationException) throw t
                runQuietly { lm.removeUpdates(listener) }
                if (cont.isActive) cont.resume(null)
            }
        }
    }

    private suspend fun runDeviceGeocode(
        context: Context,
        locale: Locale,
        timeoutMs: Long,
        api33Call: (Geocoder, Geocoder.GeocodeListener) -> Unit,
        legacyCall: (Geocoder) -> Address?
    ): Address? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context.applicationContext, locale)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            withTimeoutOrNull(timeoutMs) {
                suspendCancellableCoroutine { cont ->
                    try {
                        api33Call(geocoder, object : Geocoder.GeocodeListener {
                            override fun onGeocode(addresses: MutableList<Address>) { if (cont.isActive) cont.resume(addresses.firstOrNull()) }
                            override fun onError(errorMessage: String?) { if (cont.isActive) cont.resume(null) }
                        })
                    } catch (t: Throwable) {
                        if (t is CancellationException) throw t
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
        } else {
            runLegacyGeocodeWithTimeout(timeoutMs) { legacyCall(geocoder) }
        }
    }

    private suspend fun forwardGeocode(context: Context, query: String): Address? =
        runDeviceGeocode(context, Locale.getDefault(), 5_000L,
            api33Call = { g, l -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) g.getFromLocationName(query, 1, l) },
            legacyCall = { g -> @Suppress("DEPRECATION") g.getFromLocationName(query, 1)?.firstOrNull() }
        )

    private suspend fun forwardGeocodeLocation(
        context: Context,
        query: String
    ): ResolvedCoordinates? {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return null
        val locale = Locale.getDefault()
        val cacheKey = "${trimmed.lowercase(Locale.ROOT)}|${locale.toLanguageTag()}"
        forwardGeocodeCache.get(cacheKey)?.let { return it }

        val deviceAddr = forwardGeocode(context, trimmed)
        val resolved = if (deviceAddr != null) {
            ResolvedCoordinates(
                latitude = deviceAddr.latitude,
                longitude = deviceAddr.longitude,
                displayName = formatAddressName(deviceAddr) ?: trimmed
            )
        } else {
            forwardGeocodeViaOpenMeteo(trimmed, locale)
                ?: forwardGeocodeViaNominatim(trimmed, locale)
        }
        return resolved?.also { forwardGeocodeCache.put(cacheKey, it) }
    }

    private fun forwardGeocodeViaOpenMeteo(
        query: String,
        locale: Locale
    ): ResolvedCoordinates? {
        val lang = locale.language.trim().lowercase(Locale.ROOT).ifEmpty { "en" }
        val urlStr = Uri.Builder()
            .scheme("https")
            .authority("geocoding-api.open-meteo.com")
            .appendEncodedPath("v1/search")
            .appendQueryParameter("name", query)
            .appendQueryParameter("count", "1")
            .appendQueryParameter("language", lang)
            .appendQueryParameter("format", "json")
            .build()
            .toString()

        return try {
            val response = WeatherRepository.httpGet(urlStr, connectTimeoutMs = 5_000, readTimeoutMs = 5_000)
            if (response.code !in 200..299) return null
            val first = LauncherJson
                .decodeFromString<OpenMeteoGeocodingResponse>(response.body)
                .results
                .firstOrNull() ?: return null
            val lat = first.latitude ?: return null
            val lon = first.longitude ?: return null
            if (!lat.isFinite() || !lon.isFinite() || lat !in -90.0..90.0 || lon !in -180.0..180.0) {
                return null
            }
            val displayName = first.name?.trim()?.takeIf { it.isNotEmpty() }
                ?: first.admin1?.trim()?.takeIf { it.isNotEmpty() }
                ?: query
            ResolvedCoordinates(latitude = lat, longitude = lon, displayName = displayName)
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            null
        }
    }

    private fun canIssueNominatimRequest(): Boolean {
        val now = SystemClock.elapsedRealtime()
        synchronized(nominatimThrottleLock) {
            if (now - lastNominatimRequestElapsedMs < NOMINATIM_MIN_INTERVAL_MS) {
                return false
            }
            lastNominatimRequestElapsedMs = now
            return true
        }
    }

    private fun forwardGeocodeViaNominatim(
        query: String,
        locale: Locale
    ): ResolvedCoordinates? {
        if (!canIssueNominatimRequest()) return null
        val urlStr = Uri.Builder()
            .scheme("https")
            .authority("nominatim.openstreetmap.org")
            .appendEncodedPath("search")
            .appendQueryParameter("q", query)
            .appendQueryParameter("format", "jsonv2")
            .appendQueryParameter("addressdetails", "1")
            .appendQueryParameter("limit", "1")
            .build()
            .toString()

        return try {
            val response = WeatherRepository.httpGet(
                urlStr = urlStr,
                connectTimeoutMs = 5_000,
                readTimeoutMs = 5_000,
                headers = mapOf(
                    "User-Agent" to GEOCODE_USER_AGENT,
                    "Accept-Language" to locale.toLanguageTag()
                )
            )
            if (response.code !in 200..299) return null
            val first = LauncherJson
                .decodeFromString<List<NominatimPlaceDto>>(response.body)
                .firstOrNull() ?: return null
            val lat = first.lat?.toDoubleOrNull() ?: return null
            val lon = first.lon?.toDoubleOrNull() ?: return null
            if (!lat.isFinite() || !lon.isFinite() || lat !in -90.0..90.0 || lon !in -180.0..180.0) {
                return null
            }
            val displayName = formatNominatimName(first) ?: query
            ResolvedCoordinates(latitude = lat, longitude = lon, displayName = displayName)
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            null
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

        val deviceName = runDeviceGeocode(context, locale, 4_000L,
            api33Call = { g, l -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) g.getFromLocation(latitude, longitude, 1, l) },
            legacyCall = { g -> @Suppress("DEPRECATION") g.getFromLocation(latitude, longitude, 1)?.firstOrNull() }
        )?.let(::formatAddressName)

        val resolvedName = deviceName ?: reverseGeocodeViaNominatim(latitude, longitude, locale)
        return resolvedName?.also { name ->
            reverseGeocodeCache.put(cacheKey, name)
        }
    }

    private fun reverseGeocodeViaNominatim(
        latitude: Double,
        longitude: Double,
        locale: Locale
    ): String? {
        if (!canIssueNominatimRequest()) return null
        val urlStr = Uri.Builder()
            .scheme("https")
            .authority("nominatim.openstreetmap.org")
            .appendEncodedPath("reverse")
            .appendQueryParameter("lat", String.format(Locale.US, "%.5f", latitude))
            .appendQueryParameter("lon", String.format(Locale.US, "%.5f", longitude))
            .appendQueryParameter("format", "jsonv2")
            .appendQueryParameter("zoom", "10")
            .appendQueryParameter("addressdetails", "1")
            .appendQueryParameter("layer", "address")
            .build()
            .toString()

        return try {
            val response = WeatherRepository.httpGet(
                urlStr = urlStr,
                connectTimeoutMs = 5_000,
                readTimeoutMs = 5_000,
                headers = mapOf(
                    "User-Agent" to GEOCODE_USER_AGENT,
                    "Accept-Language" to locale.toLanguageTag()
                )
            )
            if (response.code !in 200..299) return null
            val place = LauncherJson.decodeFromString<NominatimPlaceDto>(response.body)
            formatNominatimName(place)
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            null
        }
    }

    private fun formatNominatimName(place: NominatimPlaceDto): String? {
        val addr = place.address
        return listOfNotNull(
            addr?.city?.trim()?.takeIf { it.isNotEmpty() },
            addr?.town?.trim()?.takeIf { it.isNotEmpty() },
            addr?.village?.trim()?.takeIf { it.isNotEmpty() },
            addr?.municipality?.trim()?.takeIf { it.isNotEmpty() },
            addr?.suburb?.trim()?.takeIf { it.isNotEmpty() },
            addr?.city_district?.trim()?.takeIf { it.isNotEmpty() },
            addr?.county?.trim()?.takeIf { it.isNotEmpty() },
            addr?.state_district?.trim()?.takeIf { it.isNotEmpty() },
            addr?.state?.trim()?.takeIf { it.isNotEmpty() },
            place.name?.trim()?.takeIf { it.isNotEmpty() }
        ).firstOrNull()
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


