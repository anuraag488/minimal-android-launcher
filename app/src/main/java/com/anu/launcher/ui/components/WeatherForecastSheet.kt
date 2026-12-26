package com.anu.launcher.ui.components

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.CalendarRepository
import com.anu.launcher.data.DailyForecastPoint
import com.anu.launcher.data.HourlyForecastPoint
import com.anu.launcher.data.WeatherForecastRepository
import com.anu.launcher.data.WeatherForecastUiState
import com.anu.launcher.data.WeatherSnapshot
import com.anu.launcher.model.WeatherIconStyle
import com.anu.launcher.model.WeatherProviderOption
import com.anu.launcher.ui.theme.LocalLauncherPalette
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val ForecastDayShortFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EEE", Locale.getDefault())

private val ForecastHour24Formatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())

private val ForecastHour12Formatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("h a", Locale.getDefault())

private fun formatForecastHour(epochMillis: Long, is24Hour: Boolean): String {
    val zdt = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
    return zdt.format(if (is24Hour) ForecastHour24Formatter else ForecastHour12Formatter)
}

private fun formatForecastDayLabel(date: LocalDate, today: LocalDate): String = when (date) {
    today -> "Today"
    today.plusDays(1) -> "Tomorrow"
    else -> date.format(ForecastDayShortFormatter)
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
    onOpenWebForecast: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val context = LocalContext.current
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }

    var forecastRefreshTick by remember { mutableIntStateOf(0) }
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

    val updatedLabel = remember(snapshot.fetchedAtMillis, is24Hour) {
        if (snapshot.fetchedAtMillis > 0L) {
            "Updated ${CalendarRepository.formatLocalTime(snapshot.fetchedAtMillis, is24Hour)}"
        } else {
            provider.label
        }
    }
    val cardShape = MaterialTheme.shapes.medium
    val chipShape = MaterialTheme.shapes.small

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
                            size = 52.dp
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
                                if (snapshot.maxTempDegrees != null && snapshot.minTempDegrees != null) {
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "H ${snapshot.maxTempDegrees.roundToInt()}°  L ${snapshot.minTempDegrees.roundToInt()}°",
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

                    val metricPills = remember(snapshot) {
                        buildList {
                            snapshot.rainProbabilityPercent?.let { add("Rain" to "$it%") }
                            snapshot.humidityPercent?.let { add("Humidity" to "$it%") }
                            snapshot.windSpeedText?.takeIf { it.isNotBlank() }?.let { add("Wind" to it) }
                            snapshot.sunriseTimeText?.takeIf { it.isNotBlank() }?.let { add("Sunrise" to it) }
                            snapshot.sunsetTimeText?.takeIf { it.isNotBlank() }?.let { add("Sunset" to it) }
                        }
                    }
                    if (metricPills.isNotEmpty()) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            metricPills.forEach { (label, value) ->
                                Row(
                                    modifier = Modifier
                                        .clip(chipShape)
                                        .background(palette.cardSurfaceElevated)
                                        .border(0.65.dp, palette.borderSubtle, chipShape)
                                        .padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted
                                    )
                                    Text(
                                        text = value,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.textPrimary
                                    )
                                }
                            }
                        }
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
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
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
                            Text(
                                text = "Next 24 hours",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.primary
                            )
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(horizontal = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                itemsIndexed(
                                    items = forecast.hourly,
                                    key = { idx, pt -> "${pt.epochMillis}_$idx" }
                                ) { idx, pt ->
                                    HourlyForecastCard(
                                        point = pt,
                                        isFirst = idx == 0,
                                        is24Hour = is24Hour,
                                        iconStyle = iconStyle,
                                        shape = chipShape
                                    )
                                }
                            }
                        }

                        if (forecast.daily.isNotEmpty()) {
                            val today = remember { LocalDate.now() }
                            val weekMin = remember(forecast.daily) {
                                forecast.daily.minOf { it.minTempDegrees }
                            }
                            val weekMax = remember(forecast.daily) {
                                forecast.daily.maxOf { it.maxTempDegrees }
                            }
                            Text(
                                text = "${forecast.daily.size}-day forecast",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.primary
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(cardShape)
                                    .background(palette.cardSurfaceSubtle)
                                    .border(0.75.dp, palette.borderSubtle, cardShape)
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                forecast.daily.forEachIndexed { idx, day ->
                                    DailyForecastRow(
                                        day = day,
                                        dayLabel = formatForecastDayLabel(day.date, today),
                                        weekMin = weekMin,
                                        weekMax = weekMax,
                                        iconStyle = iconStyle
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        onDismiss()
                        onOpenWebForecast()
                    }
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_link),
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Open in browser",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                }
                TextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.done),
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun HourlyForecastCard(
    point: HourlyForecastPoint,
    isFirst: Boolean,
    is24Hour: Boolean,
    iconStyle: WeatherIconStyle,
    shape: Shape
) {
    val palette = LocalLauncherPalette.current
    val timeText = remember(point.epochMillis, isFirst, is24Hour) {
        if (isFirst) "Now" else formatForecastHour(point.epochMillis, is24Hour)
    }
    Column(
        modifier = Modifier
            .width(64.dp)
            .clip(shape)
            .background(if (isFirst) palette.primaryContainer.copy(alpha = 0.55f) else palette.cardSurfaceSubtle)
            .border(
                width = if (isFirst) 1.dp else 0.75.dp,
                color = if (isFirst) palette.primary.copy(alpha = 0.65f) else palette.borderSubtle,
                shape = shape
            )
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = timeText,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isFirst) FontWeight.SemiBold else FontWeight.Normal,
            color = if (isFirst) palette.onPrimaryContainer else palette.textMuted,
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
            color = if (isFirst) palette.onPrimaryContainer else palette.textPrimary,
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
private fun DailyForecastRow(
    day: DailyForecastPoint,
    dayLabel: String,
    weekMin: Double,
    weekMax: Double,
    iconStyle: WeatherIconStyle
) {
    val palette = LocalLauncherPalette.current
    val span = (weekMax - weekMin).coerceAtLeast(1.0)
    val startFrac = ((day.minTempDegrees - weekMin) / span).toFloat().coerceIn(0f, 1f)
    val endFrac = ((day.maxTempDegrees - weekMin) / span).toFloat().coerceIn(startFrac, 1f)
    val barBrush = remember(palette.primary, palette.tertiary) {
        Brush.horizontalGradient(listOf(palette.primary, palette.tertiary))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = dayLabel,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (dayLabel == "Today") FontWeight.SemiBold else FontWeight.Medium,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(68.dp)
        )
        Row(
            modifier = Modifier.width(64.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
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
                    maxLines = 1
                )
            }
        }
        Text(
            text = "${day.minTempDegrees.roundToInt()}°",
            style = MaterialTheme.typography.labelMedium,
            color = palette.textMuted,
            textAlign = TextAlign.End,
            modifier = Modifier.width(34.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
        ) {
            val radius = CornerRadius(size.height / 2f, size.height / 2f)
            drawRoundRect(
                color = palette.borderSubtle,
                topLeft = Offset.Zero,
                size = size,
                cornerRadius = radius
            )
            val barLeft = size.width * startFrac
            val barWidth = (size.width * (endFrac - startFrac)).coerceAtLeast(size.height)
            val clampedLeft = barLeft.coerceIn(0f, (size.width - barWidth).coerceAtLeast(0f))
            drawRoundRect(
                brush = barBrush,
                topLeft = Offset(clampedLeft, 0f),
                size = Size(barWidth.coerceAtMost(size.width), size.height),
                cornerRadius = radius
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "${day.maxTempDegrees.roundToInt()}°",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary,
            textAlign = TextAlign.End,
            modifier = Modifier.width(34.dp)
        )
    }
}
