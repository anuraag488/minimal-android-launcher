package com.anu.launcher.ui.components

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anu.launcher.data.WeatherSnapshot
import com.anu.launcher.model.WeatherIconStyle
import com.anu.launcher.ui.theme.ColorMath
import com.anu.launcher.ui.theme.LauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherPalette
import java.time.LocalTime
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private data class WeatherIconLuminanceStats(
    val avgLuminance: Float,
    val brightPixelRatio: Float
)

private enum class WeatherIconKind {
    CLEAR_DAY,
    CLEAR_NIGHT,
    PARTLY_CLOUDY_DAY,
    PARTLY_CLOUDY_NIGHT,
    CLOUDY,
    DRIZZLE,
    RAIN,
    HEAVY_RAIN,
    THUNDERSTORM,
    SNOW,
    SLEET_ICE,
    FOG,
    WIND
}

@Immutable
private data class WeatherTwoToneColors(
    val sunFill: Color,
    val sunRay: Color,
    val moonFill: Color,
    val starFill: Color,
    val cloudFill: Color,
    val cloudStroke: Color,
    val cloudBackFill: Color,
    val stormCloudFill: Color,
    val precipAccent: Color,
    val mistSecondary: Color,
    val lightningFill: Color,
    val isLightSurface: Boolean
)

/**
 * Renders the weather condition icon using the selected [WeatherIconStyle]:
 * - [WeatherIconStyle.COLOR_AUTO]: Google's `_dark.png` on dark cards + luminance-aware light-card halo/darkening.
 * - [WeatherIconStyle.COLOR_ENHANCED]: Standard provider color icon + automatic light-card halo/darkening.
 * - [WeatherIconStyle.THEMED_VECTOR]: Local two-tone theme-adaptive Compose Canvas vectors (zero network).
 * - [WeatherIconStyle.METEOCONS_FILL] / [WeatherIconStyle.METEOCONS_FLAT] / [WeatherIconStyle.METEOCONS_LINE] /
 *   [WeatherIconStyle.METEOCONS_MONOCHROME]: Official Meteocons static SVGs cached on disk and rasterized via AndroidSVG.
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
    val isNight = resolveIsWeatherNight(snapshot)

    // Meteocons styles (Fill, Flat, Line, Monochrome)
    val meteoconsStyle = iconStyle.meteoconsCdnStyle
    if (meteoconsStyle != null) {
        val context = LocalContext.current
        val density = LocalDensity.current
        val targetPx = remember(size, density) {
            with(density) { (size.toPx() * 1.5f).roundToInt().coerceIn(72, 256) }
        }
        val slugs = remember(snapshot.conditionType, snapshot.conditionText, isNight) {
            MeteoconsIconStore.resolveSlugs(
                conditionType = snapshot.conditionType,
                conditionText = snapshot.conditionText,
                isNight = isNight
            )
        }
        var meteoconsBitmap by remember(meteoconsStyle, slugs, targetPx) {
            mutableStateOf(
                MeteoconsIconStore.getCachedBitmap(meteoconsStyle, slugs.primarySlug, targetPx)
                    ?: MeteoconsIconStore.getCachedBitmap(meteoconsStyle, slugs.fallbackSlug, targetPx)
            )
        }
        LaunchedEffect(meteoconsStyle, slugs, targetPx, snapshot.fetchedAtMillis) {
            if (meteoconsBitmap == null) {
                meteoconsBitmap = MeteoconsIconStore.loadBitmap(
                    context = context,
                    cdnStyle = meteoconsStyle,
                    slugs = slugs,
                    sizePx = targetPx
                )
            }
        }
        val loaded = meteoconsBitmap
        if (loaded != null) {
            if (iconStyle == WeatherIconStyle.METEOCONS_MONOCHROME) {
                val monoTint = remember(palette.textPrimary) { ColorFilter.tint(palette.textPrimary) }
                Image(
                    bitmap = loaded,
                    contentDescription = snapshot.conditionText,
                    colorFilter = monoTint,
                    modifier = modifier.size(size)
                )
            } else {
                ContrastAwareWeatherBitmap(
                    bitmap = loaded,
                    contentDescription = snapshot.conditionText,
                    isLightSurface = isLightSurface,
                    size = size,
                    modifier = modifier
                )
            }
            return
        }
        // Instant local two-tone vector fallback while SVG fetches or when offline
        RenderTwoToneWeatherFallback(
            snapshot = snapshot,
            isNight = isNight,
            palette = palette,
            effectiveSurface = effectiveSurface,
            isLightSurface = isLightSurface,
            size = size,
            modifier = modifier
        )
        return
    }

    val chosenBitmap: ImageBitmap? = when (iconStyle) {
        WeatherIconStyle.THEMED_VECTOR -> null
        WeatherIconStyle.COLOR_AUTO -> if (!isLightSurface) {
            snapshot.darkIconBitmap ?: snapshot.iconBitmap
        } else {
            snapshot.iconBitmap
        }
        WeatherIconStyle.COLOR_ENHANCED -> snapshot.iconBitmap
        else -> null
    }

    if (chosenBitmap == null) {
        RenderTwoToneWeatherFallback(
            snapshot = snapshot,
            isNight = isNight,
            palette = palette,
            effectiveSurface = effectiveSurface,
            isLightSurface = isLightSurface,
            size = size,
            modifier = modifier
        )
        return
    }

    ContrastAwareWeatherBitmap(
        bitmap = chosenBitmap,
        contentDescription = snapshot.conditionText,
        isLightSurface = isLightSurface,
        size = size,
        modifier = modifier
    )
}

@Composable
private fun ContrastAwareWeatherBitmap(
    bitmap: ImageBitmap,
    contentDescription: String,
    isLightSurface: Boolean,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val stats = remember(bitmap) { analyzeIconLuminance(bitmap) }
    val needsStrongLightContrast = isLightSurface &&
        (stats.brightPixelRatio >= 0.22f || stats.avgLuminance >= 0.52f)
    val needsSubtleLightShadow = isLightSurface &&
        !needsStrongLightContrast &&
        (stats.brightPixelRatio >= 0.08f || stats.avgLuminance >= 0.34f)

    if (!needsStrongLightContrast && !needsSubtleLightShadow) {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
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
            Image(
                bitmap = bitmap,
                contentDescription = null,
                colorFilter = haloTint,
                modifier = Modifier
                    .size(size)
                    .offset(x = (-0.65).dp, y = (-0.5).dp)
            )
            Image(
                bitmap = bitmap,
                contentDescription = null,
                colorFilter = haloTint,
                modifier = Modifier
                    .size(size)
                    .offset(x = 0.65.dp, y = (-0.5).dp)
            )
            Image(
                bitmap = bitmap,
                contentDescription = null,
                colorFilter = dropShadowTint,
                modifier = Modifier
                    .size(size)
                    .offset(x = 0.dp, y = 0.95.dp)
            )
        } else {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                colorFilter = subtleShadowTint,
                modifier = Modifier
                    .size(size)
                    .offset(x = 0.dp, y = 0.75.dp)
            )
        }
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            colorFilter = lightSurfaceEnhancementFilter,
            modifier = Modifier.size(size)
        )
    }
}

@Composable
private fun RenderTwoToneWeatherFallback(
    snapshot: WeatherSnapshot,
    isNight: Boolean,
    palette: LauncherPalette,
    effectiveSurface: Color,
    isLightSurface: Boolean,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val kind = remember(snapshot.conditionType, snapshot.conditionText, isNight) {
        resolveWeatherIconKind(
            conditionType = snapshot.conditionType,
            conditionText = snapshot.conditionText,
            isNight = isNight
        )
    }
    val twoToneColors = remember(
        isLightSurface,
        effectiveSurface,
        palette.primary,
        palette.warning,
        palette.textPrimary,
        palette.textSecondary
    ) {
        resolveWeatherTwoToneColors(
            palette = palette,
            effectiveSurface = effectiveSurface,
            isLightSurface = isLightSurface
        )
    }
    TwoToneWeatherVectorIcon(
        kind = kind,
        colors = twoToneColors,
        contentDesc = snapshot.conditionText,
        size = size,
        modifier = modifier
    )
}

private fun resolveWeatherTwoToneColors(
    palette: LauncherPalette,
    effectiveSurface: Color,
    isLightSurface: Boolean
): WeatherTwoToneColors {
    val primaryOpaque = palette.primary.copy(alpha = 1f)
    val warningOpaque = palette.warning.copy(alpha = 1f)
    val textSecOpaque = palette.textSecondary.copy(alpha = 1f)

    val sunBase = ColorMath.mixOklab(
        if (isLightSurface) Color(0xFFD97706) else Color(0xFFFBBF24),
        warningOpaque,
        0.40f
    )
    val sunFill = ColorMath.ensureContrast(
        foreground = sunBase,
        background = effectiveSurface,
        minRatio = if (isLightSurface) 3.2f else 5.0f,
        preferLighter = !isLightSurface
    ).copy(alpha = 1f)
    val sunRay = ColorMath.ensureContrast(
        foreground = ColorMath.mixOklab(sunFill, if (isLightSurface) Color(0xFFB45309) else Color(0xFFFDE68A), 0.25f),
        background = effectiveSurface,
        minRatio = if (isLightSurface) 3.5f else 5.0f,
        preferLighter = !isLightSurface
    ).copy(alpha = 1f)

    val moonBase = if (isLightSurface) {
        ColorMath.mixOklab(primaryOpaque, Color(0xFF4338CA), 0.35f)
    } else {
        ColorMath.mixOklab(primaryOpaque, Color(0xFFFDE68A), 0.38f)
    }
    val moonFill = ColorMath.ensureContrast(
        foreground = moonBase,
        background = effectiveSurface,
        minRatio = 4.2f,
        preferLighter = !isLightSurface
    ).copy(alpha = 1f)
    val starFill = if (isLightSurface) sunFill else ColorMath.mixOklab(sunFill, Color.White, 0.30f).copy(alpha = 1f)

    val cloudFill = if (isLightSurface) {
        ColorMath.mixOklab(Color(0xFFDDE5F0), primaryOpaque, 0.14f).copy(alpha = 1f)
    } else {
        ColorMath.mixOklab(Color(0xFFE6EEF8), primaryOpaque, 0.10f).copy(alpha = 1f)
    }
    val cloudStroke = if (isLightSurface) {
        ColorMath.ensureContrast(
            foreground = ColorMath.mixOklab(textSecOpaque, primaryOpaque, 0.12f),
            background = effectiveSurface,
            minRatio = 5.0f,
            preferLighter = false
        ).copy(alpha = 1f)
    } else {
        Color(0xFFF8FAFC)
    }
    val cloudBackFill = if (isLightSurface) {
        ColorMath.ensureContrast(
            foreground = ColorMath.mixOklab(Color(0xFF64748B), primaryOpaque, 0.18f),
            background = effectiveSurface,
            minRatio = 3.6f,
            preferLighter = false
        ).copy(alpha = 1f)
    } else {
        ColorMath.mixOklab(Color(0xFF94A3B8), primaryOpaque, 0.18f).copy(alpha = 1f)
    }
    val stormCloudFill = if (isLightSurface) {
        ColorMath.mixOklab(Color(0xFF94A3B8), primaryOpaque, 0.20f).copy(alpha = 1f)
    } else {
        ColorMath.mixOklab(Color(0xFFCBD5E1), primaryOpaque, 0.18f).copy(alpha = 1f)
    }
    val precipAccent = ColorMath.ensureContrast(
        foreground = primaryOpaque,
        background = effectiveSurface,
        minRatio = 4.0f,
        preferLighter = !isLightSurface
    ).copy(alpha = 1f)
    val mistSecondary = ColorMath.ensureContrast(
        foreground = ColorMath.mixOklab(textSecOpaque, primaryOpaque, 0.20f),
        background = effectiveSurface,
        minRatio = 4.2f,
        preferLighter = !isLightSurface
    ).copy(alpha = 1f)
    val lightningFill = ColorMath.ensureContrast(
        foreground = if (isLightSurface) Color(0xFFD97706) else Color(0xFFFACC15),
        background = effectiveSurface,
        minRatio = if (isLightSurface) 3.4f else 5.5f,
        preferLighter = !isLightSurface
    ).copy(alpha = 1f)

    return WeatherTwoToneColors(
        sunFill = sunFill,
        sunRay = sunRay,
        moonFill = moonFill,
        starFill = starFill,
        cloudFill = cloudFill,
        cloudStroke = cloudStroke,
        cloudBackFill = cloudBackFill,
        stormCloudFill = stormCloudFill,
        precipAccent = precipAccent,
        mistSecondary = mistSecondary,
        lightningFill = lightningFill,
        isLightSurface = isLightSurface
    )
}

@Composable
private fun TwoToneWeatherVectorIcon(
    kind: WeatherIconKind,
    colors: WeatherTwoToneColors,
    contentDesc: String,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val primaryPath = remember { Path() }
    val secondaryPath = remember { Path() }

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = contentDesc }
    ) {
        val u = minOf(this.size.width, this.size.height) / 24f
        val outlineWidth = if (colors.isLightSurface) 1.35f * u else 0.95f * u

        when (kind) {
            WeatherIconKind.CLEAR_DAY -> {
                drawSunDiscAndRays(
                    cx = 12f * u,
                    cy = 12f * u,
                    discRadius = 4.7f * u,
                    rayInner = 6.9f * u,
                    rayOuter = 9.8f * u,
                    rayWidth = 1.85f * u,
                    discColor = colors.sunFill,
                    rayColor = colors.sunRay,
                    rayCount = 8
                )
            }

            WeatherIconKind.CLEAR_NIGHT -> {
                drawCrescentMoon(
                    path = primaryPath,
                    cx = 10.6f * u,
                    cy = 12.6f * u,
                    radius = 7.4f * u,
                    fillColor = colors.moonFill
                )
                drawFourPointStar(
                    path = secondaryPath,
                    cx = 18.2f * u,
                    cy = 6.4f * u,
                    radius = 2.4f * u,
                    color = colors.starFill
                )
                drawFourPointStar(
                    path = secondaryPath,
                    cx = 19.6f * u,
                    cy = 11.4f * u,
                    radius = 1.35f * u,
                    color = colors.starFill
                )
            }

            WeatherIconKind.PARTLY_CLOUDY_DAY -> {
                drawSunDiscAndRays(
                    cx = 15.8f * u,
                    cy = 8.4f * u,
                    discRadius = 3.5f * u,
                    rayInner = 5.1f * u,
                    rayOuter = 6.9f * u,
                    rayWidth = 1.45f * u,
                    discColor = colors.sunFill,
                    rayColor = colors.sunRay,
                    rayCount = 8
                )
                drawSculptedCloud(
                    path = primaryPath,
                    u = u,
                    offsetX = -1.0f,
                    offsetY = 1.6f,
                    scale = 0.90f,
                    fillColor = colors.cloudFill,
                    strokeColor = colors.cloudStroke,
                    strokeWidthPx = outlineWidth
                )
            }

            WeatherIconKind.PARTLY_CLOUDY_NIGHT -> {
                drawCrescentMoon(
                    path = secondaryPath,
                    cx = 16.4f * u,
                    cy = 7.8f * u,
                    radius = 4.3f * u,
                    fillColor = colors.moonFill
                )
                drawFourPointStar(
                    path = secondaryPath,
                    cx = 20.6f * u,
                    cy = 4.6f * u,
                    radius = 1.4f * u,
                    color = colors.starFill
                )
                drawSculptedCloud(
                    path = primaryPath,
                    u = u,
                    offsetX = -1.0f,
                    offsetY = 1.8f,
                    scale = 0.90f,
                    fillColor = colors.cloudFill,
                    strokeColor = colors.cloudStroke,
                    strokeWidthPx = outlineWidth
                )
            }

            WeatherIconKind.CLOUDY -> {
                drawSculptedCloud(
                    path = secondaryPath,
                    u = u,
                    offsetX = 2.4f,
                    offsetY = -2.2f,
                    scale = 0.72f,
                    fillColor = colors.cloudBackFill,
                    strokeColor = colors.cloudStroke,
                    strokeWidthPx = outlineWidth * 0.85f
                )
                drawSculptedCloud(
                    path = primaryPath,
                    u = u,
                    offsetX = -0.8f,
                    offsetY = 1.4f,
                    scale = 0.92f,
                    fillColor = colors.cloudFill,
                    strokeColor = colors.cloudStroke,
                    strokeWidthPx = outlineWidth
                )
            }

            WeatherIconKind.DRIZZLE -> {
                drawSculptedCloud(
                    path = primaryPath,
                    u = u,
                    offsetX = 0f,
                    offsetY = -2.3f,
                    scale = 0.90f,
                    fillColor = colors.cloudFill,
                    strokeColor = colors.cloudStroke,
                    strokeWidthPx = outlineWidth
                )
                drawRainStreaks(
                    u = u,
                    xs = floatArrayOf(7.8f, 12.2f, 16.6f),
                    topY = 17.1f,
                    length = 2.6f,
                    slantX = -0.9f,
                    strokeWidth = 1.65f * u,
                    color = colors.precipAccent
                )
            }

            WeatherIconKind.RAIN -> {
                drawSculptedCloud(
                    path = primaryPath,
                    u = u,
                    offsetX = 0f,
                    offsetY = -2.6f,
                    scale = 0.90f,
                    fillColor = colors.cloudFill,
                    strokeColor = colors.cloudStroke,
                    strokeWidthPx = outlineWidth
                )
                drawRainStreaks(
                    u = u,
                    xs = floatArrayOf(7.6f, 12.2f, 16.8f),
                    topY = 16.6f,
                    length = 4.4f,
                    slantX = -1.5f,
                    strokeWidth = 1.8f * u,
                    color = colors.precipAccent
                )
            }

            WeatherIconKind.HEAVY_RAIN -> {
                drawSculptedCloud(
                    path = primaryPath,
                    u = u,
                    offsetX = 0f,
                    offsetY = -2.8f,
                    scale = 0.90f,
                    fillColor = colors.stormCloudFill,
                    strokeColor = colors.cloudStroke,
                    strokeWidthPx = outlineWidth
                )
                drawRainStreaks(
                    u = u,
                    xs = floatArrayOf(6.6f, 10.4f, 14.2f, 18.0f),
                    topY = 16.4f,
                    length = 4.8f,
                    slantX = -1.7f,
                    strokeWidth = 1.75f * u,
                    color = colors.precipAccent
                )
            }

            WeatherIconKind.THUNDERSTORM -> {
                drawSculptedCloud(
                    path = primaryPath,
                    u = u,
                    offsetX = 0f,
                    offsetY = -3.0f,
                    scale = 0.90f,
                    fillColor = colors.stormCloudFill,
                    strokeColor = colors.cloudStroke,
                    strokeWidthPx = outlineWidth
                )
                drawRainStreaks(
                    u = u,
                    xs = floatArrayOf(7.2f, 17.6f),
                    topY = 16.7f,
                    length = 3.4f,
                    slantX = -1.1f,
                    strokeWidth = 1.55f * u,
                    color = colors.precipAccent
                )
                drawLightningBolt(
                    path = secondaryPath,
                    u = u,
                    fillColor = colors.lightningFill
                )
            }

            WeatherIconKind.SNOW -> {
                drawSculptedCloud(
                    path = primaryPath,
                    u = u,
                    offsetX = 0f,
                    offsetY = -2.6f,
                    scale = 0.90f,
                    fillColor = colors.cloudFill,
                    strokeColor = colors.cloudStroke,
                    strokeWidthPx = outlineWidth
                )
                drawSnowflake(cx = 7.4f * u, cy = 19.2f * u, r = 1.85f * u, strokeWidth = 1.2f * u, color = colors.precipAccent)
                drawSnowflake(cx = 12.2f * u, cy = 20.1f * u, r = 1.85f * u, strokeWidth = 1.2f * u, color = colors.precipAccent)
                drawSnowflake(cx = 17.0f * u, cy = 19.2f * u, r = 1.85f * u, strokeWidth = 1.2f * u, color = colors.precipAccent)
            }

            WeatherIconKind.SLEET_ICE -> {
                drawSculptedCloud(
                    path = primaryPath,
                    u = u,
                    offsetX = 0f,
                    offsetY = -2.6f,
                    scale = 0.90f,
                    fillColor = colors.cloudFill,
                    strokeColor = colors.cloudStroke,
                    strokeWidthPx = outlineWidth
                )
                drawRainStreaks(
                    u = u,
                    xs = floatArrayOf(8.2f, 16.4f),
                    topY = 16.8f,
                    length = 3.8f,
                    slantX = -1.2f,
                    strokeWidth = 1.7f * u,
                    color = colors.precipAccent
                )
                drawSnowflake(cx = 12.1f * u, cy = 19.7f * u, r = 1.85f * u, strokeWidth = 1.2f * u, color = colors.cloudStroke)
            }

            WeatherIconKind.FOG -> {
                drawSculptedCloud(
                    path = primaryPath,
                    u = u,
                    offsetX = 0f,
                    offsetY = -3.0f,
                    scale = 0.86f,
                    fillColor = colors.cloudFill,
                    strokeColor = colors.cloudStroke,
                    strokeWidthPx = outlineWidth
                )
                val barWidth = 1.85f * u
                drawLine(
                    color = colors.mistSecondary,
                    start = Offset(4.0f * u, 16.7f * u),
                    end = Offset(19.6f * u, 16.7f * u),
                    strokeWidth = barWidth,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = colors.precipAccent,
                    start = Offset(6.0f * u, 19.5f * u),
                    end = Offset(20.4f * u, 19.5f * u),
                    strokeWidth = barWidth,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = colors.mistSecondary,
                    start = Offset(5.0f * u, 22.1f * u),
                    end = Offset(16.6f * u, 22.1f * u),
                    strokeWidth = barWidth,
                    cap = StrokeCap.Round
                )
            }

            WeatherIconKind.WIND -> {
                val strokeW = 1.9f * u
                primaryPath.reset()
                primaryPath.moveTo(3.2f * u, 9.2f * u)
                primaryPath.lineTo(14.8f * u, 9.2f * u)
                primaryPath.arcTo(
                    rect = Rect(12.2f * u, 4.0f * u, 17.4f * u, 9.2f * u),
                    startAngleDegrees = 90f,
                    sweepAngleDegrees = -255f,
                    forceMoveTo = false
                )
                drawPath(
                    path = primaryPath,
                    color = colors.cloudStroke,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                secondaryPath.reset()
                secondaryPath.moveTo(2.6f * u, 13.4f * u)
                secondaryPath.lineTo(18.0f * u, 13.4f * u)
                secondaryPath.arcTo(
                    rect = Rect(15.2f * u, 7.8f * u, 20.8f * u, 13.4f * u),
                    startAngleDegrees = 90f,
                    sweepAngleDegrees = -255f,
                    forceMoveTo = false
                )
                drawPath(
                    path = secondaryPath,
                    color = colors.precipAccent,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                primaryPath.reset()
                primaryPath.moveTo(4.6f * u, 17.2f * u)
                primaryPath.lineTo(14.2f * u, 17.2f * u)
                primaryPath.arcTo(
                    rect = Rect(12.0f * u, 17.2f * u, 16.4f * u, 21.6f * u),
                    startAngleDegrees = -90f,
                    sweepAngleDegrees = 245f,
                    forceMoveTo = false
                )
                drawPath(
                    path = primaryPath,
                    color = colors.mistSecondary,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}

private fun DrawScope.drawSunDiscAndRays(
    cx: Float,
    cy: Float,
    discRadius: Float,
    rayInner: Float,
    rayOuter: Float,
    rayWidth: Float,
    discColor: Color,
    rayColor: Color,
    rayCount: Int
) {
    val stepRad = (2.0 * PI) / rayCount.toDouble()
    for (i in 0 until rayCount) {
        val angle = i * stepRad
        val cosA = cos(angle).toFloat()
        val sinA = sin(angle).toFloat()
        drawLine(
            color = rayColor,
            start = Offset(cx + cosA * rayInner, cy + sinA * rayInner),
            end = Offset(cx + cosA * rayOuter, cy + sinA * rayOuter),
            strokeWidth = rayWidth,
            cap = StrokeCap.Round
        )
    }
    drawCircle(
        color = discColor,
        radius = discRadius,
        center = Offset(cx, cy)
    )
}

private fun DrawScope.drawCrescentMoon(
    path: Path,
    cx: Float,
    cy: Float,
    radius: Float,
    fillColor: Color
) {
    val outerRect = Rect(cx - radius, cy - radius, cx + radius, cy + radius)
    val cutCx = cx + radius * 0.48f
    val cutCy = cy - radius * 0.34f
    val cutR = radius * 0.80f
    val innerRect = Rect(cutCx - cutR, cutCy - cutR, cutCx + cutR, cutCy + cutR)
    path.reset()
    path.arcTo(outerRect, startAngleDegrees = 17.8f, sweepAngleDegrees = 253.8f, forceMoveTo = true)
    path.arcTo(innerRect, startAngleDegrees = 235.5f, sweepAngleDegrees = -181.7f, forceMoveTo = false)
    path.close()
    drawPath(path = path, color = fillColor)
}

private fun DrawScope.drawFourPointStar(
    path: Path,
    cx: Float,
    cy: Float,
    radius: Float,
    color: Color
) {
    val inner = radius * 0.34f
    path.reset()
    path.moveTo(cx, cy - radius)
    path.quadraticTo(cx + inner * 0.35f, cy - inner * 0.35f, cx + radius, cy)
    path.quadraticTo(cx + inner * 0.35f, cy + inner * 0.35f, cx, cy + radius)
    path.quadraticTo(cx - inner * 0.35f, cy + inner * 0.35f, cx - radius, cy)
    path.quadraticTo(cx - inner * 0.35f, cy - inner * 0.35f, cx, cy - radius)
    path.close()
    drawPath(path = path, color = color)
}

private fun DrawScope.drawSculptedCloud(
    path: Path,
    u: Float,
    offsetX: Float,
    offsetY: Float,
    scale: Float,
    fillColor: Color,
    strokeColor: Color,
    strokeWidthPx: Float
) {
    fun tx(x: Float): Float = (12f + (x - 12f) * scale + offsetX) * u
    fun ty(y: Float): Float = (12.25f + (y - 12.25f) * scale + offsetY) * u
    fun tr(r: Float): Float = r * scale * u

    val lCx = tx(6.6f)
    val lCy = ty(14.3f)
    val lR = tr(3.2f)
    val mCx = tx(11.6f)
    val mCy = ty(11.4f)
    val mR = tr(4.4f)
    val rCx = tx(17.6f)
    val rCy = ty(14.1f)
    val rR = tr(3.4f)

    path.reset()
    path.arcTo(
        rect = Rect(lCx - lR, lCy - lR, lCx + lR, lCy + lR),
        startAngleDegrees = 90.0f,
        sweepAngleDegrees = 190.9f,
        forceMoveTo = true
    )
    path.arcTo(
        rect = Rect(mCx - mR, mCy - mR, mCx + mR, mCy + mR),
        startAngleDegrees = 183.2f,
        sweepAngleDegrees = 173.0f,
        forceMoveTo = false
    )
    path.arcTo(
        rect = Rect(rCx - rR, rCy - rR, rCx + rR, rCy + rR),
        startAngleDegrees = 241.7f,
        sweepAngleDegrees = 208.3f,
        forceMoveTo = false
    )
    path.close()

    drawPath(path = path, color = fillColor)
    if (strokeWidthPx > 0.2f) {
        drawPath(
            path = path,
            color = strokeColor,
            style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

private fun DrawScope.drawRainStreaks(
    u: Float,
    xs: FloatArray,
    topY: Float,
    length: Float,
    slantX: Float,
    strokeWidth: Float,
    color: Color
) {
    for (x in xs) {
        drawLine(
            color = color,
            start = Offset(x * u, topY * u),
            end = Offset((x + slantX) * u, (topY + length) * u),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawLightningBolt(
    path: Path,
    u: Float,
    fillColor: Color
) {
    path.reset()
    path.moveTo(13.2f * u, 13.8f * u)
    path.lineTo(10.0f * u, 18.7f * u)
    path.lineTo(12.4f * u, 18.7f * u)
    path.lineTo(11.0f * u, 23.0f * u)
    path.lineTo(15.6f * u, 17.2f * u)
    path.lineTo(13.1f * u, 17.2f * u)
    path.close()
    drawPath(path = path, color = fillColor)
}

private fun DrawScope.drawSnowflake(
    cx: Float,
    cy: Float,
    r: Float,
    strokeWidth: Float,
    color: Color
) {
    val dx = r * 0.866f
    val dy = r * 0.5f
    drawLine(color = color, start = Offset(cx, cy - r), end = Offset(cx, cy + r), strokeWidth = strokeWidth, cap = StrokeCap.Round)
    drawLine(color = color, start = Offset(cx - dx, cy - dy), end = Offset(cx + dx, cy + dy), strokeWidth = strokeWidth, cap = StrokeCap.Round)
    drawLine(color = color, start = Offset(cx - dx, cy + dy), end = Offset(cx + dx, cy - dy), strokeWidth = strokeWidth, cap = StrokeCap.Round)
}

private fun buildLightModeIconColorFilter(): ColorFilter {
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

private fun resolveWeatherIconKind(
    conditionType: String?,
    conditionText: String,
    isNight: Boolean
): WeatherIconKind {
    val type = conditionType?.trim()?.uppercase(Locale.ROOT).orEmpty()
    val text = conditionText.trim().lowercase(Locale.ROOT)
    val combined = if (type.isNotEmpty()) "$type $text" else text

    return when {
        "THUNDER" in type || "thunder" in text || "lightning" in text ->
            WeatherIconKind.THUNDERSTORM

        "SLEET" in type || "ICE" in type || "FREEZING" in type || "HAIL" in type ||
            "sleet" in text || "freezing" in text || "hail" in text || "ice" in text ->
            WeatherIconKind.SLEET_ICE

        "SNOW" in type || "snow" in text || "blizzard" in text || "flurr" in text ->
            WeatherIconKind.SNOW

        "DRIZZLE" in type || "LIGHT_RAIN" in type || "drizzle" in text || "light rain" in text ->
            WeatherIconKind.DRIZZLE

        "HEAVY_RAIN" in type || "DOWNPOUR" in type || "heavy rain" in text || "downpour" in text || "heavy shower" in text ->
            WeatherIconKind.HEAVY_RAIN

        "RAIN" in type || "SHOWER" in type || "rain" in text || "shower" in text ->
            WeatherIconKind.RAIN

        "FOG" in type || "MIST" in type || "HAZE" in type || "SMOKE" in type || "DUST" in type ||
            "fog" in text || "mist" in text || "haze" in text || "smoke" in text || "dust" in text ->
            WeatherIconKind.FOG

        "WIND" in type || "wind" in text || "breez" in text || "gale" in text ->
            WeatherIconKind.WIND

        type == "PARTLY_CLOUDY" || type == "MOSTLY_CLOUDY" || type == "MOSTLY_CLEAR" ||
            "partly" in text || "mostly cloudy" in text || "mostly clear" in text ||
            "mostly sunny" in text || "few cloud" in text || "scattered cloud" in text || "broken cloud" in text ->
            if (isNight) WeatherIconKind.PARTLY_CLOUDY_NIGHT else WeatherIconKind.PARTLY_CLOUDY_DAY

        "CLOUD" in type || "cloud" in text || "overcast" in text ->
            WeatherIconKind.CLOUDY

        type == "CLEAR" || "clear" in text || "sunny" in text || "fair" in text ->
            if (isNight) WeatherIconKind.CLEAR_NIGHT else WeatherIconKind.CLEAR_DAY

        "storm" in combined ->
            WeatherIconKind.THUNDERSTORM

        else ->
            if (isNight) WeatherIconKind.CLEAR_NIGHT else WeatherIconKind.CLEAR_DAY
    }
}
