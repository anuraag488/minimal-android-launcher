package com.anu.launcher.feature.weather
import com.anu.launcher.core.ui.AppIconImage
import com.anu.launcher.core.ui.LauncherBottomSheetDialog
import com.anu.launcher.core.ui.SettingToggleRow
import com.anu.launcher.core.ui.SettingsFilterChip
import com.anu.launcher.core.ui.SettingsSegmentedOptionRow
import com.anu.launcher.core.ui.launcherOutlinedTextFieldColors
import com.anu.launcher.ui.theme.PillShape
import com.anu.launcher.core.runQuietly

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AppSearchMatcher
import com.anu.launcher.model.WeatherConfig
import com.anu.launcher.model.WeatherIconStyle
import com.anu.launcher.model.WeatherProviderOption
import com.anu.launcher.model.WeatherTapAction
import com.anu.launcher.ui.theme.LocalLauncherIconShape
import com.anu.launcher.ui.theme.LocalLauncherPalette

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WeatherConfigDialog(
    currentProvider: WeatherProviderOption = WeatherProviderOption.GOOGLE,
    currentApiKey: String,
    currentOpenWeatherApiKey: String = "",
    currentManualLocation: String,
    currentUseFahrenheit: Boolean,
    currentUpdateIntervalMinutes: Int,
    currentShowFeelsLike: Boolean = true,
    currentShowHighLow: Boolean = true,
    currentShowHumidity: Boolean = false,
    currentShowPrecipitation: Boolean = false,
    currentShowWind: Boolean = false,
    currentShowSunrise: Boolean = false,
    currentShowSunset: Boolean = false,
    currentIconStyle: WeatherIconStyle = WeatherIconStyle.COLOR_VECTOR,
    currentTapAction: WeatherTapAction = WeatherTapAction.FORECAST_SHEET,
    currentTapAppKey: String = "",
    allApps: List<AppInfo> = emptyList(),
    hasLocationPermission: Boolean,
    onDismiss: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onSave: (
        provider: WeatherProviderOption,
        apiKey: String,
        openWeatherApiKey: String,
        manualLocation: String,
        useFahrenheit: Boolean,
        updateIntervalMinutes: Int,
        showFeelsLike: Boolean,
        showHighLow: Boolean,
        showHumidity: Boolean,
        showPrecipitation: Boolean,
        showWind: Boolean,
        showSunrise: Boolean,
        showSunset: Boolean,
        iconStyle: WeatherIconStyle,
        tapAction: WeatherTapAction,
        tapAppKey: String
    ) -> Unit
) {
    var provider by remember(currentProvider) { mutableStateOf(currentProvider) }
    var googleApiKey by remember(currentApiKey) { mutableStateOf(currentApiKey) }
    var openWeatherApiKey by remember(currentOpenWeatherApiKey) { mutableStateOf(currentOpenWeatherApiKey) }
    var manualLocation by remember(currentManualLocation) { mutableStateOf(currentManualLocation) }
    var useFahrenheit by remember(currentUseFahrenheit) { mutableStateOf(currentUseFahrenheit) }
    var updateIntervalMinutes by remember(currentUpdateIntervalMinutes) { mutableIntStateOf(currentUpdateIntervalMinutes) }
    var showFeelsLike by remember(currentShowFeelsLike) { mutableStateOf(currentShowFeelsLike) }
    var showHighLow by remember(currentShowHighLow) { mutableStateOf(currentShowHighLow) }
    var showHumidity by remember(currentShowHumidity) { mutableStateOf(currentShowHumidity) }
    var showPrecipitation by remember(currentShowPrecipitation) { mutableStateOf(currentShowPrecipitation) }
    var showWind by remember(currentShowWind) { mutableStateOf(currentShowWind) }
    var showSunrise by remember(currentShowSunrise) { mutableStateOf(currentShowSunrise) }
    var showSunset by remember(currentShowSunset) { mutableStateOf(currentShowSunset) }
    var iconStyle by remember(currentIconStyle) { mutableStateOf(currentIconStyle) }
    var tapAction by remember(currentTapAction) { mutableStateOf(currentTapAction) }
    var tapAppKey by remember(currentTapAppKey) { mutableStateOf(currentTapAppKey) }
    var showTapAppPicker by remember { mutableStateOf(false) }
    var tapAppQuery by remember { mutableStateOf("") }
    val palette = LocalLauncherPalette.current
    val iconShape = LocalLauncherIconShape.current
    val cardShape = MaterialTheme.shapes.medium
    val smallShape = MaterialTheme.shapes.small
    val context = LocalContext.current
    val googleApiKeyUrl = "https://console.cloud.google.com/google/maps-hosted/tos"
    val owmApiKeyUrl = "https://openweathermap.org/api/one-call-4"

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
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
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Weather Settings",
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        color = palette.textPrimary
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.cancel),
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Weather provider",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                SettingsSegmentedOptionRow(
                    options = WeatherProviderOption.entries,
                    selected = provider,
                    labelOf = { it.label },
                    onSelect = { provider = it }
                )

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = when (provider) {
                        WeatherProviderOption.GOOGLE ->
                            "Uses Google Maps Platform Weather API. Enable \"Weather API\" on your Google Cloud project and paste your API key below."
                        WeatherProviderOption.OPEN_METEO ->
                            "Uses Open-Meteo (api.open-meteo.com) — completely free with no API key required."
                        WeatherProviderOption.OPEN_WEATHER_MAP ->
                            "Uses OpenWeatherMap One Call API 4.0 (1,000 free calls/day with a One Call subscription). Paste your API key below."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )

                if (provider.requiresApiKey) {
                    val keyLinkUrl = if (provider == WeatherProviderOption.GOOGLE) googleApiKeyUrl else owmApiKeyUrl
                    val keyLinkLabel = if (provider == WeatherProviderOption.GOOGLE) {
                        "Get Google Weather API key"
                    } else {
                        "Get OpenWeather One Call 4.0 key"
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .clip(smallShape)
                            .background(palette.primaryContainer.copy(alpha = 0.65f))
                            .border(0.75.dp, palette.primary.copy(alpha = 0.5f), smallShape)
                            .clickable {
                                runQuietly {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(keyLinkUrl))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_link),
                            contentDescription = null,
                            tint = palette.onPrimaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = keyLinkLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            textDecoration = TextDecoration.Underline,
                            color = palette.onPrimaryContainer
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    if (provider == WeatherProviderOption.GOOGLE) {
                        OutlinedTextField(
                            value = googleApiKey,
                            onValueChange = { googleApiKey = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            colors = launcherOutlinedTextFieldColors(),
                            label = { Text("Google Weather API Key") },
                            placeholder = { Text("AIza...") }
                        )
                    } else {
                        OutlinedTextField(
                            value = openWeatherApiKey,
                            onValueChange = { openWeatherApiKey = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            colors = launcherOutlinedTextFieldColors(),
                            label = { Text("OpenWeatherMap API Key") },
                            placeholder = { Text("32-character API key") }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = manualLocation,
                    onValueChange = { manualLocation = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    colors = launcherOutlinedTextFieldColors(),
                    label = { Text("City or lat,lon (optional)") },
                    placeholder = { Text("Leave blank for device location") }
                )

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (manualLocation.isBlank()) {
                        if (hasLocationPermission) {
                            "Using automatic device location (updates every ${WeatherConfig.formatIntervalLabel(updateIntervalMinutes)})."
                        } else {
                            "Location permission is not granted yet — allow Location or enter a city name."
                        }
                    } else {
                        "Using manual location: $manualLocation"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )

                if (manualLocation.isBlank() && !hasLocationPermission) {
                    Spacer(modifier = Modifier.height(6.dp))
                    TextButton(onClick = onRequestLocationPermission) {
                        Text("Grant Location permission", color = palette.primary)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Update interval",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )
                Text(
                    text = "How often weather refreshes automatically while on Home",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WeatherConfig.PRESET_INTERVALS_MINUTES.forEach { mins ->
                        val selected = updateIntervalMinutes == mins
                        Box(
                            modifier = Modifier
                                .clip(PillShape)
                                .background(if (selected) palette.primaryContainer else palette.cardSurfaceSubtle)
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) palette.primary else palette.borderSubtle,
                                    shape = PillShape
                                )
                                .clickable { updateIntervalMinutes = mins }
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = WeatherConfig.formatIntervalLabel(mins),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) palette.onPrimaryContainer else palette.textSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                SettingToggleRow(
                    title = "Use Fahrenheit (°F)",
                    subtitle = "Switch between Metric (°C) and Imperial (°F) units",
                    checked = useFahrenheit,
                    onCheckedChange = { useFahrenheit = it }
                )

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = palette.divider)
                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Weather icon style",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )
                Text(
                    text = when (iconStyle) {
                        WeatherIconStyle.COLOR_VECTOR -> "Vector: classic full-color local vector icons with automatic Light & Dark contrast"
                        WeatherIconStyle.THEMED_VECTOR -> "Themed: two-tone vector icons tinted directly with your active launcher theme palette"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
                Spacer(modifier = Modifier.height(6.dp))
                SettingsSegmentedOptionRow(
                    options = WeatherIconStyle.entries,
                    selected = iconStyle,
                    labelOf = { it.label },
                    onSelect = { iconStyle = it }
                )

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = palette.divider)
                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Show in Weather card",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )
                Text(
                    text = when (provider) {
                        WeatherProviderOption.GOOGLE ->
                            "Choose which details appear below the current temperature (Sunrise & Sunset use 1 cached daily call)"
                        WeatherProviderOption.OPEN_METEO ->
                            "Choose which details appear below the current temperature (all details included in 1 free call)"
                        WeatherProviderOption.OPEN_WEATHER_MAP ->
                            "Choose which details appear below the current temperature (High/Low & Precipitation use 1 cached daily call)"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SettingsFilterChip(
                        label = "Feels like",
                        iconRes = R.drawable.ic_weather,
                        selected = showFeelsLike,
                        onClick = { showFeelsLike = !showFeelsLike },
                        modifier = Modifier.weight(1f)
                    )
                    SettingsFilterChip(
                        label = "High / Low",
                        iconRes = R.drawable.ic_weather,
                        selected = showHighLow,
                        onClick = { showHighLow = !showHighLow },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SettingsFilterChip(
                        label = "Humidity",
                        iconRes = R.drawable.ic_weather,
                        selected = showHumidity,
                        onClick = { showHumidity = !showHumidity },
                        modifier = Modifier.weight(1f)
                    )
                    SettingsFilterChip(
                        label = "Precipitation",
                        iconRes = R.drawable.ic_weather,
                        selected = showPrecipitation,
                        onClick = { showPrecipitation = !showPrecipitation },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SettingsFilterChip(
                        label = "Sunrise",
                        iconRes = R.drawable.ic_weather,
                        selected = showSunrise,
                        onClick = { showSunrise = !showSunrise },
                        modifier = Modifier.weight(1f)
                    )
                    SettingsFilterChip(
                        label = "Sunset",
                        iconRes = R.drawable.ic_weather,
                        selected = showSunset,
                        onClick = { showSunset = !showSunset },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SettingsFilterChip(
                        label = "Wind",
                        iconRes = R.drawable.ic_weather,
                        selected = showWind,
                        onClick = { showWind = !showWind },
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.weight(1f))
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = palette.divider)
                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "When tapping Weather card",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )
                Text(
                    text = when (tapAction) {
                        WeatherTapAction.FORECAST_SHEET ->
                            "Opens a built-in hourly & 7-day forecast sheet styled with your launcher theme"
                        WeatherTapAction.WEATHER_APP ->
                            "Launches your selected weather app (or auto-detects an installed weather app)"
                        WeatherTapAction.WEB_FORECAST ->
                            "Opens a direct forecast page for your coordinates in your browser"
                        WeatherTapAction.REFRESH ->
                            "Immediately refreshes the current weather conditions"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
                Spacer(modifier = Modifier.height(6.dp))
                SettingsSegmentedOptionRow(
                    options = WeatherTapAction.entries,
                    selected = tapAction,
                    labelOf = { it.label },
                    onSelect = {
                        tapAction = it
                        if (it != WeatherTapAction.WEATHER_APP) showTapAppPicker = false
                    }
                )

                if (tapAction == WeatherTapAction.WEATHER_APP) {
                    Spacer(modifier = Modifier.height(8.dp))
                    val selectedApp = remember(tapAppKey, allApps) {
                        tapAppKey.takeIf { it.isNotBlank() }?.let { k -> allApps.firstOrNull { it.key == k } }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(palette.cardSurfaceSubtle)
                            .border(0.75.dp, palette.borderSubtle, cardShape)
                            .clickable { showTapAppPicker = !showTapAppPicker }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (selectedApp != null) {
                            AppIconImage(
                                app = selectedApp,
                                size = 28.dp,
                                iconShape = iconShape,
                                showNotificationBadge = false
                            )
                        } else {
                            Icon(
                                painter = painterResource(R.drawable.ic_apps),
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedApp?.label ?: "Auto-detect weather app",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (selectedApp != null) "Tap to change app" else "Tap to pick a specific installed app",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted
                            )
                        }
                        if (tapAppKey.isNotBlank()) {
                            TextButton(onClick = { tapAppKey = "" }) {
                                Text("Auto", color = palette.primary)
                            }
                        }
                    }

                    if (showTapAppPicker && allApps.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = tapAppQuery,
                            onValueChange = { tapAppQuery = it },
                            label = { Text("Filter apps") },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            colors = launcherOutlinedTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val sortedApps = remember(allApps) {
                            allApps.sortedWith(
                                compareByDescending<AppInfo> {
                                    it.label.contains("weather", ignoreCase = true) ||
                                        it.packageName.contains("weather", ignoreCase = true)
                                }.thenBy { it.label.lowercase() }
                            )
                        }
                        val filteredApps = remember(sortedApps, tapAppQuery) {
                            val q = tapAppQuery.trim()
                            if (q.isEmpty()) sortedApps.take(12)
                            else sortedApps.filter { AppSearchMatcher.labelOrPackageMatchRank(it.label, it.packageName, q) >= 0 }.take(12)
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(cardShape)
                                .background(palette.cardSurfaceSubtle)
                                .border(0.75.dp, palette.borderSubtle, cardShape)
                                .padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            filteredApps.forEach { app ->
                                key(app.key) {
                                val isSel = app.key == tapAppKey
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(smallShape)
                                        .background(if (isSel) palette.primaryContainer.copy(alpha = 0.55f) else palette.cardSurfaceElevated.copy(alpha = 0.4f))
                                        .clickable {
                                            tapAppKey = app.key
                                            showTapAppPicker = false
                                            tapAppQuery = ""
                                        }
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AppIconImage(
                                        app = app,
                                        size = 24.dp,
                                        iconShape = iconShape,
                                        showNotificationBadge = false
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel), color = palette.textSecondary)
                }
                Spacer(modifier = Modifier.width(6.dp))
                TextButton(
                    onClick = {
                        onSave(
                            provider,
                            googleApiKey.trim(),
                            openWeatherApiKey.trim(),
                            manualLocation.trim(),
                            useFahrenheit,
                            updateIntervalMinutes,
                            showFeelsLike,
                            showHighLow,
                            showHumidity,
                            showPrecipitation,
                            showWind,
                            showSunrise,
                            showSunset,
                            iconStyle,
                            tapAction,
                            tapAppKey.trim()
                        )
                        onDismiss()
                    }
                ) {
                    Text(
                        text = stringResource(R.string.save),
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primary
                    )
                }
            }
        }
    }
}


