package com.anu.launcher.data

import android.content.Context
import com.anu.launcher.model.WeatherProviderOption
import kotlinx.coroutines.CancellationException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

internal data class WeatherCurrentRequest(
    val context: Context,
    val coords: ResolvedCoordinates,
    val apiKey: String,
    val useFahrenheit: Boolean,
    val manualLocation: String,
    val previous: WeatherSnapshot?,
    val forceFreshLocation: Boolean,
    val includeSunTimes: Boolean,
    val includeDailySummary: Boolean
)

internal data class WeatherForecastRequest(
    val apiKey: String,
    val latitude: Double,
    val longitude: Double,
    val useFahrenheit: Boolean
)

internal interface WeatherProviderAdapter {
    val provider: WeatherProviderOption
    suspend fun fetchCurrent(request: WeatherCurrentRequest): WeatherUiState
    suspend fun fetchForecast(request: WeatherForecastRequest): WeatherForecastUiState
    fun clearMemoryCaches() = Unit
}

internal object WeatherProviderRegistry {
    private val adapters: List<WeatherProviderAdapter> = listOf(
        GoogleWeatherProvider,
        OpenMeteoWeatherProvider,
        OpenWeatherMapProvider
    )

    fun adapterFor(provider: WeatherProviderOption): WeatherProviderAdapter = when (provider) {
        WeatherProviderOption.GOOGLE -> GoogleWeatherProvider
        WeatherProviderOption.OPEN_METEO -> OpenMeteoWeatherProvider
        WeatherProviderOption.OPEN_WEATHER_MAP -> OpenWeatherMapProvider
    }

    fun clearMemoryCaches() {
        adapters.forEach { it.clearMemoryCaches() }
    }
}

internal object WeatherProviderSupport {
    inline fun executeCurrentFetch(
        apiKeyToRedact: String,
        previous: WeatherSnapshot?,
        fallbackErrorMessage: String,
        block: () -> WeatherUiState
    ): WeatherUiState = try {
        block()
    } catch (t: Throwable) {
        if (t is CancellationException) throw t
        val isTransient = WeatherRepository.isTransientNetworkThrowable(t)
        WeatherUiState.Error(
            message = if (isTransient) {
                "No internet connection"
            } else {
                WeatherRepository.sanitizeErrorMessage(t.localizedMessage, apiKeyToRedact)
                    ?: fallbackErrorMessage
            },
            previous = previous,
            isTransientNetworkError = isTransient
        )
    }

    fun isSameWeatherDayAndLocation(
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

    fun formatInstantLocalTime(instant: Instant, is24Hour: Boolean): String? =
        runCatching { CalendarRepository.formatLocalTime(instant.toEpochMilli(), is24Hour) }.getOrNull()

    fun formatPrecip(amount: Double?, useImperial: Boolean): String? {
        val v = amount?.takeIf { it.isFinite() && it > 0.01 } ?: return null
        return if (useImperial) {
            String.format(Locale.US, "%.2f in", v)
        } else {
            String.format(Locale.US, "%.1f mm", v)
        }
    }

    fun formatVisibilityMeters(meters: Double?, useImperial: Boolean): String? {
        val m = meters?.takeIf { it.isFinite() && it > 0.0 } ?: return null
        val v = if (useImperial) m / 1609.344 else m / 1000.0
        val unit = if (useImperial) "mi" else "km"
        return if (v >= 10.0) "${v.roundToInt()} $unit" else String.format(Locale.US, "%.1f %s", v, unit)
    }

    fun httpGetQuietly(urlStr: String, timeoutMs: Int = 9_000): WeatherRepository.HttpResponse? = try {
        WeatherRepository.httpGet(urlStr, connectTimeoutMs = timeoutMs, readTimeoutMs = timeoutMs)
    } catch (t: Throwable) {
        if (t is CancellationException) throw t
        null
    }

    fun loadedForecast(
        unitSymbol: String,
        extras: CurrentForecastExtras,
        hourly: List<HourlyForecastPoint>,
        daily: List<DailyForecastPoint>,
        fetchedAtMillis: Long = System.currentTimeMillis()
    ): WeatherForecastUiState.Loaded = WeatherForecastUiState.Loaded(
        WeatherExtendedForecast(unitSymbol, extras, hourly.take(24), daily.take(7), fetchedAtMillis)
    )
}
