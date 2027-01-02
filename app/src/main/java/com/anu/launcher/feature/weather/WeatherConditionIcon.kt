package com.anu.launcher.feature.weather

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.anu.launcher.core.ui.LocalIsCurrentHomePage
import com.anu.launcher.core.ui.LocalIsHomeContentVisible
import com.anu.launcher.core.ui.LocalSystemTimeChangeTick
import kotlinx.coroutines.delay
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.anu.launcher.R
import com.anu.launcher.data.WeatherSnapshot
import com.anu.launcher.model.WeatherIconStyle
import com.anu.launcher.ui.theme.ColorMath
import com.anu.launcher.ui.theme.LauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherPalette
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

private enum class WeatherIconKind {
    CLEAR_DAY, CLEAR_NIGHT, PARTLY_CLOUDY_DAY, PARTLY_CLOUDY_NIGHT,
    CLOUDY, DRIZZLE, RAIN, HEAVY_RAIN, THUNDERSTORM, SNOW, SLEET_ICE, FOG, WIND
}

@Immutable
private data class WeatherVectorColors(
    val sun: Color,
    val moon: Color,
    val star: Color,
    val cloud: Color,
    val stormCloud: Color,
    val precip: Color,
    val mist: Color,
    val lightning: Color
)

@Composable
internal fun WeatherConditionIcon(
    snapshot: WeatherSnapshot,
    iconStyle: WeatherIconStyle,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val isVisible = LocalIsHomeContentVisible.current && LocalIsCurrentHomePage.current
    val clockTick = LocalSystemTimeChangeTick.current
    var nowMs by remember(snapshot.fetchedAtMillis, clockTick) {
        mutableLongStateOf(System.currentTimeMillis())
    }
    LaunchedEffect(isVisible, snapshot.sunriseEpochMillis, snapshot.sunsetEpochMillis, clockTick) {
        if (!isVisible) return@LaunchedEffect
        nowMs = System.currentTimeMillis()
        val nextSunMs = listOfNotNull(snapshot.sunriseEpochMillis, snapshot.sunsetEpochMillis)
            .filter { it > nowMs }
            .minOrNull()
            ?: return@LaunchedEffect
        val waitMs = (nextSunMs - nowMs + 1_000L).coerceAtLeast(1_000L)
        delay(waitMs)
        nowMs = System.currentTimeMillis()
    }
    val isNight = remember(
        snapshot.isDaytime,
        snapshot.sunriseEpochMillis,
        snapshot.sunsetEpochMillis,
        snapshot.fetchedAtMillis,
        nowMs
    ) { resolveIsWeatherNight(snapshot, nowMs) }
    WeatherConditionIcon(
        conditionType = snapshot.conditionType,
        conditionText = snapshot.conditionText,
        isNight = isNight,
        iconStyle = iconStyle,
        size = size,
        modifier = modifier
    )
}

@Composable
internal fun WeatherConditionIcon(
    conditionType: String?,
    conditionText: String,
    isNight: Boolean,
    iconStyle: WeatherIconStyle,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val effectiveSurface = remember(palette.cardSurfaceSubtle, palette.dialogSurface) {
        ColorMath.compositeOver(palette.cardSurfaceSubtle, palette.dialogSurface.copy(alpha = 1f))
    }
    val isLightSurface = remember(effectiveSurface, palette.cardSurfaceSubtle.alpha, palette.isDark) {
        if (palette.cardSurfaceSubtle.alpha > 0.08f) ColorMath.wcagLuminance(effectiveSurface) >= 0.42f
        else !palette.isDark
    }
    val kind = remember(conditionType, conditionText, isNight) {
        resolveWeatherIconKind(conditionType, conditionText, isNight)
    }
    val colors = remember(
        iconStyle, isLightSurface, effectiveSurface,
        palette.primary, palette.tertiary, palette.textPrimary, palette.textSecondary
    ) {
        when (iconStyle) {
            WeatherIconStyle.COLOR_VECTOR -> resolveClassicColors(effectiveSurface, isLightSurface)
            WeatherIconStyle.THEMED_VECTOR -> resolveThemedColors(palette, effectiveSurface, isLightSurface)
        }
    }
    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = conditionText }
    ) {
        @Composable
        fun Layer(resId: Int, tint: Color) {
            Icon(
                painter = painterResource(resId),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.fillMaxSize()
            )
        }
        when (kind) {
            WeatherIconKind.CLEAR_DAY -> Layer(R.drawable.ic_weather_sun, colors.sun)
            WeatherIconKind.CLEAR_NIGHT -> {
                Layer(R.drawable.ic_weather_moon, colors.moon)
                Layer(R.drawable.ic_weather_stars, colors.star)
            }
            WeatherIconKind.PARTLY_CLOUDY_DAY -> {
                Layer(R.drawable.ic_weather_sun_small, colors.sun)
                Layer(R.drawable.ic_weather_cloud, colors.cloud)
            }
            WeatherIconKind.PARTLY_CLOUDY_NIGHT -> {
                Layer(R.drawable.ic_weather_moon_small, colors.moon)
                Layer(R.drawable.ic_weather_cloud, colors.cloud)
            }
            WeatherIconKind.CLOUDY -> Layer(R.drawable.ic_weather_cloud, colors.cloud)
            WeatherIconKind.DRIZZLE -> {
                Layer(R.drawable.ic_weather_cloud_high, colors.cloud)
                Layer(R.drawable.ic_weather_drizzle, colors.precip)
            }
            WeatherIconKind.RAIN -> {
                Layer(R.drawable.ic_weather_cloud_high, colors.cloud)
                Layer(R.drawable.ic_weather_rain, colors.precip)
            }
            WeatherIconKind.HEAVY_RAIN -> {
                Layer(R.drawable.ic_weather_cloud_high, colors.stormCloud)
                Layer(R.drawable.ic_weather_heavy_rain, colors.precip)
            }
            WeatherIconKind.THUNDERSTORM -> {
                Layer(R.drawable.ic_weather_cloud_high, colors.stormCloud)
                Layer(R.drawable.ic_weather_bolt, colors.lightning)
            }
            WeatherIconKind.SNOW -> {
                Layer(R.drawable.ic_weather_cloud_high, colors.cloud)
                Layer(R.drawable.ic_weather_snow, colors.precip)
            }
            WeatherIconKind.SLEET_ICE -> {
                Layer(R.drawable.ic_weather_cloud_high, colors.cloud)
                Layer(R.drawable.ic_weather_sleet_ice, colors.precip)
            }
            WeatherIconKind.FOG -> {
                Layer(R.drawable.ic_weather_cloud_high, colors.cloud)
                Layer(R.drawable.ic_weather_fog, colors.mist)
            }
            WeatherIconKind.WIND -> Layer(R.drawable.ic_weather_wind, colors.mist)
        }
    }
}

private fun ensureWeatherTone(fg: Color, bg: Color, lightBg: Boolean, minRatio: Float = 3.2f): Color =
    ColorMath.ensureContrast(fg, bg, minRatio = minRatio, preferLighter = !lightBg)

private fun resolveClassicColors(bg: Color, lightBg: Boolean): WeatherVectorColors {
    val sun = ensureWeatherTone(if (lightBg) Color(0xFFD97706) else Color(0xFFFBBF24), bg, lightBg, if (lightBg) 3.2f else 5.0f)
    val moon = ensureWeatherTone(if (lightBg) Color(0xFF4F46E5) else Color(0xFFFDE68A), bg, lightBg, if (lightBg) 3.5f else 5.0f)
    val cloud = ensureWeatherTone(if (lightBg) Color(0xFF64748B) else Color(0xFFE2E8F0), bg, lightBg, 3.0f)
    val storm = ensureWeatherTone(if (lightBg) Color(0xFF475569) else Color(0xFF94A3B8), bg, lightBg, 3.2f)
    val precip = ensureWeatherTone(if (lightBg) Color(0xFF0284C7) else Color(0xFF38BDF8), bg, lightBg, 3.2f)
    val mist = ensureWeatherTone(if (lightBg) Color(0xFF475569) else Color(0xFFCBD5E1), bg, lightBg, 3.0f)
    val bolt = ensureWeatherTone(if (lightBg) Color(0xFFB45309) else Color(0xFFFACC15), bg, lightBg, 3.5f)
    return WeatherVectorColors(sun, moon, sun.copy(alpha = 0.9f), cloud, storm, precip, mist, bolt)
}

private fun resolveThemedColors(palette: LauncherPalette, bg: Color, lightBg: Boolean): WeatherVectorColors {
    val accent = ensureWeatherTone(palette.primary, bg, lightBg, 3.2f)
    val secondaryAccent = ensureWeatherTone(palette.tertiary, bg, lightBg, 3.2f)
    val base = ensureWeatherTone(palette.textPrimary, bg, lightBg, 3.4f)
    val muted = ensureWeatherTone(palette.textSecondary, bg, lightBg, 3.0f)
    return WeatherVectorColors(
        sun = accent,
        moon = accent,
        star = secondaryAccent,
        cloud = base,
        stormCloud = muted,
        precip = accent,
        mist = muted,
        lightning = secondaryAccent
    )
}

private fun resolveIsWeatherNight(snapshot: WeatherSnapshot, nowMillis: Long = System.currentTimeMillis()): Boolean {
    val rise = snapshot.sunriseEpochMillis
    val set = snapshot.sunsetEpochMillis
    if (rise != null && set != null && rise < set) {
        val fetched = snapshot.fetchedAtMillis
        // If current time has crossed today's sunrise or sunset since the last fetch, flip locally.
        if (fetched > 0L && nowMillis > fetched) {
            val crossedRise = fetched < rise && nowMillis >= rise
            val crossedSet = fetched < set && nowMillis >= set
            if (crossedRise || crossedSet) {
                return nowMillis < rise || nowMillis >= set
            }
        }
        snapshot.isDaytime?.let { return !it }
        return nowMillis < rise || nowMillis >= set
    }
    snapshot.isDaytime?.let { return !it }
    val referenceMs = nowMillis.takeIf { it > 0L } ?: snapshot.fetchedAtMillis
    val hour = runCatching {
        Instant.ofEpochMilli(referenceMs).atZone(ZoneId.systemDefault()).hour
    }.getOrDefault(12)
    return hour !in 6..18
}

private fun resolveWeatherIconKind(
    conditionType: String?,
    conditionText: String,
    isNight: Boolean
): WeatherIconKind {
    val type = conditionType?.trim()?.uppercase(Locale.ROOT).orEmpty()
    val text = conditionText.trim().lowercase(Locale.ROOT)
    val combined = if (type.isNotEmpty()) "$type $text" else text
    return when {
        "THUNDER" in type || "thunder" in text || "lightning" in text -> WeatherIconKind.THUNDERSTORM
        "SLEET" in type || "ICE" in type || "FREEZING" in type || "HAIL" in type ||
            "sleet" in text || "freezing" in text || "hail" in text || "ice" in text -> WeatherIconKind.SLEET_ICE
        "SNOW" in type || "snow" in text || "blizzard" in text || "flurr" in text -> WeatherIconKind.SNOW
        "DRIZZLE" in type || "LIGHT_RAIN" in type || "drizzle" in text || "light rain" in text -> WeatherIconKind.DRIZZLE
        "HEAVY_RAIN" in type || "DOWNPOUR" in type || "heavy rain" in text || "downpour" in text || "heavy shower" in text -> WeatherIconKind.HEAVY_RAIN
        "RAIN" in type || "SHOWER" in type || "rain" in text || "shower" in text -> WeatherIconKind.RAIN
        "FOG" in type || "MIST" in type || "HAZE" in type || "SMOKE" in type || "DUST" in type ||
            "fog" in text || "mist" in text || "haze" in text || "smoke" in text || "dust" in text -> WeatherIconKind.FOG
        "WIND" in type || "wind" in text || "breez" in text || "gale" in text -> WeatherIconKind.WIND
        type == "PARTLY_CLOUDY" || type == "MOSTLY_CLOUDY" || type == "MOSTLY_CLEAR" ||
            "partly" in text || "mostly cloudy" in text || "mostly clear" in text ||
            "mostly sunny" in text || "few cloud" in text || "scattered cloud" in text || "broken cloud" in text ->
            if (isNight) WeatherIconKind.PARTLY_CLOUDY_NIGHT else WeatherIconKind.PARTLY_CLOUDY_DAY
        "CLOUD" in type || "cloud" in text || "overcast" in text -> WeatherIconKind.CLOUDY
        type == "CLEAR" || "clear" in text || "sunny" in text || "fair" in text ->
            if (isNight) WeatherIconKind.CLEAR_NIGHT else WeatherIconKind.CLEAR_DAY
        "storm" in combined -> WeatherIconKind.THUNDERSTORM
        else -> if (isNight) WeatherIconKind.CLEAR_NIGHT else WeatherIconKind.CLEAR_DAY
    }
}
