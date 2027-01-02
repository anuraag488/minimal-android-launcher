package com.anu.launcher.data

import android.content.Context
import android.net.Uri
import android.text.format.DateFormat
import com.anu.launcher.model.WeatherProviderOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

@Serializable internal data class OwmErrorEnvelope(val message: String? = null)
@Serializable internal data class OwmWeatherConditionDto(val id: Int? = null, val main: String? = null, val description: String? = null, val icon: String? = null)
@Serializable internal data class OwmDailyTempDto(val min: Double? = null, val max: Double? = null)
@Serializable private data class OwmOneCallCurrentResponse(val data: List<OwmCurrentDataItemDto> = emptyList())

@Serializable
private data class OwmCurrentDataItemDto(
    val dt: Long? = null,
    val sunrise: Long? = null,
    val sunset: Long? = null,
    val temp: Double? = null,
    val feels_like: Double? = null,
    val humidity: Double? = null,
    val wind_speed: Double? = null,
    val weather: List<OwmWeatherConditionDto> = emptyList()
)

@Serializable
private data class OwmDailyDataItemDto(
    val dt: Long? = null,
    val sunrise: Long? = null,
    val sunset: Long? = null,
    val temp: OwmDailyTempDto? = null,
    val pop: Double? = null
)

@Serializable
private data class OwmOneCallDailyResponse(
    val data: List<OwmDailyDataItemDto> = emptyList()
)

@Serializable private data class ForecastOwmHourlyResponse(val data: List<ForecastOwmHourItemDto> = emptyList())
@Serializable private data class ForecastOwmDailyResponse(val data: List<ForecastOwmDayItemDto> = emptyList())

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
    val weather: List<OwmWeatherConditionDto> = emptyList()
)

@Serializable
private data class ForecastOwmDayItemDto(
    val dt: Long? = null,
    val sunrise: Long? = null,
    val sunset: Long? = null,
    val temp: OwmDailyTempDto? = null,
    val wind_speed: Double? = null,
    val uvi: Double? = null,
    val pop: Double? = null,
    val rain: Double? = null,
    val weather: List<OwmWeatherConditionDto> = emptyList()
)

internal object OpenWeatherMapProvider : WeatherProviderAdapter {
    override val provider: WeatherProviderOption = WeatherProviderOption.OPEN_WEATHER_MAP

    private data class CachedOwmDailySummary(
        val maxTempDegrees: Double? = null,
        val minTempDegrees: Double? = null,
        val rainProbabilityPercent: Int? = null
    )

    private data class CachedOwmDailyEntry(
        val cacheKey: String,
        val summary: CachedOwmDailySummary
    )

    @Volatile
    private var cachedOwmDailyEntry: CachedOwmDailyEntry? = null

    override fun clearMemoryCaches() {
        cachedOwmDailyEntry = null
    }

    override suspend fun fetchCurrent(request: WeatherCurrentRequest): WeatherUiState =
        fetchOpenWeatherOneCall4(
            context = request.context,
            coords = request.coords,
            trimmedKey = request.apiKey,
            useFahrenheit = request.useFahrenheit,
            manualLocation = request.manualLocation,
            previous = request.previous,
            forceFreshLocation = request.forceFreshLocation,
            includeDailySummary = request.includeDailySummary
        )

    override suspend fun fetchForecast(request: WeatherForecastRequest): WeatherForecastUiState =
        fetchOpenWeatherForecast(
            apiKey = request.apiKey,
            latitude = request.latitude,
            longitude = request.longitude,
            useFahrenheit = request.useFahrenheit
        )

    private suspend fun fetchOpenWeatherOneCall4(
        context: Context,
        coords: ResolvedCoordinates,
        trimmedKey: String,
        useFahrenheit: Boolean,
        manualLocation: String,
        previous: WeatherSnapshot?,
        forceFreshLocation: Boolean,
        includeDailySummary: Boolean
    ): WeatherUiState {
        val unitsParam = if (useFahrenheit) "imperial" else "metric"
        val unitSymbol = if (useFahrenheit) "°F" else "°C"

        val currentUrl = Uri.Builder()
            .scheme("https")
            .authority("api.openweathermap.org")
            .appendEncodedPath("data/4.0/onecall/current")
            .appendQueryParameter("lat", String.format(Locale.US, "%.5f", coords.latitude))
            .appendQueryParameter("lon", String.format(Locale.US, "%.5f", coords.longitude))
            .appendQueryParameter("units", unitsParam)
            .appendQueryParameter("appid", trimmedKey)
            .build()
            .toString()

        return WeatherProviderSupport.executeCurrentFetch(trimmedKey, previous, "Unable to fetch OpenWeather data") {
            coroutineScope {
            val dailyDeferred = if (includeDailySummary) {
                async(Dispatchers.IO) {
                    fetchOrGetCachedOwmDailySummary(
                        apiKey = trimmedKey,
                        latitude = coords.latitude,
                        longitude = coords.longitude,
                        unitsParam = unitsParam,
                        forceRefresh = forceFreshLocation
                    )
                }
            } else {
                null
            }
            val response = WeatherRepository.httpGet(currentUrl, connectTimeoutMs = 8_000, readTimeoutMs = 8_000)
            val code = response.code
            val body = response.body

            if (code !in 200..299) {
                val apiMsg = WeatherRepository.sanitizeErrorMessage(
                    runCatching {
                        LauncherJson.decodeFromString<OwmErrorEnvelope>(body).message
                    }.getOrNull(),
                    trimmedKey
                )
                dailyDeferred?.cancel()
                return@coroutineScope WeatherUiState.Error(
                    message = apiMsg ?: "OpenWeather One Call 4.0 error (HTTP $code)",
                    previous = previous,
                    isTransientNetworkError = code == 429 || code in 500..599
                )
            }

            val root = LauncherJson.decodeFromString<OwmOneCallCurrentResponse>(body)
            val current = root.data.firstOrNull()
            val degrees = current?.temp ?: Double.NaN
            if (!degrees.isFinite()) {
                dailyDeferred?.cancel()
                return@coroutineScope WeatherUiState.Error("Weather data unavailable", previous = previous)
            }

            val feelsLike = current?.feels_like?.takeIf { it.isFinite() }
            val humidity = current?.humidity?.takeIf { it.isFinite() }?.roundToInt()?.takeIf { it in 0..100 }
            val windSpeedText = current?.wind_speed?.takeIf { it.isFinite() }?.let { rawSpeed ->
                if (useFahrenheit) {
                    "${rawSpeed.roundToInt()} mph"
                } else {
                    // OpenWeather metric returns wind speed in m/s; convert to km/h
                    "${(rawSpeed * 3.6).roundToInt()} km/h"
                }
            }

            val weatherEntry = current?.weather?.firstOrNull()
            val rawDesc = weatherEntry?.description?.trim().orEmpty()
                .ifEmpty { weatherEntry?.main?.trim().orEmpty() }
            val condText = rawDesc.replaceFirstChar { ch ->
                if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
            }.ifEmpty { "Current weather" }
            val condType = WeatherRepository.mapOwmConditionType(weatherEntry?.id, weatherEntry?.main)
            val iconCode = weatherEntry?.icon?.trim()?.takeIf { it.isNotEmpty() }

            val is24h = DateFormat.is24HourFormat(context)
            val sunriseMs = current?.sunrise?.takeIf { it > 0L }?.let { it * 1000L }
            val sunsetMs = current?.sunset?.takeIf { it > 0L }?.let { it * 1000L }
            val sunriseText = sunriseMs?.let { WeatherProviderSupport.formatInstantLocalTime(Instant.ofEpochMilli(it), is24h) }
            val sunsetText = sunsetMs?.let { WeatherProviderSupport.formatInstantLocalTime(Instant.ofEpochMilli(it), is24h) }
            val dtMs = current?.dt?.takeIf { it > 0L }?.let { it * 1000L }
            val isDaytime: Boolean? = when {
                iconCode?.endsWith("d") == true -> true
                iconCode?.endsWith("n") == true -> false
                dtMs != null && sunriseMs != null && sunsetMs != null -> dtMs in sunriseMs..sunsetMs
                else -> null
            }

            val dailySummary = dailyDeferred?.await() ?: CachedOwmDailySummary()

            val canReusePrevDaily = includeDailySummary && WeatherProviderSupport.isSameWeatherDayAndLocation(previous, coords)
            val snapshot = WeatherSnapshot(
                temperatureDegrees = degrees,
                feelsLikeDegrees = feelsLike,
                maxTempDegrees = dailySummary.maxTempDegrees ?: if (canReusePrevDaily) previous?.maxTempDegrees else null,
                minTempDegrees = dailySummary.minTempDegrees ?: if (canReusePrevDaily) previous?.minTempDegrees else null,
                unitSymbol = unitSymbol,
                conditionText = condText,
                conditionType = condType,
                isDaytime = isDaytime,
                humidityPercent = humidity,
                rainProbabilityPercent = dailySummary.rainProbabilityPercent ?: if (canReusePrevDaily) previous?.rainProbabilityPercent else null,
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
            WeatherRepository.cacheAndLoad(context, WeatherProviderOption.OPEN_WEATHER_MAP, snapshot, useFahrenheit, manualLocation)
            }
        }
    }

    private fun fetchOrGetCachedOwmDailySummary(
        apiKey: String,
        latitude: Double,
        longitude: Double,
        unitsParam: String,
        forceRefresh: Boolean
    ): CachedOwmDailySummary {
        val dateKey = LocalDate.now().toString()
        val locKey = String.format(Locale.US, "%.1f,%.1f", latitude, longitude)
        val cacheKey = "$dateKey|$locKey|$unitsParam"
        val matchingCached = cachedOwmDailyEntry?.takeIf { it.cacheKey == cacheKey }?.summary
        if (!forceRefresh && matchingCached != null &&
            (matchingCached.maxTempDegrees != null || matchingCached.minTempDegrees != null || matchingCached.rainProbabilityPercent != null)
        ) {
            return matchingCached
        }
        val fallback = matchingCached ?: CachedOwmDailySummary()

        val urlStr = Uri.Builder()
            .scheme("https")
            .authority("api.openweathermap.org")
            .appendEncodedPath("data/4.0/onecall/timeline/1day")
            .appendQueryParameter("lat", String.format(Locale.US, "%.5f", latitude))
            .appendQueryParameter("lon", String.format(Locale.US, "%.5f", longitude))
            .appendQueryParameter("cnt", "1")
            .appendQueryParameter("units", unitsParam)
            .appendQueryParameter("appid", apiKey)
            .build()
            .toString()

        return try {
            val response = WeatherRepository.httpGet(urlStr, connectTimeoutMs = 7_000, readTimeoutMs = 7_000)
            if (response.code !in 200..299) {
                return fallback
            }
            val parsed = LauncherJson.decodeFromString<OwmOneCallDailyResponse>(response.body)
            val today = parsed.data.firstOrNull() ?: return fallback
            val result = CachedOwmDailySummary(
                maxTempDegrees = today.temp?.max?.takeIf { it.isFinite() },
                minTempDegrees = today.temp?.min?.takeIf { it.isFinite() },
                rainProbabilityPercent = today.pop
                    ?.takeIf { it.isFinite() }
                    ?.let { (it * 100.0).roundToInt().coerceIn(0, 100) }
            )
            if (result.maxTempDegrees != null || result.minTempDegrees != null || result.rainProbabilityPercent != null) {
                cachedOwmDailyEntry = CachedOwmDailyEntry(cacheKey = cacheKey, summary = result)
            }
            result
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            fallback
        }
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

        val hoursDeferred = async(Dispatchers.IO) { WeatherProviderSupport.httpGetQuietly(hoursUrl) }
        val daysDeferred = async(Dispatchers.IO) { WeatherProviderSupport.httpGetQuietly(daysUrl) }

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
                        precipitationAmountText = WeatherProviderSupport.formatPrecip(d.rain, false),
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
                    runCatching { LauncherJson.decodeFromString<OwmErrorEnvelope>(resp.body).message }.getOrNull(),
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
            visibilityText = WeatherProviderSupport.formatVisibilityMeters(fh?.visibility, useFahrenheit),
            windDirectionDegrees = fh?.wind_deg?.takeIf { it.isFinite() }?.roundToInt()?.let { ((it % 360) + 360) % 360 },
            windGustsText = formatOwmWind(fh?.wind_gust),
            precipitationAmountText = today?.precipitationAmountText,
            sunriseEpochMillis = today?.sunriseEpochMillis,
            sunsetEpochMillis = today?.sunsetEpochMillis
        )

        WeatherProviderSupport.loadedForecast(unitSymbol, extras, hourly, daily)
    }

}
