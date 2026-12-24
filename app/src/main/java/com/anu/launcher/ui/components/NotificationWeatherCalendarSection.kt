package com.anu.launcher.ui.components

import kotlin.math.roundToInt

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.runtime.Immutable
import android.text.format.DateFormat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.CalendarRepository
import com.anu.launcher.data.UpcomingCalendarEvent
import com.anu.launcher.data.WeatherSnapshot
import com.anu.launcher.data.WeatherUiState
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

@Immutable
data class WeatherDisplayOptions(
    val showFeelsLike: Boolean = true,
    val showHighLow: Boolean = true,
    val showHumidity: Boolean = false,
    val showPrecipitation: Boolean = false,
    val showWind: Boolean = false,
    val showSunrise: Boolean = false,
    val showSunset: Boolean = false
)

val LocalWeatherDisplayOptions = compositionLocalOf { WeatherDisplayOptions() }

@Composable
internal fun WeatherCalendarCombinedCard(
    showWeather: Boolean,
    weatherState: WeatherUiState,
    showCalendar: Boolean,
    hasCalendarPermission: Boolean,
    upcomingEvents: List<UpcomingCalendarEvent>,
    cardCornerRadius: Dp = 14.dp,
    fillHeight: Boolean = false,
    onLongPress: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val dispatch = LocalLauncherDispatch.current
    val onRefreshWeather: () -> Unit = { dispatch(LauncherCommand.RefreshWeather) }
    val onConfigureWeather: () -> Unit = { dispatch(LauncherCommand.ConfigureWeather) }
    val onRequestLocationPermission: () -> Unit = { dispatch(LauncherCommand.RequestLocationPermission) }
    val onOpenWeatherDetails: () -> Unit = { dispatch(LauncherCommand.OpenWeatherDetails) }
    val onRequestCalendarPermission: () -> Unit = { dispatch(LauncherCommand.RequestCalendarPermission) }
    val onOpenCalendarEvent: (UpcomingCalendarEvent) -> Unit = { dispatch(LauncherCommand.OpenCalendarEvent(it)) }
    val onOpenCalendarApp: () -> Unit = { dispatch(LauncherCommand.OpenCalendarApp) }
    val combinedShape = remember(cardCornerRadius) { RoundedCornerShape(cardCornerRadius) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (fillHeight) Modifier.fillMaxHeight() else Modifier)
            .wallpaperBlurBackdrop(shape = combinedShape)
            .frostedGlassSurface(
                palette = palette,
                shape = combinedShape,
                surfaceColor = palette.cardSurfaceSubtle,
                borderWidth = 0.75.dp,
                elevatedSheen = false
            ),
        contentAlignment = if (fillHeight) Alignment.CenterStart else Alignment.TopStart
    ) {
        val tightHeight = fillHeight && maxHeight < 142.dp
        val contentPadV = if (tightHeight) 4.dp else 6.dp
        val sideBySide = showWeather && showCalendar && maxWidth >= 220.dp

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (fillHeight) Modifier.fillMaxHeight() else Modifier)
                .padding(horizontal = 8.dp, vertical = contentPadV),
            contentAlignment = if (fillHeight) Alignment.CenterStart else Alignment.TopStart
        ) {
        when {
            sideBySide -> {
                val dividerColor = palette.divider
                val weatherScrollMod = if (fillHeight) Modifier.verticalScroll(rememberScrollState()) else Modifier
                val calendarScrollMod = if (fillHeight) Modifier.verticalScroll(rememberScrollState()) else Modifier
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (fillHeight) Modifier.fillMaxHeight() else Modifier)
                        .drawBehind {
                            val x = size.width * 0.5f
                            val inset = 3.dp.toPx()
                            drawLine(
                                color = dividerColor,
                                start = Offset(x, inset),
                                end = Offset(x, (size.height - inset).coerceAtLeast(inset)),
                                strokeWidth = 1.dp.toPx()
                            )
                        },
                    verticalAlignment = if (fillHeight) Alignment.CenterVertically else Alignment.Top
                ) {
                    // Left side (50%): Weather (Google Weather API)
                    WeatherSidePane(
                        weatherState = weatherState,
                        compact = true,
                        tightHeight = tightHeight,
                        cardCornerRadius = cardCornerRadius,
                        onRefresh = onRefreshWeather,
                        onConfigure = onConfigureWeather,
                        onRequestLocation = onRequestLocationPermission,
                        onOpenDetails = onOpenWeatherDetails,
                        onLongPress = onLongPress,
                        modifier = Modifier
                            .weight(1f)
                            .then(weatherScrollMod)
                            .padding(end = 6.dp)
                    )

                    // Right side (50%): Upcoming Calendar Events
                    CalendarSidePane(
                        hasCalendarPermission = hasCalendarPermission,
                        events = upcomingEvents,
                        compact = true,
                        tightHeight = tightHeight,
                        onRequestPermission = onRequestCalendarPermission,
                        onOpenEvent = onOpenCalendarEvent,
                        onOpenCalendarApp = onOpenCalendarApp,
                        cardCornerRadius = cardCornerRadius,
                        onLongPress = onLongPress,
                        modifier = Modifier
                            .weight(1f)
                            .then(calendarScrollMod)
                            .padding(start = 8.dp)
                    )
                }
            }

            showWeather && showCalendar -> {
                // Very narrow card fallback: keep both inside the single card stacked cleanly
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (fillHeight) Modifier.verticalScroll(rememberScrollState()) else Modifier),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WeatherSidePane(
                        weatherState = weatherState,
                        compact = false,
                        cardCornerRadius = cardCornerRadius,
                        onRefresh = onRefreshWeather,
                        onConfigure = onConfigureWeather,
                        onRequestLocation = onRequestLocationPermission,
                        onOpenDetails = onOpenWeatherDetails,
                        onLongPress = onLongPress,
                        modifier = Modifier.fillMaxWidth()
                    )
                    HorizontalDivider(color = palette.divider)
                    CalendarSidePane(
                        hasCalendarPermission = hasCalendarPermission,
                        events = upcomingEvents,
                        compact = false,
                        onRequestPermission = onRequestCalendarPermission,
                        onOpenEvent = onOpenCalendarEvent,
                        onOpenCalendarApp = onOpenCalendarApp,
                        cardCornerRadius = cardCornerRadius,
                        onLongPress = onLongPress,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            showWeather -> {
                WeatherSidePane(
                    weatherState = weatherState,
                    compact = false,
                    cardCornerRadius = cardCornerRadius,
                    onRefresh = onRefreshWeather,
                    onConfigure = onConfigureWeather,
                    onRequestLocation = onRequestLocationPermission,
                    onOpenDetails = onOpenWeatherDetails,
                    onLongPress = onLongPress,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (fillHeight) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                )
            }

            showCalendar -> {
                CalendarSidePane(
                    hasCalendarPermission = hasCalendarPermission,
                    events = upcomingEvents,
                    compact = false,
                    tightHeight = tightHeight,
                    onRequestPermission = onRequestCalendarPermission,
                    onOpenEvent = onOpenCalendarEvent,
                    onOpenCalendarApp = onOpenCalendarApp,
                    cardCornerRadius = cardCornerRadius,
                    onLongPress = onLongPress,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (fillHeight) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                )
            }
        }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WeatherSidePane(
    weatherState: WeatherUiState,
    compact: Boolean,
    tightHeight: Boolean = false,
    cardCornerRadius: Dp = 14.dp,
    onRefresh: () -> Unit,
    onConfigure: () -> Unit,
    onRequestLocation: () -> Unit,
    onOpenDetails: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val rippleShape = RoundedCornerShape((cardCornerRadius * 0.45f).coerceIn(0.dp, 6.dp))

    Column(
        modifier = modifier
            .clip(rippleShape)
            .combinedClickable(
                onClick = {
                    when (weatherState) {
                        is WeatherUiState.MissingApiKey -> onConfigure()
                        is WeatherUiState.NeedsLocation -> onRequestLocation()
                        is WeatherUiState.Loaded -> onOpenDetails()
                        is WeatherUiState.Error -> {
                            if (weatherState.previous != null && weatherState.isTransientNetworkError) {
                                onOpenDetails()
                            } else {
                                onRefresh()
                            }
                        }
                        is WeatherUiState.Loading -> if (weatherState.previous != null) onOpenDetails()
                    }
                },
                onLongClick = onLongPress
            )
            .padding(horizontal = 4.dp, vertical = 2.dp)
    ) {
        when (weatherState) {
            is WeatherUiState.MissingApiKey -> {
                if (compact) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(R.drawable.ic_weather),
                            contentDescription = null,
                            tint = palette.tertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Weather",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Add Weather API key",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.pillBackground)
                            .clickable(onClick = onConfigure)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Setup",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                } else {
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
                            Column {
                                Text(
                                    text = "Weather",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Tap to configure Weather provider & API key",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        TextButton(
                            onClick = onConfigure,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Text("Setup", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                        }
                    }
                }
            }

            is WeatherUiState.NeedsLocation -> {
                if (compact) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(R.drawable.ic_weather),
                            contentDescription = null,
                            tint = palette.tertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Weather",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = "Allow location or set a city",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(palette.pillBackground)
                                .clickable(onClick = onRequestLocation)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text("Allow", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(palette.cardSurfaceSubtle)
                                .clickable(onClick = onConfigure)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text("City", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        }
                    }
                } else {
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
                            Column {
                                Text(
                                    text = "Weather location needed",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Allow location or enter a city",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = onRequestLocation,
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text("Allow", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                            }
                            TextButton(
                                onClick = onConfigure,
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text("City", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                            }
                        }
                    }
                }
            }

            is WeatherUiState.Loading -> {
                val prev = weatherState.previous
                if (prev != null) {
                    WeatherLoadedContent(
                        snapshot = prev,
                        compact = compact,
                        tightHeight = tightHeight,
                        isRefreshing = true,
                        onRefresh = onRefresh,
                        onConfigure = onConfigure
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                        LoadingIndicator(
                            color = palette.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Updating…",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }
            }

            is WeatherUiState.Loaded -> {
                WeatherLoadedContent(
                    snapshot = weatherState.snapshot,
                    compact = compact,
                    tightHeight = tightHeight,
                    isRefreshing = false,
                    onRefresh = onRefresh,
                    onConfigure = onConfigure
                )
            }

            is WeatherUiState.Error -> {
                val prev = weatherState.previous
                if (prev != null) {
                    WeatherLoadedContent(
                        snapshot = prev,
                        compact = compact,
                        tightHeight = tightHeight,
                        isRefreshing = false,
                        onRefresh = onRefresh,
                        onConfigure = onConfigure
                    )
                    if (!weatherState.isTransientNetworkError) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = weatherState.message,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.danger,
                            maxLines = if (compact) 2 else 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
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
                                tint = palette.danger,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Weather error",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.danger,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onRefresh, modifier = Modifier.size(24.dp)) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_refresh),
                                    contentDescription = "Retry weather",
                                    tint = palette.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            IconButton(onClick = onConfigure, modifier = Modifier.size(22.dp)) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_settings),
                                    contentDescription = "Weather settings",
                                    tint = palette.textMuted,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = weatherState.message,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.danger.copy(alpha = 0.9f),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun WeatherLoadedContent(
    snapshot: WeatherSnapshot,
    compact: Boolean,
    tightHeight: Boolean = false,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onConfigure: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val options = LocalWeatherDisplayOptions.current
    val tempDisplay = "${snapshot.temperatureDegrees.roundToInt()}${snapshot.unitSymbol}"

    if (compact) {
        // Left-side stacked layout designed for the equal-width (50%) Weather pane
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = snapshot.locationName.ifBlank { "Weather" },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.size(if (tightHeight) 18.dp else 22.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_refresh),
                        contentDescription = "Refresh weather",
                        tint = if (isRefreshing) palette.primary else palette.textMuted,
                        modifier = Modifier.size(if (tightHeight) 12.dp else 13.dp)
                    )
                }
                IconButton(
                    onClick = onConfigure,
                    modifier = Modifier.size(if (tightHeight) 18.dp else 20.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_settings),
                        contentDescription = "Weather settings",
                        tint = palette.textHint,
                        modifier = Modifier.size(if (tightHeight) 11.dp else 12.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (tightHeight) 2.dp else 4.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (snapshot.iconBitmap != null) {
                    Image(
                        bitmap = snapshot.iconBitmap,
                        contentDescription = snapshot.conditionText,
                        modifier = Modifier.size(if (tightHeight) 24.dp else 30.dp)
                    )
                } else {
                    Icon(
                        painter = painterResource(R.drawable.ic_weather),
                        contentDescription = snapshot.conditionText,
                        tint = palette.tertiary,
                        modifier = Modifier.size(if (tightHeight) 22.dp else 26.dp)
                    )
                }
                Spacer(modifier = Modifier.width(if (tightHeight) 5.dp else 6.dp))
                Text(
                    text = tempDisplay,
                    style = if (tightHeight) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.height(if (tightHeight) 1.dp else 3.dp))

            Text(
                text = snapshot.conditionText,
                style = MaterialTheme.typography.labelMedium,
                color = palette.textPrimary,
                fontWeight = FontWeight.Medium,
                maxLines = if (tightHeight) 1 else 2,
                overflow = TextOverflow.Ellipsis
            )

            val feelsLikeLine = remember(snapshot, options.showFeelsLike, tightHeight) {
                if (options.showFeelsLike) {
                    snapshot.feelsLikeDegrees?.let {
                        if (tightHeight) "Feels ${it.roundToInt()}°" else "Feels like ${it.roundToInt()}°"
                    }.orEmpty()
                } else {
                    ""
                }
            }

            val highLowLine = remember(snapshot, options.showHighLow) {
                if (options.showHighLow && snapshot.maxTempDegrees != null && snapshot.minTempDegrees != null) {
                    "H:${snapshot.maxTempDegrees.roundToInt()}° L:${snapshot.minTempDegrees.roundToInt()}°"
                } else {
                    ""
                }
            }

            val metricLines = remember(snapshot, options) {
                buildList {
                    if (options.showHumidity) {
                        snapshot.humidityPercent?.let { add("Humidity $it%") }
                    }
                    if (options.showPrecipitation) {
                        snapshot.rainProbabilityPercent?.let { add("Precipitation $it%") }
                    }
                    if (options.showWind) {
                        snapshot.windSpeedText?.let { add("Wind $it") }
                    }
                    if (options.showSunrise) {
                        snapshot.sunriseTimeText?.let { add("Sunrise $it") }
                    }
                    if (options.showSunset) {
                        snapshot.sunsetTimeText?.let { add("Sunset $it") }
                    }
                }
            }

            if (tightHeight) {
                val combinedPrimary = listOf(feelsLikeLine, highLowLine)
                    .filter { it.isNotEmpty() }
                    .joinToString(" • ")
                if (combinedPrimary.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = combinedPrimary,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (metricLines.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = metricLines.joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                if (feelsLikeLine.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = feelsLikeLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (highLowLine.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = highLowLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                metricLines.forEach { line ->
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = line,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    } else {
        // Full-width horizontal layout when Calendar is hidden or stacked
        val detailsLine = remember(snapshot, options) {
            buildList {
                if (options.showFeelsLike) {
                    snapshot.feelsLikeDegrees?.let { add("Feels like ${it.roundToInt()}°") }
                }
                if (options.showHighLow && snapshot.maxTempDegrees != null && snapshot.minTempDegrees != null) {
                    add("H:${snapshot.maxTempDegrees.roundToInt()}° L:${snapshot.minTempDegrees.roundToInt()}°")
                }
                if (options.showHumidity) {
                    snapshot.humidityPercent?.let { add("Humidity $it%") }
                }
                if (options.showPrecipitation) {
                    snapshot.rainProbabilityPercent?.let { add("Precipitation $it%") }
                }
                if (options.showWind) {
                    snapshot.windSpeedText?.let { add("Wind $it") }
                }
                if (options.showSunrise) {
                    snapshot.sunriseTimeText?.let { add("Sunrise $it") }
                }
                if (options.showSunset) {
                    snapshot.sunsetTimeText?.let { add("Sunset $it") }
                }
            }.joinToString(" • ")
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (snapshot.iconBitmap != null) {
                Image(
                    bitmap = snapshot.iconBitmap,
                    contentDescription = snapshot.conditionText,
                    modifier = Modifier.size(32.dp)
                )
            } else {
                Icon(
                    painter = painterResource(R.drawable.ic_weather),
                    contentDescription = snapshot.conditionText,
                    tint = palette.tertiary,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = tempDisplay,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = snapshot.conditionText,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (snapshot.locationName.isNotBlank()) {
                        Text(
                            text = " • ${snapshot.locationName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (detailsLine.isNotEmpty()) {
                    Text(
                        text = detailsLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onRefresh,
                modifier = Modifier.size(26.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_refresh),
                    contentDescription = "Refresh weather",
                    tint = if (isRefreshing) palette.primary else palette.textMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
            IconButton(
                onClick = onConfigure,
                modifier = Modifier.size(24.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_settings),
                    contentDescription = "Weather settings",
                    tint = palette.textHint,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CalendarSidePane(
    hasCalendarPermission: Boolean,
    events: List<UpcomingCalendarEvent>,
    compact: Boolean,
    tightHeight: Boolean = false,
    onRequestPermission: () -> Unit,
    onOpenEvent: (UpcomingCalendarEvent) -> Unit,
    onOpenCalendarApp: () -> Unit,
    cardCornerRadius: Dp = 14.dp,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val isLauncherStarted = LocalIsLauncherStarted.current
    val rippleShape = RoundedCornerShape((cardCornerRadius * 0.45f).coerceIn(0.dp, 6.dp))
    var todayDate by remember { mutableStateOf(LocalDate.now()) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(isLauncherStarted, todayDate) {
        val currentDay = LocalDate.now()
        if (currentDay != todayDate) {
            todayDate = currentDay
            nowMillis = System.currentTimeMillis()
        }
        if (!isLauncherStarted) return@LaunchedEffect
        val now = LocalDateTime.now()
        val nextMidnight = currentDay.plusDays(1).atStartOfDay()
        val millisUntilMidnight = Duration.between(now, nextMidnight).toMillis().coerceAtLeast(1_000L)
        delay(millisUntilMidnight + 500L)
        todayDate = LocalDate.now()
        nowMillis = System.currentTimeMillis()
    }
    LaunchedEffect(isLauncherStarted, events.isNotEmpty()) {
        nowMillis = System.currentTimeMillis()
        val currentDay = LocalDate.now()
        if (currentDay != todayDate) todayDate = currentDay
        if (!isLauncherStarted || events.isEmpty()) return@LaunchedEffect
        while (true) {
            val msToNextMinute = (60_000L - (nowMillis % 60_000L)).coerceIn(1_000L, 60_000L)
            delay(msToNextMinute + 250L)
            nowMillis = System.currentTimeMillis()
            val tickDay = LocalDate.now()
            if (tickDay != todayDate) todayDate = tickDay
        }
    }
    val todayDateLabel = remember(todayDate) {
        CalendarRepository.formatDayMonthDay(todayDate)
    }
    val minuteBucket = nowMillis / 60_000L
    val activeEvents = remember(events, minuteBucket) {
        events.filter { it.allDay || it.endMillis > nowMillis }
    }

    Column(
        modifier = modifier.padding(vertical = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(rippleShape)
                .combinedClickable(
                    onClick = {
                        if (hasCalendarPermission) onOpenCalendarApp() else onRequestPermission()
                    },
                    onLongClick = onLongPress
                )
                .padding(horizontal = 2.dp, vertical = 1.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_calendar),
                contentDescription = null,
                tint = palette.secondary,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = todayDateLabel,
                style = MaterialTheme.typography.labelMedium,
                color = palette.textPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(if (tightHeight) 3.dp else 5.dp))

        when {
            !hasCalendarPermission -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(rippleShape)
                        .clickable(onClick = onRequestPermission)
                        .padding(horizontal = 2.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "Grant Calendar access for upcoming events",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.pillBackground)
                            .clickable(onClick = onRequestPermission)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Enable",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            activeEvents.isEmpty() -> {
                Text(
                    text = "No upcoming events",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    modifier = Modifier
                        .clip(rippleShape)
                        .clickable(onClick = onOpenCalendarApp)
                        .padding(horizontal = 3.dp, vertical = 3.dp)
                )
            }

            else -> {
                val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
                Column(verticalArrangement = Arrangement.spacedBy(if (tightHeight) 2.dp else 3.dp)) {
                    activeEvents.forEach { event ->
                        key("${event.eventId}_${event.beginMillis}") {
                            val scheduleText = remember(event, compact, is24Hour, todayDate, minuteBucket) {
                                if (compact) {
                                    CalendarRepository.formatCompactEventSchedule(
                                        event = event,
                                        is24Hour = is24Hour,
                                        nowMillis = nowMillis
                                    )
                                } else {
                                    CalendarRepository.formatEventSchedule(
                                        event = event,
                                        is24Hour = is24Hour,
                                        nowMillis = nowMillis
                                    )
                                }
                            }
                            val barColor = if (event.displayColor != 0) {
                                Color(event.displayColor or (0xFF shl 24))
                            } else {
                                palette.primary
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape((cardCornerRadius * 0.55f).coerceIn(0.dp, 12.dp)))
                                    .clickable { onOpenEvent(event) }
                                    .padding(
                                        horizontal = if (compact) 6.dp else 8.dp,
                                        vertical = if (tightHeight) 2.dp else if (compact) 4.dp else 5.dp
                                    ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(13.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(barColor)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = event.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = scheduleText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
