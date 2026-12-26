package com.anu.launcher.data

import android.net.Uri
import androidx.compose.runtime.Immutable
import com.anu.launcher.model.WeatherProviderOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

@Immutable
data class HourlyForecastPoint(
    val epochMillis: Long,
    val temperatureDegrees: Double,
    val conditionText: String,
    val conditionType: String? = null,
    val isDaytime: Boolean? = null,
    val rainProbabilityPercent: Int? = null
)

@Immutable
data class DailyForecastPoint(
    val date: LocalDate,
    val maxTempDegrees: Double,
    val minTempDegrees: Double,
    val conditionText: String,
    val conditionType: String? = null,
    val rainProbabilityPercent: Int? = null
)

@Immutable
data class WeatherExtendedForecast(
    val providerLabel: String,
    val unitSymbol: String,
    val hourly: List<HourlyForecastPoint>,
    val daily: List<DailyForecastPoint>,
    val fetchedAtMillis: Long
)

sealed interface WeatherForecastUiState {
    data object Loading : WeatherForecastUiState
    data class Loaded(val forecast: WeatherExtendedForecast) : WeatherForecastUiState
    data class Error(val message: String) : WeatherForecastUiState
}

@Serializable
private data class ForecastOpenMeteoHourlyDto(
    val time: List<Long> = emptyList(),
    val temperature_2m: List<Double?> = emptyList(),
    val precipitation_probability: List<Double?> = emptyList(),
    val weather_code: List<Int?> = emptyList(),
    val is_day: List<Int?> = emptyList()
)

@Serializable
private data class ForecastOpenMeteoDailyDto(
    val time: List<Long> = emptyList(),
    val weather_code: List<Int?> = emptyList(),
    val temperature_2m_max: List<Double?> = emptyList(),
    val temperature_2m_min: List<Double?> = emptyList(),
    val precipitation_probability_max: List<Double?> = emptyList()
)

@Serializable
private data class ForecastOpenMeteoResponse(
    val error: Boolean = false,
    val reason: String? = null,
    val hourly: ForecastOpenMeteoHourlyDto? = null,
    val daily: ForecastOpenMeteoDailyDto? = null
)

@Serializable
private data class ForecastGoogleErrorEnvelope(val error: ForecastGoogleErrorDetail? = null)

@Serializable
private data class ForecastGoogleErrorDetail(val message: String? = null)

@Serializable
private data class ForecastGoogleIntervalDto(val startTime: String? = null)

@Serializable
private data class ForecastGoogleDateDto(
    val year: Int? = null,
    val month: Int? = null,
    val day: Int? = null
)

@Serializable
private data class ForecastGoogleDegreesDto(val degrees: Double? = null)

@Serializable
private data class ForecastGoogleDescDto(val text: String? = null)

@Serializable
private data class ForecastGoogleConditionDto(
    val description: ForecastGoogleDescDto? = null,
    val type: String? = null
)

@Serializable
private data class ForecastGoogleProbDto(val percent: Int? = null)

@Serializable
private data class ForecastGooglePrecipDto(val probability: ForecastGoogleProbDto? = null)

@Serializable
private data class ForecastGoogleHourDto(
    val interval: ForecastGoogleIntervalDto? = null,
    val isDaytime: Boolean? = null,
    val weatherCondition: ForecastGoogleConditionDto? = null,
    val temperature: ForecastGoogleDegreesDto? = null,
    val precipitation: ForecastGooglePrecipDto? = null
)

@Serializable
private data class ForecastGoogleHoursResponse(
    val forecastHours: List<ForecastGoogleHourDto> = emptyList()
)

@Serializable
private data class ForecastGoogleDayPartDto(
    val weatherCondition: ForecastGoogleConditionDto? = null,
    val precipitation: ForecastGooglePrecipDto? = null
)

@Serializable
private data class ForecastGoogleDayDto(
    val interval: ForecastGoogleIntervalDto? = null,
    val displayDate: ForecastGoogleDateDto? = null,
    val daytimeForecast: ForecastGoogleDayPartDto? = null,
    val nighttimeForecast: ForecastGoogleDayPartDto? = null,
    val maxTemperature: ForecastGoogleDegreesDto? = null,
    val minTemperature: ForecastGoogleDegreesDto? = null
)

@Serializable
private data class ForecastGoogleDaysResponse(
    val forecastDays: List<ForecastGoogleDayDto> = emptyList()
)

@Serializable
private data class ForecastOwmErrorEnvelope(val message: String? = null)

@Serializable
private data class ForecastOwmWeatherDto(
    val id: Int? = null,
    val main: String? = null,
    val description: String? = null,
    val icon: String? = null
)

@Serializable
private data class ForecastOwmHourItemDto(
    val dt: Long? = null,
    val temp: Double? = null,
    val pop: Double? = null,
    val weather: List<ForecastOwmWeatherDto> = emptyList()
)

@Serializable
private data class ForecastOwmHourlyResponse(
    val data: List<ForecastOwmHourItemDto> = emptyList()
)

@Serializable
private data class ForecastOwmDailyTempDto(
    val min: Double? = null,
    val max: Double? = null
)

@Serializable
private data class ForecastOwmDayItemDto(
    val dt: Long? = null,
    val temp: ForecastOwmDailyTempDto? = null,
    val pop: Double? = null,
    val weather: List<ForecastOwmWeatherDto> = emptyList()
)

@Serializable
private data class ForecastOwmDailyResponse(
    val data: List<ForecastOwmDayItemDto> = emptyList()
)

object WeatherForecastRepository {

    private const val CACHE_TTL_MS = 30L * 60L * 1000L

    private data class CachedForecastEntry(
        val cacheKey: String,
        val forecast: WeatherExtendedForecast
    )

    @Volatile
    private var cachedEntry: CachedForecastEntry? = null

    fun clearMemoryCache() {
        cachedEntry = null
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
        val result = try {
            when (provider) {
                WeatherProviderOption.OPEN_METEO -> fetchOpenMeteoForecast(
                    latitude = latitude,
                    longitude = longitude,
                    useFahrenheit = useFahrenheit
                )
                WeatherProviderOption.GOOGLE -> fetchGoogleForecast(
                    apiKey = trimmedKey,
                    latitude = latitude,
                    longitude = longitude,
                    useFahrenheit = useFahrenheit
                )
                WeatherProviderOption.OPEN_WEATHER_MAP -> fetchOpenWeatherForecast(
                    apiKey = trimmedKey,
                    latitude = latitude,
                    longitude = longitude,
                    useFahrenheit = useFahrenheit
                )
            }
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

    private fun fetchOpenMeteoForecast(
        latitude: Double,
        longitude: Double,
        useFahrenheit: Boolean
    ): WeatherForecastUiState {
        val unitSymbol = if (useFahrenheit) "°F" else "°C"
        val tempUnitParam = if (useFahrenheit) "fahrenheit" else "celsius"
        val url = Uri.Builder()
            .scheme("https")
            .authority("api.open-meteo.com")
            .appendEncodedPath("v1/forecast")
            .appendQueryParameter("latitude", String.format(Locale.US, "%.5f", latitude))
            .appendQueryParameter("longitude", String.format(Locale.US, "%.5f", longitude))
            .appendQueryParameter("hourly", "temperature_2m,precipitation_probability,weather_code,is_day")
            .appendQueryParameter("daily", "weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max")
            .appendQueryParameter("temperature_unit", tempUnitParam)
            .appendQueryParameter("timeformat", "unixtime")
            .appendQueryParameter("timezone", "auto")
            .appendQueryParameter("forecast_days", "7")
            .build()
            .toString()

        val response = WeatherRepository.httpGet(url, connectTimeoutMs = 8_000, readTimeoutMs = 8_000)
        if (response.code !in 200..299) {
            val apiMsg = WeatherRepository.sanitizeErrorMessage(
                runCatching { LauncherJson.decodeFromString<ForecastOpenMeteoResponse>(response.body).reason }.getOrNull(),
                ""
            )
            return WeatherForecastUiState.Error(apiMsg ?: "Open-Meteo forecast error (HTTP ${response.code})")
        }
        val parsed = LauncherJson.decodeFromString<ForecastOpenMeteoResponse>(response.body)
        if (parsed.error) {
            return WeatherForecastUiState.Error(parsed.reason?.takeIf { it.isNotBlank() } ?: "Open-Meteo forecast error")
        }

        val nowMs = System.currentTimeMillis()
        val hourCutoffMs = nowMs - 55L * 60L * 1000L
        val hourlyDto = parsed.hourly
        val hourly = ArrayList<HourlyForecastPoint>(24)
        if (hourlyDto != null) {
            for (i in hourlyDto.time.indices) {
                val tsMs = hourlyDto.time[i] * 1000L
                if (tsMs < hourCutoffMs) continue
                val temp = hourlyDto.temperature_2m.getOrNull(i)?.takeIf { it.isFinite() } ?: continue
                val (condText, condType) = WeatherRepository.mapWmoWeatherCode(hourlyDto.weather_code.getOrNull(i))
                val rainProb = hourlyDto.precipitation_probability.getOrNull(i)
                    ?.takeIf { it.isFinite() }
                    ?.roundToInt()
                    ?.coerceIn(0, 100)
                val isDay = hourlyDto.is_day.getOrNull(i)?.let { it != 0 }
                hourly.add(
                    HourlyForecastPoint(
                        epochMillis = tsMs,
                        temperatureDegrees = temp,
                        conditionText = condText,
                        conditionType = condType,
                        isDaytime = isDay,
                        rainProbabilityPercent = rainProb
                    )
                )
                if (hourly.size >= 24) break
            }
        }

        val zone = ZoneId.systemDefault()
        val dailyDto = parsed.daily
        val daily = ArrayList<DailyForecastPoint>(7)
        if (dailyDto != null) {
            for (i in dailyDto.time.indices) {
                val maxT = dailyDto.temperature_2m_max.getOrNull(i)?.takeIf { it.isFinite() } ?: continue
                val minT = dailyDto.temperature_2m_min.getOrNull(i)?.takeIf { it.isFinite() } ?: continue
                val localDate = Instant.ofEpochSecond(dailyDto.time[i]).atZone(zone).toLocalDate()
                val (condText, condType) = WeatherRepository.mapWmoWeatherCode(dailyDto.weather_code.getOrNull(i))
                val rainProb = dailyDto.precipitation_probability_max.getOrNull(i)
                    ?.takeIf { it.isFinite() }
                    ?.roundToInt()
                    ?.coerceIn(0, 100)
                daily.add(
                    DailyForecastPoint(
                        date = localDate,
                        maxTempDegrees = maxT,
                        minTempDegrees = minT,
                        conditionText = condText,
                        conditionType = condType,
                        rainProbabilityPercent = rainProb
                    )
                )
                if (daily.size >= 7) break
            }
        }

        if (hourly.isEmpty() && daily.isEmpty()) {
            return WeatherForecastUiState.Error("Forecast data unavailable")
        }
        return WeatherForecastUiState.Loaded(
            WeatherExtendedForecast(
                providerLabel = WeatherProviderOption.OPEN_METEO.label,
                unitSymbol = unitSymbol,
                hourly = hourly,
                daily = daily,
                fetchedAtMillis = nowMs
            )
        )
    }

    private suspend fun fetchGoogleForecast(
        apiKey: String,
        latitude: Double,
        longitude: Double,
        useFahrenheit: Boolean
    ): WeatherForecastUiState = coroutineScope {
        val unitsSystem = if (useFahrenheit) "IMPERIAL" else "METRIC"
        val unitSymbol = if (useFahrenheit) "°F" else "°C"
        val latStr = String.format(Locale.US, "%.5f", latitude)
        val lonStr = String.format(Locale.US, "%.5f", longitude)

        val hoursUrl = Uri.Builder()
            .scheme("https")
            .authority("weather.googleapis.com")
            .appendEncodedPath("v1/forecast/hours:lookup")
            .appendQueryParameter("key", apiKey)
            .appendQueryParameter("location.latitude", latStr)
            .appendQueryParameter("location.longitude", lonStr)
            .appendQueryParameter("unitsSystem", unitsSystem)
            .appendQueryParameter("hours", "24")
            .appendQueryParameter("pageSize", "24")
            .build()
            .toString()

        val daysUrl = Uri.Builder()
            .scheme("https")
            .authority("weather.googleapis.com")
            .appendEncodedPath("v1/forecast/days:lookup")
            .appendQueryParameter("key", apiKey)
            .appendQueryParameter("location.latitude", latStr)
            .appendQueryParameter("location.longitude", lonStr)
            .appendQueryParameter("unitsSystem", unitsSystem)
            .appendQueryParameter("days", "7")
            .appendQueryParameter("pageSize", "7")
            .build()
            .toString()

        val hoursDeferred = async(Dispatchers.IO) {
            runCatching { WeatherRepository.httpGet(hoursUrl, connectTimeoutMs = 8_000, readTimeoutMs = 8_000) }
        }
        val daysDeferred = async(Dispatchers.IO) {
            runCatching { WeatherRepository.httpGet(daysUrl, connectTimeoutMs = 8_000, readTimeoutMs = 8_000) }
        }

        val hoursRes = hoursDeferred.await().getOrNull()
        val daysRes = daysDeferred.await().getOrNull()

        fun formatGoogleCondition(cond: ForecastGoogleConditionDto?): Pair<String, String?> {
            val text = cond?.description?.text?.trim().orEmpty().ifEmpty {
                cond?.type?.replace('_', ' ')?.lowercase()?.replaceFirstChar { it.uppercase() }.orEmpty()
            }.ifEmpty { "Forecast" }
            val type = cond?.type?.trim()?.takeIf { it.isNotEmpty() }
            return text to type
        }

        val hourly = ArrayList<HourlyForecastPoint>(24)
        if (hoursRes != null && hoursRes.code in 200..299) {
            val parsed = runCatching {
                LauncherJson.decodeFromString<ForecastGoogleHoursResponse>(hoursRes.body)
            }.getOrNull()
            parsed?.forecastHours?.forEach { h ->
                val instant = WeatherRepository.parseIsoInstant(h.interval?.startTime) ?: return@forEach
                val temp = h.temperature?.degrees?.takeIf { it.isFinite() } ?: return@forEach
                val (condText, condType) = formatGoogleCondition(h.weatherCondition)
                hourly.add(
                    HourlyForecastPoint(
                        epochMillis = instant.toEpochMilli(),
                        temperatureDegrees = temp,
                        conditionText = condText,
                        conditionType = condType,
                        isDaytime = h.isDaytime,
                        rainProbabilityPercent = h.precipitation?.probability?.percent?.takeIf { it in 0..100 }
                    )
                )
            }
        }

        val zone = ZoneId.systemDefault()
        val daily = ArrayList<DailyForecastPoint>(7)
        if (daysRes != null && daysRes.code in 200..299) {
            val parsed = runCatching {
                LauncherJson.decodeFromString<ForecastGoogleDaysResponse>(daysRes.body)
            }.getOrNull()
            parsed?.forecastDays?.forEach { d ->
                val maxT = d.maxTemperature?.degrees?.takeIf { it.isFinite() } ?: return@forEach
                val minT = d.minTemperature?.degrees?.takeIf { it.isFinite() } ?: return@forEach
                val dd = d.displayDate
                val localDate = if (dd?.year != null && dd.month != null && dd.day != null && dd.year > 0 && dd.month in 1..12 && dd.day in 1..31) {
                    runCatching { LocalDate.of(dd.year, dd.month, dd.day) }.getOrNull()
                } else {
                    null
                } ?: WeatherRepository.parseIsoInstant(d.interval?.startTime)?.atZone(zone)?.toLocalDate()
                    ?: return@forEach
                val part = d.daytimeForecast ?: d.nighttimeForecast
                val (condText, condType) = formatGoogleCondition(part?.weatherCondition)
                daily.add(
                    DailyForecastPoint(
                        date = localDate,
                        maxTempDegrees = maxT,
                        minTempDegrees = minT,
                        conditionText = condText,
                        conditionType = condType,
                        rainProbabilityPercent = part?.precipitation?.probability?.percent?.takeIf { it in 0..100 }
                    )
                )
            }
        }

        if (hourly.isEmpty() && daily.isEmpty()) {
            val errResp = listOfNotNull(hoursRes, daysRes).firstOrNull { it.code !in 200..299 }
            val apiMsg = errResp?.let { resp ->
                WeatherRepository.sanitizeErrorMessage(
                    runCatching { LauncherJson.decodeFromString<ForecastGoogleErrorEnvelope>(resp.body).error?.message }.getOrNull(),
                    apiKey
                ) ?: "Google Weather forecast error (HTTP ${resp.code})"
            }
            return@coroutineScope WeatherForecastUiState.Error(apiMsg ?: "Unable to load Google Weather forecast")
        }

        WeatherForecastUiState.Loaded(
            WeatherExtendedForecast(
                providerLabel = WeatherProviderOption.GOOGLE.label,
                unitSymbol = unitSymbol,
                hourly = hourly.take(24),
                daily = daily.take(7),
                fetchedAtMillis = System.currentTimeMillis()
            )
        )
    }

    private suspend fun fetchOpenWeatherForecast(
        apiKey: String,
        latitude: Double,
        longitude: Double,
        useFahrenheit: Boolean
    ): WeatherForecastUiState = coroutineScope {
        val unitsParam = if (useFahrenheit) "imperial" else "metric"
        val unitSymbol = if (useFahrenheit) "°F" else "°C"
        val latStr = String.format(Locale.US, "%.5f", latitude)
        val lonStr = String.format(Locale.US, "%.5f", longitude)

        val hoursUrl = Uri.Builder()
            .scheme("https")
            .authority("api.openweathermap.org")
            .appendEncodedPath("data/4.0/onecall/timeline/1h")
            .appendQueryParameter("lat", latStr)
            .appendQueryParameter("lon", lonStr)
            .appendQueryParameter("cnt", "24")
            .appendQueryParameter("units", unitsParam)
            .appendQueryParameter("appid", apiKey)
            .build()
            .toString()

        val daysUrl = Uri.Builder()
            .scheme("https")
            .authority("api.openweathermap.org")
            .appendEncodedPath("data/4.0/onecall/timeline/1day")
            .appendQueryParameter("lat", latStr)
            .appendQueryParameter("lon", lonStr)
            .appendQueryParameter("cnt", "7")
            .appendQueryParameter("units", unitsParam)
            .appendQueryParameter("appid", apiKey)
            .build()
            .toString()

        val hoursDeferred = async(Dispatchers.IO) {
            runCatching { WeatherRepository.httpGet(hoursUrl, connectTimeoutMs = 8_000, readTimeoutMs = 8_000) }
        }
        val daysDeferred = async(Dispatchers.IO) {
            runCatching { WeatherRepository.httpGet(daysUrl, connectTimeoutMs = 8_000, readTimeoutMs = 8_000) }
        }

        val hoursRes = hoursDeferred.await().getOrNull()
        val daysRes = daysDeferred.await().getOrNull()
        val zone = ZoneId.systemDefault()

        val hourly = ArrayList<HourlyForecastPoint>(24)
        if (hoursRes != null && hoursRes.code in 200..299) {
            val parsed = runCatching {
                LauncherJson.decodeFromString<ForecastOwmHourlyResponse>(hoursRes.body)
            }.getOrNull()
            parsed?.data?.forEach { h ->
                val dt = h.dt?.takeIf { it > 0L } ?: return@forEach
                val temp = h.temp?.takeIf { it.isFinite() } ?: return@forEach
                val w = h.weather.firstOrNull()
                val rawDesc = w?.description?.trim().orEmpty().ifEmpty { w?.main?.trim().orEmpty() }
                val condText = rawDesc.replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
                }.ifEmpty { "Forecast" }
                val condType = WeatherRepository.mapOwmConditionType(w?.id, w?.main)
                val iconCode = w?.icon?.trim()
                val isDay = when {
                    iconCode?.endsWith("d") == true -> true
                    iconCode?.endsWith("n") == true -> false
                    else -> {
                        val hr = Instant.ofEpochSecond(dt).atZone(zone).hour
                        hr in 6..18
                    }
                }
                val rainProb = h.pop?.takeIf { it.isFinite() }?.let { (it * 100.0).roundToInt().coerceIn(0, 100) }
                hourly.add(
                    HourlyForecastPoint(
                        epochMillis = dt * 1000L,
                        temperatureDegrees = temp,
                        conditionText = condText,
                        conditionType = condType,
                        isDaytime = isDay,
                        rainProbabilityPercent = rainProb
                    )
                )
            }
        }

        val daily = ArrayList<DailyForecastPoint>(7)
        if (daysRes != null && daysRes.code in 200..299) {
            val parsed = runCatching {
                LauncherJson.decodeFromString<ForecastOwmDailyResponse>(daysRes.body)
            }.getOrNull()
            parsed?.data?.forEach { d ->
                val dt = d.dt?.takeIf { it > 0L } ?: return@forEach
                val maxT = d.temp?.max?.takeIf { it.isFinite() } ?: return@forEach
                val minT = d.temp?.min?.takeIf { it.isFinite() } ?: return@forEach
                val w = d.weather.firstOrNull()
                val rawDesc = w?.description?.trim().orEmpty().ifEmpty { w?.main?.trim().orEmpty() }
                val condText = rawDesc.replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
                }.ifEmpty { "Forecast" }
                val condType = WeatherRepository.mapOwmConditionType(w?.id, w?.main)
                val rainProb = d.pop?.takeIf { it.isFinite() }?.let { (it * 100.0).roundToInt().coerceIn(0, 100) }
                daily.add(
                    DailyForecastPoint(
                        date = Instant.ofEpochSecond(dt).atZone(zone).toLocalDate(),
                        maxTempDegrees = maxT,
                        minTempDegrees = minT,
                        conditionText = condText,
                        conditionType = condType,
                        rainProbabilityPercent = rainProb
                    )
                )
            }
        }

        if (hourly.isEmpty() && daily.isEmpty()) {
            val errResp = listOfNotNull(hoursRes, daysRes).firstOrNull { it.code !in 200..299 }
            val apiMsg = errResp?.let { resp ->
                WeatherRepository.sanitizeErrorMessage(
                    runCatching { LauncherJson.decodeFromString<ForecastOwmErrorEnvelope>(resp.body).message }.getOrNull(),
                    apiKey
                ) ?: "OpenWeather forecast error (HTTP ${resp.code})"
            }
            return@coroutineScope WeatherForecastUiState.Error(apiMsg ?: "Unable to load OpenWeather forecast")
        }

        WeatherForecastUiState.Loaded(
            WeatherExtendedForecast(
                providerLabel = WeatherProviderOption.OPEN_WEATHER_MAP.label,
                unitSymbol = unitSymbol,
                hourly = hourly.take(24),
                daily = daily.take(7),
                fetchedAtMillis = System.currentTimeMillis()
            )
        )
    }
}
