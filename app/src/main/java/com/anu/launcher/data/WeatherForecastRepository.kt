package com.anu.launcher.data

import androidx.compose.runtime.Immutable
import com.anu.launcher.model.WeatherProviderOption
import com.anu.launcher.core.AppCoroutineScopes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.Locale

@Immutable
data class CurrentForecastExtras(
    val uvIndex: Double? = null,
    val dewPointDegrees: Double? = null,
    val pressureHpa: Int? = null,
    val cloudCoverPercent: Int? = null,
    val visibilityText: String? = null,
    val windDirectionDegrees: Int? = null,
    val windGustsText: String? = null,
    val precipitationAmountText: String? = null,
    val sunriseEpochMillis: Long? = null,
    val sunsetEpochMillis: Long? = null
)

@Immutable
data class HourlyForecastPoint(
    val epochMillis: Long,
    val temperatureDegrees: Double,
    val feelsLikeDegrees: Double? = null,
    val conditionText: String,
    val conditionType: String? = null,
    val isDaytime: Boolean? = null,
    val rainProbabilityPercent: Int? = null,
    val precipitationAmountText: String? = null,
    val humidityPercent: Int? = null,
    val windSpeedText: String? = null,
    val uvIndex: Double? = null
)

@Immutable
data class DailyForecastPoint(
    val date: LocalDate,
    val maxTempDegrees: Double,
    val minTempDegrees: Double,
    val conditionText: String,
    val conditionType: String? = null,
    val rainProbabilityPercent: Int? = null,
    val precipitationAmountText: String? = null,
    val uvIndexMax: Double? = null,
    val windSpeedMaxText: String? = null,
    val sunriseEpochMillis: Long? = null,
    val sunsetEpochMillis: Long? = null
)

@Immutable
data class WeatherExtendedForecast(
    val unitSymbol: String,
    val currentExtras: CurrentForecastExtras = CurrentForecastExtras(),
    val hourly: List<HourlyForecastPoint>,
    val daily: List<DailyForecastPoint>,
    val fetchedAtMillis: Long
)

sealed interface WeatherForecastUiState {
    data object Loading : WeatherForecastUiState
    data class Loaded(val forecast: WeatherExtendedForecast) : WeatherForecastUiState
    data class Error(val message: String) : WeatherForecastUiState
}

object WeatherForecastRepository {

    private const val CACHE_TTL_MS = 30L * 60L * 1000L

    private data class CachedForecastEntry(
        val cacheKey: String,
        val forecast: WeatherExtendedForecast
    )

    private val fetchScope get() = AppCoroutineScopes.io
    private val inFlightLock = Any()
    private val inFlightFetches = HashMap<String, Deferred<WeatherForecastUiState>>()

    @Volatile
    private var cachedEntry: CachedForecastEntry? = null

    fun clearMemoryCache() {
        cachedEntry = null
    }

    fun cancelInFlightFetches() {
        val active = synchronized(inFlightLock) {
            val copy = inFlightFetches.values.toList()
            inFlightFetches.clear()
            copy
        }
        active.forEach { it.cancel() }
    }

    fun getCachedForecast(
        provider: WeatherProviderOption,
        latitude: Double,
        longitude: Double,
        useFahrenheit: Boolean
    ): WeatherExtendedForecast? {
        val key = buildCacheKey(provider, latitude, longitude, useFahrenheit)
        val entry = cachedEntry?.takeIf { it.cacheKey == key } ?: return null
        val age = System.currentTimeMillis() - entry.forecast.fetchedAtMillis
        return if (age in 0L until CACHE_TTL_MS) entry.forecast else null
    }

    private fun buildCacheKey(
        provider: WeatherProviderOption,
        latitude: Double,
        longitude: Double,
        useFahrenheit: Boolean
    ): String = "${provider.storageKey}|${String.format(Locale.US, "%.2f,%.2f", latitude, longitude)}|$useFahrenheit"

    suspend fun fetchExtendedForecast(
        provider: WeatherProviderOption,
        apiKey: String,
        latitude: Double,
        longitude: Double,
        useFahrenheit: Boolean,
        forceRefresh: Boolean = false
    ): WeatherForecastUiState = withContext(Dispatchers.IO) {
        val cacheKey = buildCacheKey(provider, latitude, longitude, useFahrenheit)
        if (!forceRefresh) {
            getCachedForecast(provider, latitude, longitude, useFahrenheit)?.let {
                return@withContext WeatherForecastUiState.Loaded(it)
            }
        }
        val trimmedKey = apiKey.trim()
        if (provider.requiresApiKey && trimmedKey.isBlank()) {
            return@withContext WeatherForecastUiState.Error(
                "API key required for ${provider.label} forecast"
            )
        }
        val requestKey = "$cacheKey|${trimmedKey.hashCode()}|$forceRefresh"
        val deferred = synchronized(inFlightLock) {
            inFlightFetches[requestKey]?.takeIf { it.isActive } ?: run {
                val created = fetchScope.async {
                    val result = try {
                        WeatherProviderRegistry.adapterFor(provider).fetchForecast(
                            WeatherForecastRequest(
                                apiKey = trimmedKey,
                                latitude = latitude,
                                longitude = longitude,
                                useFahrenheit = useFahrenheit
                            )
                        )
                    } catch (t: Throwable) {
                        if (t is CancellationException) throw t
                        val msg = if (WeatherRepository.isTransientNetworkThrowable(t)) {
                            "No internet connection"
                        } else {
                            WeatherRepository.sanitizeErrorMessage(t.localizedMessage, trimmedKey)
                                ?: "Unable to load forecast"
                        }
                        WeatherForecastUiState.Error(msg)
                    }
                    if (result is WeatherForecastUiState.Loaded) {
                        cachedEntry = CachedForecastEntry(cacheKey = cacheKey, forecast = result.forecast)
                    }
                    result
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
        deferred.await()
    }

}
