package com.anu.launcher.data

import android.content.Context
import android.net.Uri
import android.text.format.DateFormat
import com.anu.launcher.model.WeatherProviderOption
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

@Serializable
private data class OpenMeteoCurrentDto(
    val temperature_2m: Double? = null,
    val relative_humidity_2m: Double? = null,
    val apparent_temperature: Double? = null,
    val is_day: Int? = null,
    val weather_code: Int? = null,
    val wind_speed_10m: Double? = null
)

@Serializable
private data class OpenMeteoDailyDto(
    val temperature_2m_max: List<Double?> = emptyList(),
    val temperature_2m_min: List<Double?> = emptyList(),
    val precipitation_probability_max: List<Double?> = emptyList(),
    val sunrise: List<Long?> = emptyList(),
    val sunset: List<Long?> = emptyList()
)

@Serializable
private data class OpenMeteoForecastResponse(
    val error: Boolean = false,
    val reason: String? = null,
    val current: OpenMeteoCurrentDto? = null,
    val daily: OpenMeteoDailyDto? = null
)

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

internal object OpenMeteoWeatherProvider : WeatherProviderAdapter {
    override val provider: WeatherProviderOption = WeatherProviderOption.OPEN_METEO

    override suspend fun fetchCurrent(request: WeatherCurrentRequest): WeatherUiState =
        fetchOpenMeteoWeather(
            context = request.context,
            coords = request.coords,
            useFahrenheit = request.useFahrenheit,
            manualLocation = request.manualLocation,
            previous = request.previous
        )

    override suspend fun fetchForecast(request: WeatherForecastRequest): WeatherForecastUiState =
        fetchOpenMeteoForecast(
            latitude = request.latitude,
            longitude = request.longitude,
            useFahrenheit = request.useFahrenheit
        )

    private fun fetchOpenMeteoWeather(
        context: Context,
        coords: ResolvedCoordinates,
        useFahrenheit: Boolean,
        manualLocation: String,
        previous: WeatherSnapshot?
    ): WeatherUiState {
        val unitSymbol = if (useFahrenheit) "°F" else "°C"
        val tempUnitParam = if (useFahrenheit) "fahrenheit" else "celsius"
        val windUnitParam = if (useFahrenheit) "mph" else "kmh"
        val windLabel = if (useFahrenheit) "mph" else "km/h"

        val requestUrl = Uri.Builder()
            .scheme("https")
            .authority("api.open-meteo.com")
            .appendEncodedPath("v1/forecast")
            .appendQueryParameter("latitude", String.format(Locale.US, "%.5f", coords.latitude))
            .appendQueryParameter("longitude", String.format(Locale.US, "%.5f", coords.longitude))
            .appendQueryParameter("current", "temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code,wind_speed_10m")
            .appendQueryParameter("daily", "temperature_2m_max,temperature_2m_min,precipitation_probability_max,sunrise,sunset")
            .appendQueryParameter("temperature_unit", tempUnitParam)
            .appendQueryParameter("wind_speed_unit", windUnitParam)
            .appendQueryParameter("timeformat", "unixtime")
            .appendQueryParameter("timezone", "auto")
            .appendQueryParameter("forecast_days", "1")
            .build()
            .toString()

        return WeatherProviderSupport.executeCurrentFetch("", previous, "Unable to fetch Open-Meteo weather") {
            val response = WeatherRepository.httpGet(requestUrl, connectTimeoutMs = 8_000, readTimeoutMs = 8_000)
            val code = response.code
            val body = response.body

            if (code !in 200..299) {
                val apiMsg = WeatherRepository.sanitizeErrorMessage(
                    runCatching {
                        LauncherJson.decodeFromString<OpenMeteoForecastResponse>(body).reason
                    }.getOrNull(),
                    ""
                )
                return@executeCurrentFetch WeatherUiState.Error(
                    message = apiMsg ?: "Open-Meteo API error (HTTP $code)",
                    previous = previous,
                    isTransientNetworkError = code == 429 || code in 500..599
                )
            }

            val root = LauncherJson.decodeFromString<OpenMeteoForecastResponse>(body)
            if (root.error) {
                return@executeCurrentFetch WeatherUiState.Error(
                    message = root.reason?.takeIf { it.isNotBlank() } ?: "Open-Meteo returned an error",
                    previous = previous
                )
            }
            val current = root.current
            val degrees = current?.temperature_2m ?: Double.NaN
            if (!degrees.isFinite()) {
                return@executeCurrentFetch WeatherUiState.Error("Weather data unavailable", previous = previous)
            }

            val feelsLike = current?.apparent_temperature?.takeIf { it.isFinite() }
            val humidity = current?.relative_humidity_2m?.takeIf { it.isFinite() }?.roundToInt()?.takeIf { it in 0..100 }
            val isDaytime = current?.is_day?.let { it != 0 }
            val (condText, condType) = WeatherRepository.mapWmoWeatherCode(current?.weather_code)
            val windSpeedText = current?.wind_speed_10m?.takeIf { it.isFinite() }?.let { speed ->
                "${speed.roundToInt()} $windLabel"
            }

            val daily = root.daily
            val maxTemp = daily?.temperature_2m_max?.firstOrNull()?.takeIf { it.isFinite() }
            val minTemp = daily?.temperature_2m_min?.firstOrNull()?.takeIf { it.isFinite() }
            val rainProb = daily?.precipitation_probability_max?.firstOrNull()
                ?.takeIf { it.isFinite() }
                ?.roundToInt()
                ?.takeIf { it in 0..100 }

            val is24h = DateFormat.is24HourFormat(context)
            val sunriseMs = daily?.sunrise?.firstOrNull()?.takeIf { it > 0L }?.let { it * 1000L }
            val sunsetMs = daily?.sunset?.firstOrNull()?.takeIf { it > 0L }?.let { it * 1000L }
            val sunriseText = sunriseMs?.let { WeatherProviderSupport.formatInstantLocalTime(Instant.ofEpochMilli(it), is24h) }
            val sunsetText = sunsetMs?.let { WeatherProviderSupport.formatInstantLocalTime(Instant.ofEpochMilli(it), is24h) }

            val snapshot = WeatherSnapshot(
                temperatureDegrees = degrees,
                feelsLikeDegrees = feelsLike,
                maxTempDegrees = maxTemp,
                minTempDegrees = minTemp,
                unitSymbol = unitSymbol,
                conditionText = condText,
                conditionType = condType,
                isDaytime = isDaytime,
                humidityPercent = humidity,
                rainProbabilityPercent = rainProb,
                windSpeedText = windSpeedText,
                sunriseTimeText = sunriseText,
                sunsetTimeText = sunsetText,
                sunriseEpochMillis = sunriseMs,
                sunsetEpochMillis = sunsetMs,
                locationName = coords.displayName,
                latitude = coords.latitude,
                longitude = coords.longitude,
                fetchedAtMillis = System.currentTimeMillis(),
                usedCachedLocationFallback = coords.isCachedFallback
            )
            WeatherRepository.cacheAndLoad(context, WeatherProviderOption.OPEN_METEO, snapshot, useFahrenheit, manualLocation)
        }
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
                        precipitationAmountText = WeatherProviderSupport.formatPrecip(hourlyDto.precipitation.getOrNull(i), useFahrenheit),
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
                        precipitationAmountText = WeatherProviderSupport.formatPrecip(dailyDto.precipitation_sum.getOrNull(i), useFahrenheit),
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
            visibilityText = WeatherProviderSupport.formatVisibilityMeters(currentVisibilityMeters, useFahrenheit),
            windDirectionDegrees = curDto?.wind_direction_10m?.takeIf { it.isFinite() }?.roundToInt()?.let { ((it % 360) + 360) % 360 },
            windGustsText = curDto?.wind_gusts_10m?.takeIf { it.isFinite() && it > 0.0 }?.let { "${it.roundToInt()} $windLabel" },
            precipitationAmountText = WeatherProviderSupport.formatPrecip(curDto?.precipitation, useFahrenheit) ?: today?.precipitationAmountText,
            sunriseEpochMillis = today?.sunriseEpochMillis,
            sunsetEpochMillis = today?.sunsetEpochMillis
        )

        return WeatherProviderSupport.loadedForecast(unitSymbol, extras, hourly, daily, nowMs)
    }


}
