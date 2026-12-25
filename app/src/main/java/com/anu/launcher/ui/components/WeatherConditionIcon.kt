package com.anu.launcher.ui.components

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.WeatherSnapshot
import com.anu.launcher.model.WeatherIconStyle
import com.anu.launcher.ui.theme.ColorMath
import com.anu.launcher.ui.theme.LauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherPalette
import java.time.LocalTime
import java.util.Locale

private data class WeatherIconLuminanceStats(
    val avgLuminance: Float,
    val brightPixelRatio: Float
)

private enum class WeatherVectorTintRole {
    SUN_ACCENT,
    PRIMARY_ACCENT,
    NEUTRAL_PRIMARY,
    NEUTRAL_SECONDARY
}

private data class WeatherVectorSpec(
    @DrawableRes val iconRes: Int,
    val tintRole: WeatherVectorTintRole
)

/**
 * Renders the weather condition icon using the selected [WeatherIconStyle]:
 * - [WeatherIconStyle.COLOR_AUTO] (Option 4): uses Google's `_dark.png` on dark cards and `.png`
 *   with automatic luminance-aware contrast halo + gentle highlight deepening on light cards.
 * - [WeatherIconStyle.COLOR_ENHANCED] (Option 1): uses Google's standard `.png` with automatic
 *   luminance-aware contrast halo + highlight deepening on light cards.
 * - [WeatherIconStyle.TONAL_PLATE] (Option 2): frames the unmodified color icon inside a subtle
 *   theme-harmonized circular tonal plate for crisp contrast without altering icon colors.
 * - [WeatherIconStyle.THEMED_VECTOR] (Option 3): renders crisp local vector artwork mapped from
 *   condition type + day/night and tinted with the active launcher theme palette.
 */
@Composable
internal fun WeatherConditionIcon(
    snapshot: WeatherSnapshot,
    iconStyle: WeatherIconStyle,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val palette = LocalLauncherPalette.current
    val effectiveSurface = remember(palette.cardSurfaceSubtle, palette.dialogSurface) {
        ColorMath.compositeOver(palette.cardSurfaceSubtle, palette.dialogSurface.copy(alpha = 1f))
    }
    val isLightSurface = remember(effectiveSurface, palette.cardSurfaceSubtle.alpha, palette.isDark) {
        if (palette.cardSurfaceSubtle.alpha > 0.08f) {
            ColorMath.wcagLuminance(effectiveSurface) >= 0.42f
        } else {
            !palette.isDark
        }
    }

    val chosenBitmap: ImageBitmap? = when (iconStyle) {
        WeatherIconStyle.THEMED_VECTOR -> null
        WeatherIconStyle.COLOR_AUTO,
        WeatherIconStyle.TONAL_PLATE -> if (!isLightSurface) {
            snapshot.darkIconBitmap ?: snapshot.iconBitmap
        } else {
            snapshot.iconBitmap
        }
        WeatherIconStyle.COLOR_ENHANCED -> snapshot.iconBitmap
    }

    if (chosenBitmap == null) {
        val isNight = resolveIsWeatherNight(snapshot)
        val vectorSpec = remember(snapshot.conditionType, snapshot.conditionText, isNight) {
            resolveWeatherVectorSpec(
                conditionType = snapshot.conditionType,
                conditionText = snapshot.conditionText,
                isNight = isNight
            )
        }
        val tint = resolveVectorTintColor(palette, vectorSpec.tintRole)
        Box(
            modifier = modifier.size(size),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(vectorSpec.iconRes),
                contentDescription = snapshot.conditionText,
                tint = tint,
                modifier = Modifier.size((size * 0.90f).coerceAtLeast(20.dp))
            )
        }
        return
    }

    if (iconStyle == WeatherIconStyle.TONAL_PLATE) {
        val plateColor = remember(isLightSurface, effectiveSurface, palette.primary, palette.isTransparentTheme) {
            if (isLightSurface) {
                // Theme-harmonized medium-slate well: ~5:1 contrast for white clouds while keeping sun/rain vivid
                ColorMath.mixOklab(Color(0xFF1E293B), palette.primary.copy(alpha = 1f), 0.16f)
                    .copy(alpha = if (palette.isTransparentTheme) 0.72f else 0.68f)
            } else {
                ColorMath.mixOklab(effectiveSurface, Color.White, 0.09f)
                    .copy(alpha = if (palette.isTransparentTheme) 0.56f else 0.80f)
            }
        }
        val plateBorderColor = remember(isLightSurface, palette.borderSubtle) {
            if (isLightSurface) {
                Color(0xFF0F172A).copy(alpha = 0.16f)
            } else {
                palette.borderSubtle
            }
        }
        val plateSize = size + 4.dp
        Box(
            modifier = modifier
                .size(plateSize)
                .clip(CircleShape)
                .background(plateColor)
                .border(0.75.dp, plateBorderColor, CircleShape)
                .padding(3.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = chosenBitmap,
                contentDescription = snapshot.conditionText,
                modifier = Modifier.size((size - 2.dp).coerceAtLeast(20.dp))
            )
        }
        return
    }

    val stats = remember(chosenBitmap) { analyzeIconLuminance(chosenBitmap) }
    val needsStrongLightContrast = isLightSurface &&
        (stats.brightPixelRatio >= 0.22f || stats.avgLuminance >= 0.52f)
    val needsSubtleLightShadow = isLightSurface &&
        !needsStrongLightContrast &&
        (stats.brightPixelRatio >= 0.08f || stats.avgLuminance >= 0.34f)

    if (!needsStrongLightContrast && !needsSubtleLightShadow) {
        Image(
            bitmap = chosenBitmap,
            contentDescription = snapshot.conditionText,
            modifier = modifier.size(size)
        )
        return
    }

    val lightSurfaceEnhancementFilter = remember(needsStrongLightContrast) {
        if (!needsStrongLightContrast) null else buildLightModeIconColorFilter()
    }
    val haloTint = remember { ColorFilter.tint(Color(0xFF0F172A).copy(alpha = 0.24f)) }
    val dropShadowTint = remember { ColorFilter.tint(Color(0xFF0F172A).copy(alpha = 0.28f)) }
    val subtleShadowTint = remember { ColorFilter.tint(Color(0xFF0F172A).copy(alpha = 0.18f)) }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        if (needsStrongLightContrast) {
            // Subtle dark halo + drop shadow so white clouds/fog/snow read cleanly on light cards
            Image(
                bitmap = chosenBitmap,
                contentDescription = null,
                colorFilter = haloTint,
                modifier = Modifier
                    .size(size)
                    .offset(x = (-0.65).dp, y = (-0.5).dp)
            )
            Image(
                bitmap = chosenBitmap,
                contentDescription = null,
                colorFilter = haloTint,
                modifier = Modifier
                    .size(size)
                    .offset(x = 0.65.dp, y = (-0.5).dp)
            )
            Image(
                bitmap = chosenBitmap,
                contentDescription = null,
                colorFilter = dropShadowTint,
                modifier = Modifier
                    .size(size)
                    .offset(x = 0.dp, y = 0.95.dp)
            )
        } else {
            Image(
                bitmap = chosenBitmap,
                contentDescription = null,
                colorFilter = subtleShadowTint,
                modifier = Modifier
                    .size(size)
                    .offset(x = 0.dp, y = 0.75.dp)
            )
        }
        Image(
            bitmap = chosenBitmap,
            contentDescription = snapshot.conditionText,
            colorFilter = lightSurfaceEnhancementFilter,
            modifier = Modifier.size(size)
        )
    }
}

private fun buildLightModeIconColorFilter(): ColorFilter {
    // Slightly deepen bright highlights (~0.86x) while preserving vibrant sun/rain saturation
    val saturation = ColorMatrix().apply { setToSaturation(1.16f) }
    val darken = ColorMatrix(
        floatArrayOf(
            0.86f, 0f, 0f, 0f, -6f,
            0f, 0.86f, 0f, 0f, -6f,
            0f, 0f, 0.88f, 0f, -4f,
            0f, 0f, 0f, 1f, 0f
        )
    )
    darken.timesAssign(saturation)
    return ColorFilter.colorMatrix(darken)
}

private fun analyzeIconLuminance(imageBitmap: ImageBitmap): WeatherIconLuminanceStats {
    val fallback = WeatherIconLuminanceStats(avgLuminance = 0.65f, brightPixelRatio = 0.40f)
    val androidBmp = runCatching { imageBitmap.asAndroidBitmap() }.getOrNull() ?: return fallback
    if (androidBmp.isRecycled) return fallback
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && androidBmp.config == Bitmap.Config.HARDWARE) {
        return fallback
    }
    val w = androidBmp.width
    val h = androidBmp.height
    if (w <= 0 || h <= 0) return fallback

    val stepX = (w / 16).coerceAtLeast(1)
    val stepY = (h / 16).coerceAtLeast(1)
    var visibleCount = 0
    var brightCount = 0
    var lumSum = 0.0

    var y = 0
    while (y < h) {
        var x = 0
        while (x < w) {
            val px = androidBmp.getPixel(x, y)
            if (AndroidColor.alpha(px) >= 64) {
                val lum = ColorMath.wcagLuminance(Color(px or (0xFF shl 24)))
                lumSum += lum
                visibleCount++
                if (lum >= 0.62f) {
                    brightCount++
                }
            }
            x += stepX
        }
        y += stepY
    }
    if (visibleCount == 0) return fallback
    return WeatherIconLuminanceStats(
        avgLuminance = (lumSum / visibleCount).toFloat().coerceIn(0f, 1f),
        brightPixelRatio = (brightCount.toFloat() / visibleCount.toFloat()).coerceIn(0f, 1f)
    )
}

private fun resolveIsWeatherNight(snapshot: WeatherSnapshot): Boolean {
    snapshot.isDaytime?.let { return !it }
    val rise = snapshot.sunriseEpochMillis
    val set = snapshot.sunsetEpochMillis
    if (rise != null && set != null && rise < set) {
        val now = System.currentTimeMillis()
        return now < rise || now > set
    }
    val hour = runCatching { LocalTime.now().hour }.getOrDefault(12)
    return hour !in 6..18
}

private fun resolveWeatherVectorSpec(
    conditionType: String?,
    conditionText: String,
    isNight: Boolean
): WeatherVectorSpec {
    val type = conditionType?.trim()?.uppercase(Locale.ROOT).orEmpty()
    val text = conditionText.trim().lowercase(Locale.ROOT)
    val combined = if (type.isNotEmpty()) "$type $text" else text

    return when {
        "THUNDER" in type || "thunder" in text || "lightning" in text ->
            WeatherVectorSpec(R.drawable.ic_weather_storm, WeatherVectorTintRole.PRIMARY_ACCENT)

        "SNOW" in type || "HAIL" in type || "ICE" in type || "SLEET" in type ||
            "snow" in text || "hail" in text || "sleet" in text || "blizzard" in text || "flurr" in text ->
            WeatherVectorSpec(R.drawable.ic_weather_snow, WeatherVectorTintRole.PRIMARY_ACCENT)

        "RAIN" in type || "SHOWER" in type || "DRIZZLE" in type ||
            "rain" in text || "shower" in text || "drizzle" in text ->
            WeatherVectorSpec(R.drawable.ic_weather_rain, WeatherVectorTintRole.PRIMARY_ACCENT)

        "FOG" in type || "MIST" in type || "HAZE" in type || "SMOKE" in type || "DUST" in type ||
            "fog" in text || "mist" in text || "haze" in text || "smoke" in text || "dust" in text ->
            WeatherVectorSpec(R.drawable.ic_weather_fog, WeatherVectorTintRole.NEUTRAL_SECONDARY)

        "WIND" in type || "wind" in text || "breez" in text || "gale" in text ->
            WeatherVectorSpec(R.drawable.ic_weather_wind, WeatherVectorTintRole.NEUTRAL_SECONDARY)

        type == "PARTLY_CLOUDY" || type == "MOSTLY_CLOUDY" || type == "MOSTLY_CLEAR" ||
            "partly" in text || "mostly cloudy" in text || "mostly clear" in text ||
            "mostly sunny" in text || "few cloud" in text || "scattered cloud" in text || "broken cloud" in text ->
            if (isNight) {
                WeatherVectorSpec(R.drawable.ic_weather_partly_cloudy_night, WeatherVectorTintRole.PRIMARY_ACCENT)
            } else {
                WeatherVectorSpec(R.drawable.ic_weather_partly_cloudy, WeatherVectorTintRole.SUN_ACCENT)
            }

        "CLOUD" in type || "cloud" in text || "overcast" in text ->
            WeatherVectorSpec(R.drawable.ic_weather_cloudy, WeatherVectorTintRole.NEUTRAL_PRIMARY)

        type == "CLEAR" || "clear" in text || "sunny" in text || "fair" in text ->
            if (isNight) {
                WeatherVectorSpec(R.drawable.ic_weather_moon, WeatherVectorTintRole.PRIMARY_ACCENT)
            } else {
                WeatherVectorSpec(R.drawable.ic_weather_sun, WeatherVectorTintRole.SUN_ACCENT)
            }

        "storm" in combined ->
            WeatherVectorSpec(R.drawable.ic_weather_storm, WeatherVectorTintRole.PRIMARY_ACCENT)

        else ->
            if (isNight) {
                WeatherVectorSpec(R.drawable.ic_weather_moon, WeatherVectorTintRole.PRIMARY_ACCENT)
            } else {
                WeatherVectorSpec(R.drawable.ic_weather_sun, WeatherVectorTintRole.SUN_ACCENT)
            }
    }
}

private fun resolveVectorTintColor(
    palette: LauncherPalette,
    role: WeatherVectorTintRole
): Color = when (role) {
    WeatherVectorTintRole.SUN_ACCENT -> palette.tertiary
    WeatherVectorTintRole.PRIMARY_ACCENT -> palette.primary
    WeatherVectorTintRole.NEUTRAL_PRIMARY -> palette.textPrimary
    WeatherVectorTintRole.NEUTRAL_SECONDARY -> palette.textSecondary
}
