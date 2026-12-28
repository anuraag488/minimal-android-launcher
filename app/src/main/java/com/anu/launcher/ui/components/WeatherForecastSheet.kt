package com.anu.launcher.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.CalendarRepository
import com.anu.launcher.data.CurrentForecastExtras
import com.anu.launcher.data.DailyForecastPoint
import com.anu.launcher.data.HourlyForecastPoint
import com.anu.launcher.data.WeatherForecastRepository
import com.anu.launcher.data.WeatherForecastUiState
import com.anu.launcher.data.WeatherSnapshot
import com.anu.launcher.model.WeatherIconStyle
import com.anu.launcher.model.WeatherProviderOption
import com.anu.launcher.ui.theme.LocalIs24HourFormat
import com.anu.launcher.ui.theme.LocalLauncherPalette
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private class LocaleForecastFormatters(
    val locale: Locale,
    val dayShort: DateTimeFormatter,
    val hour24: DateTimeFormatter,
    val hour12: DateTimeFormatter
)

@Volatile
private var cachedForecastFormatters: LocaleForecastFormatters? = null

private fun currentForecastFormatters(): LocaleForecastFormatters {
    val locale = Locale.getDefault()
    cachedForecastFormatters?.takeIf { it.locale == locale }?.let { return it }
    return LocaleForecastFormatters(
        locale = locale,
        dayShort = DateTimeFormatter.ofPattern("EEE, MMM d", locale),
        hour24 = DateTimeFormatter.ofPattern("HH:mm", locale),
        hour12 = DateTimeFormatter.ofPattern("h a", locale)
    ).also { cachedForecastFormatters = it }
}

private fun formatForecastHour(epochMillis: Long, is24Hour: Boolean): String {
    val fmts = currentForecastFormatters()
    val zdt = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
    return zdt.format(if (is24Hour) fmts.hour24 else fmts.hour12)
}

private fun formatForecastDayLabel(date: LocalDate, today: LocalDate): String = when (date) {
    today -> "Today"
    today.plusDays(1) -> "Tomorrow"
    else -> date.format(currentForecastFormatters().dayShort)
}

private fun formatCompassDirection(degrees: Int?): String? {
    val d = degrees ?: return null
    val dirs = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    val idx = (((d % 360) + 360) % 360 / 45.0).roundToInt() % 8
    return dirs[idx]
}

private fun formatUvRiskLabel(uv: Double): String = when {
    uv < 3.0 -> "Low"
    uv < 6.0 -> "Moderate"
    uv < 8.0 -> "High"
    uv < 11.0 -> "Very High"
    else -> "Extreme"
}

private fun formatDaylightDuration(sunriseMs: Long, sunsetMs: Long): String? {
    val diffMinutes = ((sunsetMs - sunriseMs) / 60_000L).toInt()
    if (diffMinutes !in 60..(24 * 60)) return null
    val h = diffMinutes / 60
    val m = diffMinutes % 60
    return "${h}h ${m}m"
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun WeatherForecastSheetDialog(
    snapshot: WeatherSnapshot,
    provider: WeatherProviderOption,
    apiKey: String,
    useFahrenheit: Boolean,
    iconStyle: WeatherIconStyle,
    onRefreshCurrent: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenWeatherApp: (() -> Unit)? = null,
    onOpenWebForecast: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val is24Hour = LocalIs24HourFormat.current

    var forecastRefreshTick by remember { mutableIntStateOf(0) }
    var selectedHourIndex by remember(provider, snapshot.latitude, snapshot.longitude, useFahrenheit) { mutableIntStateOf(-1) }
    var expandedDayDate by remember(provider, snapshot.latitude, snapshot.longitude, useFahrenheit) { mutableStateOf<LocalDate?>(null) }

    var forecastState by remember(provider, snapshot.latitude, snapshot.longitude, useFahrenheit) {
        val cached = WeatherForecastRepository.getCachedForecast(
            provider = provider,
            latitude = snapshot.latitude,
            longitude = snapshot.longitude,
            useFahrenheit = useFahrenheit
        )
        mutableStateOf<WeatherForecastUiState>(
            if (cached != null) WeatherForecastUiState.Loaded(cached) else WeatherForecastUiState.Loading
        )
    }

    LaunchedEffect(
        provider,
        apiKey,
        snapshot.latitude,
        snapshot.longitude,
        useFahrenheit,
        forecastRefreshTick
    ) {
        val force = forecastRefreshTick > 0
        if (force || forecastState !is WeatherForecastUiState.Loaded) {
            forecastState = WeatherForecastUiState.Loading
        }
        forecastState = WeatherForecastRepository.fetchExtendedForecast(
            provider = provider,
            apiKey = apiKey,
            latitude = snapshot.latitude,
            longitude = snapshot.longitude,
            useFahrenheit = useFahrenheit,
            forceRefresh = force
        )
    }

    val loadedForecast = (forecastState as? WeatherForecastUiState.Loaded)?.forecast
    val extras = loadedForecast?.currentExtras ?: CurrentForecastExtras()

    val updatedLabel = remember(snapshot.fetchedAtMillis, is24Hour) {
        if (snapshot.fetchedAtMillis > 0L) {
            "Updated ${CalendarRepository.formatLocalTime(snapshot.fetchedAtMillis, is24Hour)}"
        } else {
            provider.label
        }
    }
    val cardShape = MaterialTheme.shapes.medium
    val chipShape = MaterialTheme.shapes.small

    val effectiveSunriseMs = snapshot.sunriseEpochMillis ?: extras.sunriseEpochMillis
    val effectiveSunsetMs = snapshot.sunsetEpochMillis ?: extras.sunsetEpochMillis

    LauncherBottomSheetDialog(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            // Pinned header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_weather),
                        contentDescription = null,
                        tint = palette.tertiary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = snapshot.locationName.ifBlank { "Local Weather" },
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$updatedLabel • ${provider.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = {
                        onRefreshCurrent()
                        forecastRefreshTick++
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_refresh),
                        contentDescription = "Refresh forecast",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_settings),
                        contentDescription = "Weather settings",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.done),
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(10.dp))

            // Scrollable forecast body
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Hero current summary card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(palette.cardSurfaceSubtle)
                        .border(0.75.dp, palette.borderSubtle, cardShape)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WeatherConditionIcon(
                            snapshot = snapshot,
                            iconStyle = iconStyle,
                            size = 54.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = "${snapshot.temperatureDegrees.roundToInt()}${snapshot.unitSymbol}",
                                    style = MaterialTheme.typography.headlineLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary
                                )
                                val hi = snapshot.maxTempDegrees ?: loadedForecast?.daily?.firstOrNull()?.maxTempDegrees
                                val lo = snapshot.minTempDegrees ?: loadedForecast?.daily?.firstOrNull()?.minTempDegrees
                                if (hi != null && lo != null) {
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "H ${hi.roundToInt()}°  L ${lo.roundToInt()}°",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.textSecondary,
                                        modifier = Modifier.padding(bottom = 6.dp)
                                    )
                                }
                            }
                            Text(
                                text = buildString {
                                    append(snapshot.conditionText)
                                    snapshot.feelsLikeDegrees?.let { fl ->
                                        append(" • Feels like ${fl.roundToInt()}°")
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Structured 2-column rich metrics grid
                    val detailTiles = remember(snapshot, extras) {
                        buildList<Triple<String, String, String?>> {
                            val rainProb = snapshot.rainProbabilityPercent
                            if (rainProb != null || extras.precipitationAmountText != null) {
                                add(
                                    Triple(
                                        "Precipitation",
                                        rainProb?.let { "$it%" } ?: extras.precipitationAmountText.orEmpty(),
                                        if (rainProb != null) extras.precipitationAmountText else null
                                    )
                                )
                            }
                            if (snapshot.humidityPercent != null || extras.dewPointDegrees != null) {
                                add(
                                    Triple(
                                        "Humidity",
                                        snapshot.humidityPercent?.let { "$it%" } ?: "—",
                                        extras.dewPointDegrees?.let { "Dew point ${it.roundToInt()}°" }
                                    )
                                )
                            }
                            if (!snapshot.windSpeedText.isNullOrBlank() || extras.windGustsText != null) {
                                val dir = formatCompassDirection(extras.windDirectionDegrees)
                                val mainWind = buildString {
                                    append(snapshot.windSpeedText ?: "—")
                                    if (dir != null) append(" $dir")
                                }
                                add(
                                    Triple(
                                        "Wind",
                                        mainWind,
                                        extras.windGustsText?.let { "Gusts $it" }
                                    )
                                )
                            }
                            extras.uvIndex?.let { uv ->
                                add(
                                    Triple(
                                        "UV Index",
                                        "${String.format(Locale.US, "%.1f", uv)} (${formatUvRiskLabel(uv)})",
                                        null
                                    )
                                )
                            }
                            extras.pressureHpa?.let { hpa ->
                                add(Triple("Pressure", "$hpa hPa", null))
                            }
                            if (extras.cloudCoverPercent != null || extras.visibilityText != null) {
                                add(
                                    Triple(
                                        if (extras.visibilityText != null) "Visibility" else "Cloud cover",
                                        extras.visibilityText ?: "${extras.cloudCoverPercent}%",
                                        if (extras.visibilityText != null && extras.cloudCoverPercent != null) {
                                            "Clouds ${extras.cloudCoverPercent}%"
                                        } else {
                                            null
                                        }
                                    )
                                )
                            }
                        }
                    }
                    if (detailTiles.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            detailTiles.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Min),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    pair.forEach { (label, value, sub) ->
                                        WeatherMetricTile(
                                            label = label,
                                            value = value,
                                            subtitle = sub,
                                            shape = chipShape,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                        )
                                    }
                                    if (pair.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    // Daylight & sun progress bar when sunrise & sunset are known
                    if (effectiveSunriseMs != null && effectiveSunsetMs != null && effectiveSunsetMs > effectiveSunriseMs) {
                        DaylightProgressCard(
                            sunriseMs = effectiveSunriseMs,
                            sunsetMs = effectiveSunsetMs,
                            is24Hour = is24Hour,
                            shape = chipShape
                        )
                    }
                }

                // Extended forecast section (Hourly + 7-Day)
                when (val state = forecastState) {
                    WeatherForecastUiState.Loading -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(cardShape)
                                .background(palette.cardSurfaceSubtle)
                                .border(0.75.dp, palette.borderSubtle, cardShape)
                                .padding(vertical = 22.dp, horizontal = 16.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                            LoadingIndicator(
                                modifier = Modifier.size(22.dp),
                                color = palette.primary
                            )
                                strokeWidth = 2.dp,
                                color = palette.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Loading hourly & 7-day forecast…",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                        }
                    }

                    is WeatherForecastUiState.Error -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(cardShape)
                                .background(palette.cardSurfaceSubtle)
                                .border(0.75.dp, palette.borderSubtle, cardShape)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { forecastRefreshTick++ }) {
                                Text("Retry", color = palette.primary, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    is WeatherForecastUiState.Loaded -> {
                        val forecast = state.forecast

                        if (forecast.hourly.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Next 24 hours",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "Tap an hour for details",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(horizontal = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                itemsIndexed(
                                    items = forecast.hourly,
                                    key = { idx, pt -> "${pt.epochMillis}_$idx" },
                                    contentType = { _, _ -> "hourly_forecast" }
                                ) { idx, pt ->
                                    HourlyForecastCard(
                                        point = pt,
                                        isFirst = idx == 0,
                                        isSelected = selectedHourIndex == idx,
                                        is24Hour = is24Hour,
                                        iconStyle = iconStyle,
                                        shape = chipShape,
                                        onClick = {
                                            selectedHourIndex = if (selectedHourIndex == idx) -1 else idx
                                        }
                                    )
                                }
                            }

                            val inspectedHour = forecast.hourly.getOrNull(selectedHourIndex)
                            AnimatedVisibility(visible = inspectedHour != null) {
                                if (inspectedHour != null) {
                                    SelectedHourDetailStrip(
                                        point = inspectedHour,
                                        is24Hour = is24Hour,
                                        unitSymbol = forecast.unitSymbol,
                                        shape = chipShape
                                    )
                                }
                            }
                        }

                        if (forecast.daily.isNotEmpty()) {
                            val today = remember(LocalSystemTimeChangeTick.current) { LocalDate.now() }
                            val weekMin = remember(forecast.daily) {
                                forecast.daily.minOf { it.minTempDegrees }
                            }
                            val weekMax = remember(forecast.daily) {
                                forecast.daily.maxOf { it.maxTempDegrees }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${forecast.daily.size}-day forecast",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "Tap a day to expand",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(cardShape)
                                    .background(palette.cardSurfaceSubtle)
                                    .border(0.75.dp, palette.borderSubtle, cardShape)
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                forecast.daily.forEachIndexed { idx, day ->
                                    val isExpanded = expandedDayDate == day.date
                                    DailyForecastRow(
                                        day = day,
                                        dayLabel = formatForecastDayLabel(day.date, today),
                                        isToday = day.date == today,
                                        currentTempDegrees = if (day.date == today) snapshot.temperatureDegrees else null,
                                        weekMin = weekMin,
                                        weekMax = weekMax,
                                        iconStyle = iconStyle,
                                        isExpanded = isExpanded,
                                        is24Hour = is24Hour,
                                        onToggleExpand = {
                                            expandedDayDate = if (isExpanded) null else day.date
                                        }
                                    )
                                    if (idx < forecast.daily.lastIndex) {
                                        HorizontalDivider(color = palette.divider.copy(alpha = 0.6f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Pinned footer
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onOpenWeatherApp != null) {
                        TextButton(
                            onClick = {
                                onDismiss()
                                onOpenWeatherApp()
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_apps),
                                contentDescription = null,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Weather app",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    TextButton(
                        onClick = {
                            onDismiss()
                            onOpenWebForecast()
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_link),
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Browser",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.done),
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun WeatherMetricTile(
    label: String,
    value: String,
    subtitle: String?,
    shape: Shape,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    Column(
        modifier = modifier
            .clip(shape)
            .background(palette.cardSurfaceElevated)
            .border(0.65.dp, palette.borderSubtle, shape)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DaylightProgressCard(
    sunriseMs: Long,
    sunsetMs: Long,
    is24Hour: Boolean,
    shape: Shape
) {
    val palette = LocalLauncherPalette.current
    val nowMs = remember(sunriseMs, sunsetMs, LocalSystemTimeChangeTick.current) { System.currentTimeMillis() }
    val progress = ((nowMs - sunriseMs).toFloat() / (sunsetMs - sunriseMs).coerceAtLeast(1L).toFloat())
        .coerceIn(0f, 1f)
    val isSunUp = nowMs in sunriseMs..sunsetMs
    val sunriseText = remember(sunriseMs, is24Hour) { CalendarRepository.formatLocalTime(sunriseMs, is24Hour) }
    val sunsetText = remember(sunsetMs, is24Hour) { CalendarRepository.formatLocalTime(sunsetMs, is24Hour) }
    val daylightText = remember(sunriseMs, sunsetMs) { formatDaylightDuration(sunriseMs, sunsetMs) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.cardSurfaceElevated)
            .border(0.65.dp, palette.borderSubtle, shape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = "Sunrise",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = sunriseText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (daylightText != null) {
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Daylight",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = daylightText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = "Sunset",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = sunsetText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
        ) {
            val cy = size.height / 2f
            val trackH = 4.dp.toPx()
            val radius = CornerRadius(trackH / 2f, trackH / 2f)
            drawRoundRect(
                color = palette.borderSubtle,
                topLeft = Offset(0f, cy - trackH / 2f),
                size = Size(size.width, trackH),
                cornerRadius = radius
            )
            val filledW = (size.width * progress).coerceIn(0f, size.width)
            if (filledW > 0f) {
                drawRoundRect(
                    color = palette.tertiary,
                    topLeft = Offset(0f, cy - trackH / 2f),
                    size = Size(filledW, trackH),
                    cornerRadius = radius
                )
            }
            if (isSunUp) {
                val dotX = filledW.coerceIn(4.dp.toPx(), (size.width - 4.dp.toPx()).coerceAtLeast(4.dp.toPx()))
                drawCircle(
                    color = palette.primary,
                    radius = 4.dp.toPx(),
                    center = Offset(dotX, cy)
                )
            }
        }
    }
}

@Composable
private fun HourlyForecastCard(
    point: HourlyForecastPoint,
    isFirst: Boolean,
    isSelected: Boolean,
    is24Hour: Boolean,
    iconStyle: WeatherIconStyle,
    shape: Shape,
    onClick: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val timeText = remember(point.epochMillis, isFirst, is24Hour) {
        if (isFirst) "Now" else formatForecastHour(point.epochMillis, is24Hour)
    }
    val highlighted = isSelected || isFirst
    Column(
        modifier = Modifier
            .width(66.dp)
            .clip(shape)
            .background(
                when {
                    isSelected -> palette.primaryContainer
                    isFirst -> palette.primaryContainer.copy(alpha = 0.50f)
                    else -> palette.cardSurfaceSubtle
                }
            )
            .border(
                width = if (isSelected) 1.5.dp else if (isFirst) 1.dp else 0.75.dp,
                color = if (highlighted) palette.primary.copy(alpha = if (isSelected) 1f else 0.65f) else palette.borderSubtle,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = timeText,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Normal,
            color = if (highlighted) palette.onPrimaryContainer else palette.textMuted,
            maxLines = 1
        )
        WeatherConditionIcon(
            conditionType = point.conditionType,
            conditionText = point.conditionText,
            isNight = point.isDaytime == false,
            iconStyle = iconStyle,
            size = 24.dp
        )
        Text(
            text = "${point.temperatureDegrees.roundToInt()}°",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (highlighted) palette.onPrimaryContainer else palette.textPrimary,
            maxLines = 1
        )
        val rain = point.rainProbabilityPercent ?: 0
        Text(
            text = if (rain > 0) "$rain%" else " ",
            style = MaterialTheme.typography.labelSmall,
            color = palette.primary,
            maxLines = 1
        )
    }
}

@Composable
private fun SelectedHourDetailStrip(
    point: HourlyForecastPoint,
    is24Hour: Boolean,
    unitSymbol: String,
    shape: Shape
) {
    val palette = LocalLauncherPalette.current
    val timeLabel = remember(point.epochMillis, is24Hour) { formatForecastHour(point.epochMillis, is24Hour) }
    val facts = remember(point, unitSymbol) {
        buildList {
            point.feelsLikeDegrees?.let { add("Feels ${it.roundToInt()}$unitSymbol") }
            point.rainProbabilityPercent?.let { prob ->
                val amt = point.precipitationAmountText?.let { " ($it)" }.orEmpty()
                add("Rain $prob%$amt")
            }
            point.humidityPercent?.let { add("Humidity $it%") }
            point.windSpeedText?.let { add("Wind $it") }
            point.uvIndex?.let { uv -> add("UV ${String.format(Locale.US, "%.1f", uv)}") }
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.primaryContainer.copy(alpha = 0.35f))
            .border(0.75.dp, palette.primary.copy(alpha = 0.45f), shape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "$timeLabel • ${point.conditionText} • ${point.temperatureDegrees.roundToInt()}$unitSymbol",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary
        )
        if (facts.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                facts.forEach { fact ->
                    Text(
                        text = fact,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyForecastRow(
    day: DailyForecastPoint,
    dayLabel: String,
    isToday: Boolean,
    currentTempDegrees: Double?,
    weekMin: Double,
    weekMax: Double,
    iconStyle: WeatherIconStyle,
    isExpanded: Boolean,
    is24Hour: Boolean,
    onToggleExpand: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val span = (weekMax - weekMin).coerceAtLeast(1.0)
    val startFrac = ((day.minTempDegrees - weekMin) / span).toFloat().coerceIn(0f, 1f)
    val endFrac = ((day.maxTempDegrees - weekMin) / span).toFloat().coerceIn(startFrac, 1f)
    val currentFrac = currentTempDegrees?.let { ((it - weekMin) / span).toFloat().coerceIn(startFrac, endFrac) }
    val barBrush = remember(palette.primary, palette.tertiary) {
        Brush.horizontalGradient(listOf(palette.primary, palette.tertiary))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleExpand)
            .padding(vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = dayLabel,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Medium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(82.dp)
            )
            Row(
                modifier = Modifier.width(54.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                WeatherConditionIcon(
                    conditionType = day.conditionType,
                    conditionText = day.conditionText,
                    isNight = false,
                    iconStyle = iconStyle,
                    size = 22.dp
                )
                val rain = day.rainProbabilityPercent ?: 0
                if (rain > 0) {
                    Text(
                        text = "$rain%",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            Text(
                text = "${day.minTempDegrees.roundToInt()}°",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textMuted,
                textAlign = TextAlign.End,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.width(36.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(8.dp)
            ) {
                val trackH = 5.dp.toPx()
                val cy = size.height / 2f
                val radius = CornerRadius(trackH / 2f, trackH / 2f)
                drawRoundRect(
                    color = palette.borderSubtle,
                    topLeft = Offset(0f, cy - trackH / 2f),
                    size = Size(size.width, trackH),
                    cornerRadius = radius
                )
                val barLeft = size.width * startFrac
                val barWidth = (size.width * (endFrac - startFrac)).coerceAtLeast(trackH)
                val clampedLeft = barLeft.coerceIn(0f, (size.width - barWidth).coerceAtLeast(0f))
                drawRoundRect(
                    brush = barBrush,
                    topLeft = Offset(clampedLeft, cy - trackH / 2f),
                    size = Size(barWidth.coerceAtMost(size.width), trackH),
                    cornerRadius = radius
                )
                if (currentFrac != null) {
                    val dotX = (size.width * currentFrac).coerceIn(3.5.dp.toPx(), (size.width - 3.5.dp.toPx()).coerceAtLeast(3.5.dp.toPx()))
                    drawCircle(
                        color = palette.dialogSurface.copy(alpha = 1f),
                        radius = 4.dp.toPx(),
                        center = Offset(dotX, cy)
                    )
                    drawCircle(
                        color = palette.textPrimary,
                        radius = 2.5.dp.toPx(),
                        center = Offset(dotX, cy)
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "${day.maxTempDegrees.roundToInt()}°",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                textAlign = TextAlign.End,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.width(36.dp)
            )
        }

        AnimatedVisibility(visible = isExpanded) {
            val details = remember(day, is24Hour) {
                buildList {
                    add(day.conditionText)
                    day.rainProbabilityPercent?.let { prob ->
                        val amt = day.precipitationAmountText?.let { " ($it)" }.orEmpty()
                        add("Rain $prob%$amt")
                    } ?: day.precipitationAmountText?.let { add("Precip $it") }
                    day.windSpeedMaxText?.let { add("Max wind $it") }
                    day.uvIndexMax?.let { uv -> add("UV ${String.format(Locale.US, "%.1f", uv)} (${formatUvRiskLabel(uv)})") }
                    if (day.sunriseEpochMillis != null && day.sunsetEpochMillis != null) {
                        val sr = CalendarRepository.formatLocalTime(day.sunriseEpochMillis, is24Hour)
                        val ss = CalendarRepository.formatLocalTime(day.sunsetEpochMillis, is24Hour)
                        add("Sun $sr–$ss")
                    }
                }
            }
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, start = 4.dp, end = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                details.forEachIndexed { idx, txt ->
                    Text(
                        text = txt,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (idx == 0) FontWeight.Medium else FontWeight.Normal,
                        color = if (idx == 0) palette.textPrimary else palette.textSecondary
                    )
                }
            }
        }
    }
}
