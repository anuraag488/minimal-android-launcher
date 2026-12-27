package com.anu.launcher.data

import android.net.Uri
import androidx.compose.runtime.Immutable
import com.anu.launcher.model.WeatherProviderOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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
    val providerLabel: String,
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

@Serializable
private data class ForecastOpenMeteoCurrentDto(
    val surface_pressure: Double? = null,
    val cloud_cover: Double? = null,
    val dew_point_2m: Double? = null,
    val wind_direction_10m: Double? = null,
    val wind_gusts_10m: Double? = null,
    val precipitation: Double? = null
)

@Serializable
private data class ForecastOpenMeteoHourlyDto(
    val time: List<Long> = emptyList(),
    val temperature_2m: List<Double?> = emptyList(),
    val apparent_temperature: List<Double?> = emptyList(),
    val relative_humidity_2m: List<Double?> = emptyList(),
    val precipitation_probability: List<Double?> = emptyList(),
    val precipitation: List<Double?> = emptyList(),
    val weather_code: List<Int?> = emptyList(),
    val wind_speed_10m: List<Double?> = emptyList(),
    val uv_index: List<Double?> = emptyList(),
    val visibility: List<Double?> = emptyList(),
    val is_day: List<Int?> = emptyList()
)

@Serializable
private data class ForecastOpenMeteoDailyDto(
    val time: List<Long> = emptyList(),
    val weather_code: List<Int?> = emptyList(),
    val temperature_2m_max: List<Double?> = emptyList(),
    val temperature_2m_min: List<Double?> = emptyList(),
    val precipitation_probability_max: List<Double?> = emptyList(),
    val precipitation_sum: List<Double?> = emptyList(),
    val uv_index_max: List<Double?> = emptyList(),
    val wind_speed_10m_max: List<Double?> = emptyList(),
    val sunrise: List<Long?> = emptyList(),
    val sunset: List<Long?> = emptyList()
)

@Serializable
private data class ForecastOpenMeteoResponse(
    val error: Boolean = false,
    val reason: String? = null,
    val current: ForecastOpenMeteoCurrentDto? = null,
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
private data class ForecastGoogleQpfDto(val quantity: Double? = null, val unit: String? = null)

@Serializable
private data class ForecastGooglePrecipDto(
    val probability: ForecastGoogleProbDto? = null,
    val qpf: ForecastGoogleQpfDto? = null
)

@Serializable
private data class ForecastGoogleWindSpeedDto(val value: Double? = null, val unit: String? = null)

@Serializable
private data class ForecastGoogleWindDirDto(val degrees: Int? = null)

@Serializable
private data class ForecastGoogleWindDto(
    val speed: ForecastGoogleWindSpeedDto? = null,
    val gust: ForecastGoogleWindSpeedDto? = null,
    val direction: ForecastGoogleWindDirDto? = null
)

@Serializable
private data class ForecastGooglePressureDto(val meanSeaLevelMillibars: Double? = null)

@Serializable
private data class ForecastGoogleVisibilityDto(val distance: Double? = null, val unit: String? = null)

@Serializable
private data class ForecastGoogleSunEventsDto(
    val sunriseTime: String? = null,
    val sunsetTime: String? = null
)

@Serializable
private data class ForecastGoogleHourDto(
    val interval: ForecastGoogleIntervalDto? = null,
    val isDaytime: Boolean? = null,
    val weatherCondition: ForecastGoogleConditionDto? = null,
    val temperature: ForecastGoogleDegreesDto? = null,
    val feelsLikeTemperature: ForecastGoogleDegreesDto? = null,
    val dewPoint: ForecastGoogleDegreesDto? = null,
    val relativeHumidity: Int? = null,
    val uvIndex: Int? = null,
    val cloudCover: Int? = null,
    val airPressure: ForecastGooglePressureDto? = null,
    val visibility: ForecastGoogleVisibilityDto? = null,
    val wind: ForecastGoogleWindDto? = null,
    val precipitation: ForecastGooglePrecipDto? = null
)

@Serializable
private data class ForecastGoogleHoursResponse(
    val forecastHours: List<ForecastGoogleHourDto> = emptyList()
)

@Serializable
private data class ForecastGoogleDayPartDto(
    val weatherCondition: ForecastGoogleConditionDto? = null,
    val precipitation: ForecastGooglePrecipDto? = null,
    val wind: ForecastGoogleWindDto? = null,
    val uvIndex: Int? = null
)

@Serializable
private data class ForecastGoogleDayDto(
    val interval: ForecastGoogleIntervalDto? = null,
    val displayDate: ForecastGoogleDateDto? = null,
    val sunEvents: ForecastGoogleSunEventsDto? = null,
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
    val feels_like: Double? = null,
    val pressure: Double? = null,
    val humidity: Double? = null,
    val dew_point: Double? = null,
    val uvi: Double? = null,
    val clouds: Double? = null,
    val visibility: Double? = null,
    val wind_speed: Double? = null,
    val wind_deg: Double? = null,
    val wind_gust: Double? = null,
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
    val sunrise: Long? = null,
    val sunset: Long? = null,
    val temp: ForecastOwmDailyTempDto? = null,
    val wind_speed: Double? = null,
    val uvi: Double? = null,
    val pop: Double? = null,
    val rain: Double? = null,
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

    private val fetchScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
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

    private fun formatPrecip(amount: Double?, useImperial: Boolean): String? {
        val v = amount?.takeIf { it.isFinite() && it > 0.01 } ?: return null
        return if (useImperial) {
            String.format(Locale.US, "%.2f in", v)
        } else {
            String.format(Locale.US, "%.1f mm", v)
        }
    }

    private fun formatVisibilityMeters(meters: Double?, useImperial: Boolean): String? {
        val m = meters?.takeIf { it.isFinite() && it > 0.0 } ?: return null
        return if (useImperial) {
            val miles = m / 1609.344
            if (miles >= 10.0) "${miles.roundToInt()} mi" else String.format(Locale.US, "%.1f mi", miles)
        } else {
            val km = m / 1000.0
            if (km >= 10.0) "${km.roundToInt()} km" else String.format(Locale.US, "%.1f km", km)
        }
    }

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

    private fun fetchOpenMeteoForecast(
        latitude: Double,
        longitude: Double,
        useFahrenheit: Boolean
    ): WeatherForecastUiState {
        val unitSymbol = if (useFahrenheit) "°F" else "°C"
        val tempUnitParam = if (useFahrenheit) "fahrenheit" else "celsius"
        val windUnitParam = if (useFahrenheit) "mph" else "kmh"
        val windLabel = if (useFahrenheit) "mph" else "km/h"
        val precipUnitParam = if (useFahrenheit) "inch" else "mm"

        val url = Uri.Builder()
            .scheme("https")
            .authority("api.open-meteo.com")
            .appendEncodedPath("v1/forecast")
            .appendQueryParameter("latitude", String.format(Locale.US, "%.5f", latitude))
            .appendQueryParameter("longitude", String.format(Locale.US, "%.5f", longitude))
            .appendQueryParameter("current", "surface_pressure,cloud_cover,dew_point_2m,wind_direction_10m,wind_gusts_10m,precipitation")
            .appendQueryParameter("hourly", "temperature_2m,apparent_temperature,relative_humidity_2m,precipitation_probability,precipitation,weather_code,wind_speed_10m,uv_index,visibility,is_day")
            .appendQueryParameter("daily", "weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,precipitation_sum,uv_index_max,wind_speed_10m_max,sunrise,sunset")
            .appendQueryParameter("temperature_unit", tempUnitParam)
            .appendQueryParameter("wind_speed_unit", windUnitParam)
            .appendQueryParameter("precipitation_unit", precipUnitParam)
            .appendQueryParameter("timeformat", "unixtime")
            .appendQueryParameter("timezone", "auto")
            .appendQueryParameter("forecast_days", "7")
            .build()
            .toString()

        val response = WeatherRepository.httpGet(url, connectTimeoutMs = 9_000, readTimeoutMs = 9_000)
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
        var currentVisibilityMeters: Double? = null
        var currentUvIndex: Double? = null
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
                val uv = hourlyDto.uv_index.getOrNull(i)?.takeIf { it.isFinite() && it >= 0.0 }
                val vis = hourlyDto.visibility.getOrNull(i)?.takeIf { it.isFinite() && it > 0.0 }
                if (hourly.isEmpty()) {
                    currentVisibilityMeters = vis
                    currentUvIndex = uv
                }
                val windText = hourlyDto.wind_speed_10m.getOrNull(i)?.takeIf { it.isFinite() }?.let {
                    "${it.roundToInt()} $windLabel"
                }
                hourly.add(
                    HourlyForecastPoint(
                        epochMillis = tsMs,
                        temperatureDegrees = temp,
                        feelsLikeDegrees = hourlyDto.apparent_temperature.getOrNull(i)?.takeIf { it.isFinite() },
                        conditionText = condText,
                        conditionType = condType,
                        isDaytime = isDay,
                        rainProbabilityPercent = rainProb,
                        precipitationAmountText = formatPrecip(hourlyDto.precipitation.getOrNull(i), useFahrenheit),
                        humidityPercent = hourlyDto.relative_humidity_2m.getOrNull(i)?.takeIf { it.isFinite() }?.roundToInt()?.coerceIn(0, 100),
                        windSpeedText = windText,
                        uvIndex = uv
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
                val maxWindText = dailyDto.wind_speed_10m_max.getOrNull(i)?.takeIf { it.isFinite() }?.let {
                    "${it.roundToInt()} $windLabel"
                }
                daily.add(
                    DailyForecastPoint(
                        date = localDate,
                        maxTempDegrees = maxT,
                        minTempDegrees = minT,
                        conditionText = condText,
                        conditionType = condType,
                        rainProbabilityPercent = rainProb,
                        precipitationAmountText = formatPrecip(dailyDto.precipitation_sum.getOrNull(i), useFahrenheit),
                        uvIndexMax = dailyDto.uv_index_max.getOrNull(i)?.takeIf { it.isFinite() && it >= 0.0 },
                        windSpeedMaxText = maxWindText,
                        sunriseEpochMillis = dailyDto.sunrise.getOrNull(i)?.takeIf { it > 0L }?.let { it * 1000L },
                        sunsetEpochMillis = dailyDto.sunset.getOrNull(i)?.takeIf { it > 0L }?.let { it * 1000L }
                    )
                )
                if (daily.size >= 7) break
            }
        }

        if (hourly.isEmpty() && daily.isEmpty()) {
            return WeatherForecastUiState.Error("Forecast data unavailable")
        }

        val curDto = parsed.current
        val today = daily.firstOrNull()
        val extras = CurrentForecastExtras(
            uvIndex = currentUvIndex ?: today?.uvIndexMax,
            dewPointDegrees = curDto?.dew_point_2m?.takeIf { it.isFinite() },
            pressureHpa = curDto?.surface_pressure?.takeIf { it.isFinite() && it > 0.0 }?.roundToInt(),
            cloudCoverPercent = curDto?.cloud_cover?.takeIf { it.isFinite() }?.roundToInt()?.coerceIn(0, 100),
            visibilityText = formatVisibilityMeters(currentVisibilityMeters, useFahrenheit),
            windDirectionDegrees = curDto?.wind_direction_10m?.takeIf { it.isFinite() }?.roundToInt()?.let { ((it % 360) + 360) % 360 },
            windGustsText = curDto?.wind_gusts_10m?.takeIf { it.isFinite() && it > 0.0 }?.let { "${it.roundToInt()} $windLabel" },
            precipitationAmountText = formatPrecip(curDto?.precipitation, useFahrenheit) ?: today?.precipitationAmountText,
            sunriseEpochMillis = today?.sunriseEpochMillis,
            sunsetEpochMillis = today?.sunsetEpochMillis
        )

        return WeatherForecastUiState.Loaded(
            WeatherExtendedForecast(
                providerLabel = WeatherProviderOption.OPEN_METEO.label,
                unitSymbol = unitSymbol,
                currentExtras = extras,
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
            try {
                WeatherRepository.httpGet(hoursUrl, connectTimeoutMs = 9_000, readTimeoutMs = 9_000)
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                null
            }
        }
        val daysDeferred = async(Dispatchers.IO) {
            try {
                WeatherRepository.httpGet(daysUrl, connectTimeoutMs = 9_000, readTimeoutMs = 9_000)
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                null
            }
        }

        val hoursRes = hoursDeferred.await()
        val daysRes = daysDeferred.await()

        fun formatGoogleCondition(cond: ForecastGoogleConditionDto?): Pair<String, String?> {
            val text = cond?.description?.text?.trim().orEmpty().ifEmpty {
                cond?.type?.replace('_', ' ')?.lowercase()?.replaceFirstChar { it.uppercase() }.orEmpty()
            }.ifEmpty { "Forecast" }
            val type = cond?.type?.trim()?.takeIf { it.isNotEmpty() }
            return text to type
        }

        fun formatGoogleWind(ws: ForecastGoogleWindSpeedDto?): String? {
            val v = ws?.value?.takeIf { it.isFinite() } ?: return null
            val u = if (ws.unit == "MILES_PER_HOUR") "mph" else "km/h"
            return "${v.roundToInt()} $u"
        }

        fun formatGoogleQpf(qpf: ForecastGoogleQpfDto?): String? {
            val qty = qpf?.quantity?.takeIf { it.isFinite() && it > 0.01 } ?: return null
            val imperial = qpf.unit == "INCHES" || useFahrenheit
            return formatPrecip(qty, imperial)
        }

        val hourly = ArrayList<HourlyForecastPoint>(24)
        var firstHourDto: ForecastGoogleHourDto? = null
        if (hoursRes != null && hoursRes.code in 200..299) {
            val parsed = runCatching {
                LauncherJson.decodeFromString<ForecastGoogleHoursResponse>(hoursRes.body)
            }.getOrNull()
            parsed?.forecastHours?.forEach { h ->
                val instant = WeatherRepository.parseIsoInstant(h.interval?.startTime) ?: return@forEach
                val temp = h.temperature?.degrees?.takeIf { it.isFinite() } ?: return@forEach
                if (firstHourDto == null) firstHourDto = h
                val (condText, condType) = formatGoogleCondition(h.weatherCondition)
                hourly.add(
                    HourlyForecastPoint(
                        epochMillis = instant.toEpochMilli(),
                        temperatureDegrees = temp,
                        feelsLikeDegrees = h.feelsLikeTemperature?.degrees?.takeIf { it.isFinite() },
                        conditionText = condText,
                        conditionType = condType,
                        isDaytime = h.isDaytime,
                        rainProbabilityPercent = h.precipitation?.probability?.percent?.takeIf { it in 0..100 },
                        precipitationAmountText = formatGoogleQpf(h.precipitation?.qpf),
                        humidityPercent = h.relativeHumidity?.takeIf { it in 0..100 },
                        windSpeedText = formatGoogleWind(h.wind?.speed),
                        uvIndex = h.uvIndex?.takeIf { it >= 0 }?.toDouble()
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
                        rainProbabilityPercent = part?.precipitation?.probability?.percent?.takeIf { it in 0..100 },
                        precipitationAmountText = formatGoogleQpf(part?.precipitation?.qpf),
                        uvIndexMax = part?.uvIndex?.takeIf { it >= 0 }?.toDouble(),
                        windSpeedMaxText = formatGoogleWind(part?.wind?.speed),
                        sunriseEpochMillis = WeatherRepository.parseIsoInstant(d.sunEvents?.sunriseTime)?.toEpochMilli(),
                        sunsetEpochMillis = WeatherRepository.parseIsoInstant(d.sunEvents?.sunsetTime)?.toEpochMilli()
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

        val fh = firstHourDto
        val today = daily.firstOrNull()
        val visText = fh?.visibility?.distance?.takeIf { it.isFinite() && it > 0.0 }?.let { dist ->
            val u = if (fh.visibility.unit == "MILES") "mi" else "km"
            if (dist >= 10.0) "${dist.roundToInt()} $u" else String.format(Locale.US, "%.1f $u", dist)
        }
        val extras = CurrentForecastExtras(
            uvIndex = fh?.uvIndex?.takeIf { it >= 0 }?.toDouble() ?: today?.uvIndexMax,
            dewPointDegrees = fh?.dewPoint?.degrees?.takeIf { it.isFinite() },
            pressureHpa = fh?.airPressure?.meanSeaLevelMillibars?.takeIf { it.isFinite() && it > 0.0 }?.roundToInt(),
            cloudCoverPercent = fh?.cloudCover?.takeIf { it in 0..100 },
            visibilityText = visText,
            windDirectionDegrees = fh?.wind?.direction?.degrees?.let { ((it % 360) + 360) % 360 },
            windGustsText = formatGoogleWind(fh?.wind?.gust),
            precipitationAmountText = formatGoogleQpf(fh?.precipitation?.qpf) ?: today?.precipitationAmountText,
            sunriseEpochMillis = today?.sunriseEpochMillis,
            sunsetEpochMillis = today?.sunsetEpochMillis
        )

        WeatherForecastUiState.Loaded(
            WeatherExtendedForecast(
                providerLabel = WeatherProviderOption.GOOGLE.label,
                unitSymbol = unitSymbol,
                currentExtras = extras,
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
            try {
                WeatherRepository.httpGet(hoursUrl, connectTimeoutMs = 9_000, readTimeoutMs = 9_000)
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                null
            }
        }
        val daysDeferred = async(Dispatchers.IO) {
            try {
                WeatherRepository.httpGet(daysUrl, connectTimeoutMs = 9_000, readTimeoutMs = 9_000)
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                null
            }
        }

        val hoursRes = hoursDeferred.await()
        val daysRes = daysDeferred.await()
        val zone = ZoneId.systemDefault()

        fun formatOwmWind(rawSpeed: Double?): String? {
            val s = rawSpeed?.takeIf { it.isFinite() && it >= 0.0 } ?: return null
            return if (useFahrenheit) "${s.roundToInt()} mph" else "${(s * 3.6).roundToInt()} km/h"
        }

        val hourly = ArrayList<HourlyForecastPoint>(24)
        var firstHourDto: ForecastOwmHourItemDto? = null
        if (hoursRes != null && hoursRes.code in 200..299) {
            val parsed = runCatching {
                LauncherJson.decodeFromString<ForecastOwmHourlyResponse>(hoursRes.body)
            }.getOrNull()
            parsed?.data?.forEach { h ->
                val dt = h.dt?.takeIf { it > 0L } ?: return@forEach
                val temp = h.temp?.takeIf { it.isFinite() } ?: return@forEach
                if (firstHourDto == null) firstHourDto = h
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
                        feelsLikeDegrees = h.feels_like?.takeIf { it.isFinite() },
                        conditionText = condText,
                        conditionType = condType,
                        isDaytime = isDay,
                        rainProbabilityPercent = rainProb,
                        humidityPercent = h.humidity?.takeIf { it.isFinite() }?.roundToInt()?.coerceIn(0, 100),
                        windSpeedText = formatOwmWind(h.wind_speed),
                        uvIndex = h.uvi?.takeIf { it.isFinite() && it >= 0.0 }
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
                val minT = d.temp.min?.takeIf { it.isFinite() } ?: return@forEach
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
                        rainProbabilityPercent = rainProb,
                        precipitationAmountText = formatPrecip(d.rain, false),
                        uvIndexMax = d.uvi?.takeIf { it.isFinite() && it >= 0.0 },
                        windSpeedMaxText = formatOwmWind(d.wind_speed),
                        sunriseEpochMillis = d.sunrise?.takeIf { it > 0L }?.let { it * 1000L },
                        sunsetEpochMillis = d.sunset?.takeIf { it > 0L }?.let { it * 1000L }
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

        val fh = firstHourDto
        val today = daily.firstOrNull()
        val extras = CurrentForecastExtras(
            uvIndex = fh?.uvi?.takeIf { it.isFinite() && it >= 0.0 } ?: today?.uvIndexMax,
            dewPointDegrees = fh?.dew_point?.takeIf { it.isFinite() },
            pressureHpa = fh?.pressure?.takeIf { it.isFinite() && it > 0.0 }?.roundToInt(),
            cloudCoverPercent = fh?.clouds?.takeIf { it.isFinite() }?.roundToInt()?.coerceIn(0, 100),
            visibilityText = formatVisibilityMeters(fh?.visibility, useFahrenheit),
            windDirectionDegrees = fh?.wind_deg?.takeIf { it.isFinite() }?.roundToInt()?.let { ((it % 360) + 360) % 360 },
            windGustsText = formatOwmWind(fh?.wind_gust),
            precipitationAmountText = today?.precipitationAmountText,
            sunriseEpochMillis = today?.sunriseEpochMillis,
            sunsetEpochMillis = today?.sunsetEpochMillis
        )

        WeatherForecastUiState.Loaded(
            WeatherExtendedForecast(
                providerLabel = WeatherProviderOption.OPEN_WEATHER_MAP.label,
                unitSymbol = unitSymbol,
                currentExtras = extras,
                hourly = hourly.take(24),
                daily = daily.take(7),
                fetchedAtMillis = System.currentTimeMillis()
            )
        )
    }
}
