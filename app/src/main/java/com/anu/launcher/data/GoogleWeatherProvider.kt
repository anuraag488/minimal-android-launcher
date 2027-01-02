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
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

@Serializable internal data class GoogleWeatherErrorEnvelope(val error: GoogleWeatherErrorDetail? = null)
@Serializable internal data class GoogleWeatherErrorDetail(val message: String? = null)
@Serializable internal data class GoogleWeatherDegreesDto(val degrees: Double? = null)
@Serializable internal data class GoogleWeatherDescriptionDto(val text: String? = null)
@Serializable internal data class GoogleWeatherConditionDto(val description: GoogleWeatherDescriptionDto? = null, val type: String? = null)
@Serializable internal data class GoogleWeatherProbDto(val percent: Int? = null)
@Serializable private data class GoogleWeatherPrecipDto(val probability: GoogleWeatherProbDto? = null)
@Serializable private data class GoogleWeatherHistoryDto(val maxTemperature: GoogleWeatherDegreesDto? = null, val minTemperature: GoogleWeatherDegreesDto? = null)
@Serializable internal data class GoogleWeatherWindSpeedDto(val value: Double? = null, val unit: String? = null)
@Serializable private data class GoogleWeatherWindDto(val speed: GoogleWeatherWindSpeedDto? = null)
@Serializable internal data class GoogleSunEventsDto(val sunriseTime: String? = null, val sunsetTime: String? = null)

@Serializable
private data class GoogleCurrentConditionsResponse(
    val isDaytime: Boolean? = null,
    val temperature: GoogleWeatherDegreesDto? = null,
    val feelsLikeTemperature: GoogleWeatherDegreesDto? = null,
    val weatherCondition: GoogleWeatherConditionDto? = null,
    val relativeHumidity: Int? = null,
    val precipitation: GoogleWeatherPrecipDto? = null,
    val currentConditionsHistory: GoogleWeatherHistoryDto? = null,
    val wind: GoogleWeatherWindDto? = null
)

@Serializable
private data class GoogleForecastDayDto(val sunEvents: GoogleSunEventsDto? = null)

@Serializable
private data class GoogleForecastResponse(val forecastDays: List<GoogleForecastDayDto> = emptyList())

@Serializable private data class ForecastGoogleIntervalDto(val startTime: String? = null)
@Serializable private data class ForecastGoogleDateDto(val year: Int? = null, val month: Int? = null, val day: Int? = null)
@Serializable private data class ForecastGoogleQpfDto(val quantity: Double? = null, val unit: String? = null)
@Serializable private data class ForecastGooglePrecipDto(val probability: GoogleWeatherProbDto? = null, val qpf: ForecastGoogleQpfDto? = null)
@Serializable private data class ForecastGoogleWindDirDto(val degrees: Int? = null)
@Serializable private data class ForecastGoogleWindDto(val speed: GoogleWeatherWindSpeedDto? = null, val gust: GoogleWeatherWindSpeedDto? = null, val direction: ForecastGoogleWindDirDto? = null)
@Serializable private data class ForecastGooglePressureDto(val meanSeaLevelMillibars: Double? = null)
@Serializable private data class ForecastGoogleVisibilityDto(val distance: Double? = null, val unit: String? = null)
@Serializable private data class ForecastGoogleHoursResponse(val forecastHours: List<ForecastGoogleHourDto> = emptyList())
@Serializable private data class ForecastGoogleDaysResponse(val forecastDays: List<ForecastGoogleDayDto> = emptyList())

@Serializable
private data class ForecastGoogleHourDto(
    val interval: ForecastGoogleIntervalDto? = null,
    val isDaytime: Boolean? = null,
    val weatherCondition: GoogleWeatherConditionDto? = null,
    val temperature: GoogleWeatherDegreesDto? = null,
    val feelsLikeTemperature: GoogleWeatherDegreesDto? = null,
    val dewPoint: GoogleWeatherDegreesDto? = null,
    val relativeHumidity: Int? = null,
    val uvIndex: Int? = null,
    val cloudCover: Int? = null,
    val airPressure: ForecastGooglePressureDto? = null,
    val visibility: ForecastGoogleVisibilityDto? = null,
    val wind: ForecastGoogleWindDto? = null,
    val precipitation: ForecastGooglePrecipDto? = null
)

@Serializable
private data class ForecastGoogleDayPartDto(
    val weatherCondition: GoogleWeatherConditionDto? = null,
    val precipitation: ForecastGooglePrecipDto? = null,
    val wind: ForecastGoogleWindDto? = null,
    val uvIndex: Int? = null
)

@Serializable
private data class ForecastGoogleDayDto(
    val interval: ForecastGoogleIntervalDto? = null,
    val displayDate: ForecastGoogleDateDto? = null,
    val sunEvents: GoogleSunEventsDto? = null,
    val daytimeForecast: ForecastGoogleDayPartDto? = null,
    val nighttimeForecast: ForecastGoogleDayPartDto? = null,
    val maxTemperature: GoogleWeatherDegreesDto? = null,
    val minTemperature: GoogleWeatherDegreesDto? = null
)

internal object GoogleWeatherProvider : WeatherProviderAdapter {
    override val provider: WeatherProviderOption = WeatherProviderOption.GOOGLE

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

    override fun clearMemoryCaches() {
        cachedSunEntry = null
    }

    override suspend fun fetchCurrent(request: WeatherCurrentRequest): WeatherUiState =
        fetchGoogleWeather(
            context = request.context,
            coords = request.coords,
            trimmedKey = request.apiKey,
            useFahrenheit = request.useFahrenheit,
            manualLocation = request.manualLocation,
            previous = request.previous,
            forceFreshLocation = request.forceFreshLocation,
            includeSunTimes = request.includeSunTimes
        )

    override suspend fun fetchForecast(request: WeatherForecastRequest): WeatherForecastUiState =
        fetchGoogleForecast(
            apiKey = request.apiKey,
            latitude = request.latitude,
            longitude = request.longitude,
            useFahrenheit = request.useFahrenheit
        )

    private suspend fun fetchGoogleWeather(
        context: Context,
        coords: ResolvedCoordinates,
        trimmedKey: String,
        useFahrenheit: Boolean,
        manualLocation: String,
        previous: WeatherSnapshot?,
        forceFreshLocation: Boolean,
        includeSunTimes: Boolean
    ): WeatherUiState {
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

        return WeatherProviderSupport.executeCurrentFetch(trimmedKey, previous, "Unable to fetch weather") {
            coroutineScope {
            val sunDeferred = if (includeSunTimes) {
                async(Dispatchers.IO) {
                    fetchOrGetCachedSunTimes(
                        context = context,
                        apiKey = trimmedKey,
                        latitude = coords.latitude,
                        longitude = coords.longitude,
                        forceRefresh = forceFreshLocation
                    )
                }
            } else {
                null
            }
            val response = WeatherRepository.httpGet(requestUrl, connectTimeoutMs = 8_000, readTimeoutMs = 8_000)
            val code = response.code
            val body = response.body

            if (code !in 200..299) {
                val apiMsg = WeatherRepository.sanitizeErrorMessage(
                    runCatching {
                        LauncherJson.decodeFromString<GoogleWeatherErrorEnvelope>(body).error?.message
                    }.getOrNull(),
                    trimmedKey
                )
                sunDeferred?.cancel()
                return@coroutineScope WeatherUiState.Error(
                    message = apiMsg ?: "Google Weather API error (HTTP $code)",
                    previous = previous,
                    isTransientNetworkError = code == 429 || code in 500..599
                )
            }

            val root = LauncherJson.decodeFromString<GoogleCurrentConditionsResponse>(body)
            val degrees = root.temperature?.degrees ?: Double.NaN
            if (!degrees.isFinite()) {
                sunDeferred?.cancel()
                return@coroutineScope WeatherUiState.Error("Weather data unavailable", previous = previous)
            }

            val feelsLike = root.feelsLikeTemperature?.degrees?.takeIf { it.isFinite() }

            val condObj = root.weatherCondition
            val condText = condObj?.description?.text?.trim().orEmpty().ifEmpty {
                condObj?.type
                    ?.replace('_', ' ')
                    ?.lowercase()
                    ?.replaceFirstChar { it.uppercase() }
                    .orEmpty()
            }
            val conditionType = condObj?.type?.trim()?.takeIf { it.isNotEmpty() }
            val isDaytime = root.isDaytime
            val humidity = root.relativeHumidity?.takeIf { it in 0..100 }
            val rainProb = root.precipitation?.probability?.percent?.takeIf { it in 0..100 }
            val maxTemp = root.currentConditionsHistory?.maxTemperature?.degrees?.takeIf { it.isFinite() }
            val minTemp = root.currentConditionsHistory?.minTemperature?.degrees?.takeIf { it.isFinite() }

            val windObj = root.wind?.speed
            val windSpeedText = windObj?.value?.takeIf { it.isFinite() }?.let { speed ->
                val windUnit = when (windObj.unit) {
                    "MILES_PER_HOUR" -> "mph"
                    else -> "km/h"
                }
                "${speed.roundToInt()} $windUnit"
            }

            val sunEvents = sunDeferred?.await() ?: CachedSunEvents()

            val canReusePrevSun = includeSunTimes && WeatherProviderSupport.isSameWeatherDayAndLocation(previous, coords)
            val snapshot = WeatherSnapshot(
                temperatureDegrees = degrees,
                feelsLikeDegrees = feelsLike,
                maxTempDegrees = maxTemp,
                minTempDegrees = minTemp,
                unitSymbol = unitSymbol,
                conditionText = condText.ifEmpty { "Current weather" },
                conditionType = conditionType,
                isDaytime = isDaytime,
                humidityPercent = humidity,
                rainProbabilityPercent = rainProb,
                windSpeedText = windSpeedText,
                sunriseTimeText = sunEvents.sunriseText ?: if (canReusePrevSun) previous?.sunriseTimeText else null,
                sunsetTimeText = sunEvents.sunsetText ?: if (canReusePrevSun) previous?.sunsetTimeText else null,
                sunriseEpochMillis = sunEvents.sunriseEpochMillis ?: if (canReusePrevSun) previous?.sunriseEpochMillis else null,
                sunsetEpochMillis = sunEvents.sunsetEpochMillis ?: if (canReusePrevSun) previous?.sunsetEpochMillis else null,
                locationName = coords.displayName,
                latitude = coords.latitude,
                longitude = coords.longitude,
                fetchedAtMillis = System.currentTimeMillis(),
                usedCachedLocationFallback = coords.isCachedFallback
            )
            WeatherRepository.cacheAndLoad(context, WeatherProviderOption.GOOGLE, snapshot, useFahrenheit, manualLocation)
            }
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
        val matchingCached = cachedSunEntry?.takeIf { it.cacheKey == cacheKey }?.events
        if (!forceRefresh && matchingCached != null && (matchingCached.sunriseText != null || matchingCached.sunsetText != null)) {
            return matchingCached
        }
        val fallback = matchingCached ?: CachedSunEvents()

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

        return try {
            val response = WeatherRepository.httpGet(urlStr, connectTimeoutMs = 7_000, readTimeoutMs = 7_000)
            if (response.code !in 200..299) {
                return fallback
            }
            val forecast = LauncherJson.decodeFromString<GoogleForecastResponse>(response.body)
            val sunObj = forecast.forecastDays.firstOrNull()?.sunEvents ?: return fallback
            val sunriseIso = sunObj.sunriseTime
            val sunsetIso = sunObj.sunsetTime
            val sunriseInstant = WeatherRepository.parseIsoInstant(sunriseIso)
            val sunsetInstant = WeatherRepository.parseIsoInstant(sunsetIso)
            val result = CachedSunEvents(
                sunriseText = sunriseInstant?.let { WeatherProviderSupport.formatInstantLocalTime(it, is24h) },
                sunsetText = sunsetInstant?.let { WeatherProviderSupport.formatInstantLocalTime(it, is24h) },
                sunriseEpochMillis = sunriseInstant?.toEpochMilli(),
                sunsetEpochMillis = sunsetInstant?.toEpochMilli()
            )
            if (result.sunriseText != null || result.sunsetText != null) {
                cachedSunEntry = CachedSunEntry(cacheKey = cacheKey, events = result)
            }
            result
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            fallback
        }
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

        val hoursDeferred = async(Dispatchers.IO) { WeatherProviderSupport.httpGetQuietly(hoursUrl) }
        val daysDeferred = async(Dispatchers.IO) { WeatherProviderSupport.httpGetQuietly(daysUrl) }

        val hoursRes = hoursDeferred.await()
        val daysRes = daysDeferred.await()

        fun formatGoogleCondition(cond: GoogleWeatherConditionDto?): Pair<String, String?> {
            val text = cond?.description?.text?.trim().orEmpty().ifEmpty {
                cond?.type?.replace('_', ' ')?.lowercase()?.replaceFirstChar { it.uppercase() }.orEmpty()
            }.ifEmpty { "Forecast" }
            val type = cond?.type?.trim()?.takeIf { it.isNotEmpty() }
            return text to type
        }

        fun formatGoogleWind(ws: GoogleWeatherWindSpeedDto?): String? {
            val v = ws?.value?.takeIf { it.isFinite() } ?: return null
            val u = if (ws.unit == "MILES_PER_HOUR") "mph" else "km/h"
            return "${v.roundToInt()} $u"
        }

        fun formatGoogleQpf(qpf: ForecastGoogleQpfDto?): String? {
            val qty = qpf?.quantity?.takeIf { it.isFinite() && it > 0.01 } ?: return null
            val imperial = qpf.unit == "INCHES" || useFahrenheit
            return WeatherProviderSupport.formatPrecip(qty, imperial)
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
                    runCatching { LauncherJson.decodeFromString<GoogleWeatherErrorEnvelope>(resp.body).error?.message }.getOrNull(),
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

        WeatherProviderSupport.loadedForecast(unitSymbol, extras, hourly, daily)
    }


}
