package com.anu.launcher.feature.weather
import com.anu.launcher.shell.LauncherCommand
import com.anu.launcher.shell.LocalLauncherDispatch
import com.anu.launcher.core.ui.CompactIconButton
import com.anu.launcher.core.ui.LocalIsCurrentHomePage
import com.anu.launcher.core.ui.LocalIsHomeContentVisible
import com.anu.launcher.core.ui.LocalSystemTimeChangeTick
import com.anu.launcher.core.ui.guardHomeGesturesForScrollableWidget

import com.anu.launcher.ui.theme.PillShape
import kotlin.math.roundToInt

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.runtime.Immutable
import com.anu.launcher.ui.theme.LocalIs24HourFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import com.anu.launcher.model.WeatherIconStyle
import com.anu.launcher.ui.theme.LocalLauncherPalette
import com.anu.launcher.ui.theme.frostedGlassSurface
import com.anu.launcher.ui.theme.wallpaperBlurBackdrop
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize

@Immutable
data class WeatherDisplayOptions(
    val showFeelsLike: Boolean = true,
    val showHighLow: Boolean = true,
    val showHumidity: Boolean = false,
    val showPrecipitation: Boolean = false,
    val showWind: Boolean = false,
    val showSunrise: Boolean = false,
    val showSunset: Boolean = false,
    val iconStyle: WeatherIconStyle = WeatherIconStyle.COLOR_VECTOR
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
    showBorder: Boolean = true,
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

    val cardDensity = LocalDensity.current
    val cardScreenCfg = LocalConfiguration.current
    var cardSizePx by remember { mutableStateOf(IntSize.Zero) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (fillHeight) Modifier.fillMaxHeight() else Modifier)
            .onSizeChanged { if (it != cardSizePx) cardSizePx = it }
            .wallpaperBlurBackdrop(shape = combinedShape)
            .frostedGlassSurface(
                palette = palette,
                shape = combinedShape,
                surfaceColor = palette.cardSurfaceSubtle,
                borderWidth = if (showBorder) 0.75.dp else 0.dp,
                elevatedSheen = false
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        val cardWidthDp = if (cardSizePx.width > 0) with(cardDensity) { cardSizePx.width.toDp() } else cardScreenCfg.screenWidthDp.dp
        val cardHeightDp = if (cardSizePx.height > 0) with(cardDensity) { cardSizePx.height.toDp() } else 160.dp
        val tightHeight = fillHeight && cardHeightDp < 138.dp
        val cardVertPad = if (tightHeight) 4.dp else 6.dp
        val sideBySide = showWeather && showCalendar && cardWidthDp >= 220.dp

        when {
            sideBySide -> {
                val dividerColor = palette.divider
                val weatherScrollState = rememberScrollState()
                val calendarScrollState = rememberScrollState()
                val weatherScrollMod = if (fillHeight) {
                    Modifier
                        .guardHomeGesturesForScrollableWidget(
                            canScrollBackward = { weatherScrollState.canScrollBackward },
                            canScrollForward = { weatherScrollState.canScrollForward }
                        )
                        .verticalScroll(weatherScrollState)
                } else {
                    Modifier
                }
                val calendarScrollMod = if (fillHeight) {
                    Modifier
                        .guardHomeGesturesForScrollableWidget(
                            canScrollBackward = { calendarScrollState.canScrollBackward },
                            canScrollForward = { calendarScrollState.canScrollForward }
                        )
                        .verticalScroll(calendarScrollState)
                } else {
                    Modifier
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (fillHeight) Modifier.fillMaxHeight() else Modifier)
                        .padding(horizontal = 8.dp, vertical = cardVertPad)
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
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left side (50%): Weather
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
                val stackedScrollState = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = cardVertPad)
                        .then(
                            if (fillHeight) {
                                Modifier
                                    .guardHomeGesturesForScrollableWidget(
                                        canScrollBackward = { stackedScrollState.canScrollBackward },
                                        canScrollForward = { stackedScrollState.canScrollForward }
                                    )
                                    .verticalScroll(stackedScrollState)
                            } else {
                                Modifier
                            }
                        ),
                    verticalArrangement = Arrangement.spacedBy(if (tightHeight) 4.dp else 8.dp)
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
                    tightHeight = tightHeight,
                    cardCornerRadius = cardCornerRadius,
                    onRefresh = onRefreshWeather,
                    onConfigure = onConfigureWeather,
                    onRequestLocation = onRequestLocationPermission,
                    onOpenDetails = onOpenWeatherDetails,
                    onLongPress = onLongPress,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = cardVertPad)
                        .then(
                            if (fillHeight) {
                                val soloWeatherScroll = rememberScrollState()
                                Modifier
                                    .guardHomeGesturesForScrollableWidget(
                                        canScrollBackward = { soloWeatherScroll.canScrollBackward },
                                        canScrollForward = { soloWeatherScroll.canScrollForward }
                                    )
                                    .verticalScroll(soloWeatherScroll)
                            } else {
                                Modifier
                            }
                        )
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
                        .padding(horizontal = 8.dp, vertical = cardVertPad)
                        .then(
                            if (fillHeight) {
                                val soloCalendarScroll = rememberScrollState()
                                Modifier
                                    .guardHomeGesturesForScrollableWidget(
                                        canScrollBackward = { soloCalendarScroll.canScrollBackward },
                                        canScrollForward = { soloCalendarScroll.canScrollForward }
                                    )
                                    .verticalScroll(soloCalendarScroll)
                            } else {
                                Modifier
                            }
                        )
                )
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
    val rippleShape = remember(cardCornerRadius) {
        RoundedCornerShape((cardCornerRadius * 0.45f).coerceIn(0.dp, 6.dp))
    }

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
            .padding(horizontal = 4.dp, vertical = if (tightHeight) 0.dp else 2.dp)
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
                            .clip(PillShape)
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
                                .clip(PillShape)
                                .background(palette.pillBackground)
                                .clickable(onClick = onRequestLocation)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text("Allow", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                        }
                        Box(
                            modifier = Modifier
                                .clip(PillShape)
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            CompactWeatherActionButton(
                                iconRes = R.drawable.ic_refresh,
                                contentDescription = "Retry weather",
                                tint = palette.primary,
                                buttonSize = if (tightHeight) 20.dp else 22.dp,
                                iconSize = 14.dp,
                                onClick = onRefresh
                            )
                            CompactWeatherActionButton(
                                iconRes = R.drawable.ic_settings,
                                contentDescription = "Weather settings",
                                tint = palette.textMuted,
                                buttonSize = if (tightHeight) 20.dp else 22.dp,
                                iconSize = 14.dp,
                                onClick = onConfigure
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = weatherState.message,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.danger,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactWeatherActionButton(
    iconRes: Int,
    contentDescription: String,
    tint: Color,
    buttonSize: Dp,
    iconSize: Dp,
    onClick: () -> Unit
) {
    CompactIconButton(
        onClick = onClick,
        modifier = Modifier.size(buttonSize)
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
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
        val actionBtnSize = if (tightHeight) 20.dp else 22.dp
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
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
                CompactWeatherActionButton(
                    iconRes = R.drawable.ic_refresh,
                    contentDescription = "Refresh weather",
                    tint = if (isRefreshing) palette.primary else palette.textMuted,
                    buttonSize = actionBtnSize,
                    iconSize = 13.dp,
                    onClick = onRefresh
                )
                CompactWeatherActionButton(
                    iconRes = R.drawable.ic_settings,
                    contentDescription = "Weather settings",
                    tint = palette.textHint,
                    buttonSize = actionBtnSize,
                    iconSize = 13.dp,
                    onClick = onConfigure
                )
            }

            Spacer(modifier = Modifier.height(if (tightHeight) 2.dp else 4.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                WeatherConditionIcon(
                    snapshot = snapshot,
                    iconStyle = options.iconStyle,
                    size = if (tightHeight) 26.dp else 30.dp
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = tempDisplay,
                    style = MaterialTheme.typography.headlineSmall,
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
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            val feelsLikeLine = remember(snapshot, options.showFeelsLike) {
                if (options.showFeelsLike) {
                    snapshot.feelsLikeDegrees?.let { "Feels like ${it.roundToInt()}°" }.orEmpty()
                } else {
                    ""
                }
            }

            val highLowLine = remember(snapshot, options.showHighLow) {
                val maxT = snapshot.maxTempDegrees
                val minT = snapshot.minTempDegrees
                if (options.showHighLow && maxT != null && minT != null) {
                    "H:${maxT.roundToInt()}° L:${minT.roundToInt()}°"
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

            if (feelsLikeLine.isNotEmpty()) {
                Spacer(modifier = Modifier.height(if (tightHeight) 1.dp else 3.dp))
                Text(
                    text = feelsLikeLine,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (highLowLine.isNotEmpty()) {
                Spacer(modifier = Modifier.height(if (tightHeight) 1.dp else 2.dp))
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
    } else {
        // Full-width horizontal layout when Calendar is hidden or stacked
        val detailsLine = remember(snapshot, options) {
            buildList {
                if (options.showFeelsLike) {
                    snapshot.feelsLikeDegrees?.let { add("Feels like ${it.roundToInt()}°") }
                }
                val maxT = snapshot.maxTempDegrees
                val minT = snapshot.minTempDegrees
                if (options.showHighLow && maxT != null && minT != null) {
                    add("H:${maxT.roundToInt()}° L:${minT.roundToInt()}°")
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
            WeatherConditionIcon(
                snapshot = snapshot,
                iconStyle = options.iconStyle,
                size = 32.dp
            )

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
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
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

            CompactIconButton(
                onClick = onRefresh,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_refresh),
                    contentDescription = "Refresh weather",
                    tint = if (isRefreshing) palette.primary else palette.textMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
            CompactIconButton(
                onClick = onConfigure,
                modifier = Modifier.size(28.dp)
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
    val isPageVisible = LocalIsHomeContentVisible.current && LocalIsCurrentHomePage.current
    val systemTimeChangeTick = LocalSystemTimeChangeTick.current
    val rippleShape = remember(cardCornerRadius) {
        RoundedCornerShape((cardCornerRadius * 0.45f).coerceIn(0.dp, 6.dp))
    }
    val eventRowShape = remember(cardCornerRadius) {
        RoundedCornerShape((cardCornerRadius * 0.55f).coerceIn(0.dp, 12.dp))
    }
    var todayDate by remember { mutableStateOf(LocalDate.now()) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(isPageVisible, systemTimeChangeTick) {
        todayDate = LocalDate.now()
        nowMillis = System.currentTimeMillis()
    }
    LaunchedEffect(isPageVisible, events, systemTimeChangeTick) {
        nowMillis = System.currentTimeMillis()
        val currentDay = LocalDate.now()
        if (currentDay != todayDate) todayDate = currentDay
        if (!isPageVisible) return@LaunchedEffect
        while (true) {
            val now = System.currentTimeMillis()
            val nextMidnightMs = LocalDate.now()
                .plusDays(1)
                .atStartOfDay(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
            val nextTimedBoundaryMs = events
                .asSequence()
                .filterNot { it.allDay }
                .flatMap { sequenceOf(it.beginMillis, it.endMillis) }
                .filter { it > now }
                .minOrNull()
            val nextBoundaryMs = if (nextTimedBoundaryMs != null) {
                minOf(nextTimedBoundaryMs, nextMidnightMs)
            } else {
                nextMidnightMs
            }
            val waitMs = (nextBoundaryMs - now).coerceAtLeast(1_000L)
            delay(waitMs + 250L)
            nowMillis = System.currentTimeMillis()
            val tickDay = LocalDate.now()
            if (tickDay != todayDate) todayDate = tickDay
        }
    }
    val todayDateLabel = remember(todayDate) {
        CalendarRepository.formatDayMonthDay(todayDate)
    }
    val minuteBucket = nowMillis / 60_000L
    val activeEvents = remember(events, minuteBucket, todayDate) {
        events.filter { ev ->
            if (ev.allDay) {
                if (ev.endMillis <= ev.beginMillis) {
                    !Instant.ofEpochMilli(ev.beginMillis).atZone(ZoneOffset.UTC).toLocalDate().isBefore(todayDate)
                } else {
                    Instant.ofEpochMilli(ev.endMillis).atZone(ZoneOffset.UTC).toLocalDate().isAfter(todayDate)
                }
            } else {
                ev.endMillis > nowMillis
            }
        }
    }

    Column(
        modifier = modifier.padding(vertical = if (tightHeight) 0.dp else 2.dp)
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

        Spacer(modifier = Modifier.height(2.dp))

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
                            .clip(PillShape)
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
                val is24Hour = LocalIs24HourFormat.current
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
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
                                    .clip(eventRowShape)
                                    .clickable { onOpenEvent(event) }
                                    .padding(
                                        horizontal = if (compact) 5.dp else 7.dp,
                                        vertical = if (compact) 1.5.dp else 2.dp
                                    ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(13.dp)
                                        .clip(PillShape)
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
