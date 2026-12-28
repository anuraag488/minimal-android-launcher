package com.anu.launcher.feature.weather

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.anu.launcher.data.WeatherSnapshot
import com.anu.launcher.model.WeatherIconStyle
import com.anu.launcher.ui.theme.ColorMath
import com.anu.launcher.ui.theme.LauncherPalette
import com.anu.launcher.ui.theme.LocalLauncherPalette
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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
private data class WeatherVectorPalette(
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
 * Renders crisp, offline Compose Canvas weather icons in two distinct styles:
 * - [WeatherIconStyle.COLOR_VECTOR] ("Vector"): classic recognizable weather colors with
 *   automatic Light/Dark card contrast.
 * - [WeatherIconStyle.THEMED_VECTOR] ("Themed"): two-tone vectors derived strictly from the
 *   active launcher theme palette (`primary`, `tertiary`, `textPrimary`, `textSecondary`).
 */
@Composable
internal fun WeatherConditionIcon(
    snapshot: WeatherSnapshot,
    iconStyle: WeatherIconStyle,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val isNight = remember(
        snapshot.isDaytime,
        snapshot.sunriseEpochMillis,
        snapshot.sunsetEpochMillis,
        snapshot.fetchedAtMillis
    ) {
        resolveIsWeatherNight(snapshot)
    }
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
        if (palette.cardSurfaceSubtle.alpha > 0.08f) {
            ColorMath.wcagLuminance(effectiveSurface) >= 0.42f
        } else {
            !palette.isDark
        }
    }
    val kind = remember(conditionType, conditionText, isNight) {
        resolveWeatherIconKind(
            conditionType = conditionType,
            conditionText = conditionText,
            isNight = isNight
        )
    }
    val vectorColors = remember(
        iconStyle,
        isLightSurface,
        effectiveSurface,
        palette.primary,
        palette.tertiary,
        palette.textPrimary,
        palette.textSecondary
    ) {
        when (iconStyle) {
            WeatherIconStyle.COLOR_VECTOR -> resolveClassicColorVectorPalette(
                effectiveSurface = effectiveSurface,
                isLightSurface = isLightSurface
            )
            WeatherIconStyle.THEMED_VECTOR -> resolveThemedVectorPalette(
                palette = palette,
                effectiveSurface = effectiveSurface,
                isLightSurface = isLightSurface
            )
        }
    }
    WeatherVectorCanvasIcon(
        kind = kind,
        colors = vectorColors,
        contentDesc = conditionText,
        size = size,
        modifier = modifier
    )
}

/**
 * Classic full-color weather palette: golden sun & lightning, indigo/gold moon, crisp sky-blue
 * rain/snow, and sculpted clouds with automatic dark slate outlines on light cards.
 */
private fun resolveClassicColorVectorPalette(
    effectiveSurface: Color,
    isLightSurface: Boolean
): WeatherVectorPalette {
    val sunFill = ColorMath.ensureContrast(
        foreground = if (isLightSurface) Color(0xFFD97706) else Color(0xFFFBBF24),
        background = effectiveSurface,
        minRatio = if (isLightSurface) 3.2f else 5.0f,
        preferLighter = !isLightSurface
    ).copy(alpha = 1f)
    val sunRay = ColorMath.ensureContrast(
        foreground = if (isLightSurface) Color(0xFFB45309) else Color(0xFFFDE047),
        background = effectiveSurface,
        minRatio = if (isLightSurface) 3.8f else 5.5f,
        preferLighter = !isLightSurface
    ).copy(alpha = 1f)
    val moonFill = ColorMath.ensureContrast(
        foreground = if (isLightSurface) Color(0xFF4338CA) else Color(0xFFFDE68A),
        background = effectiveSurface,
        minRatio = 4.5f,
        preferLighter = !isLightSurface
    ).copy(alpha = 1f)
    val starFill = ColorMath.ensureContrast(
        foreground = if (isLightSurface) Color(0xFFD97706) else Color(0xFFFEF08A),
        background = effectiveSurface,
        minRatio = if (isLightSurface) 3.2f else 5.5f,
        preferLighter = !isLightSurface
    ).copy(alpha = 1f)
    val cloudFill = if (isLightSurface) Color(0xFFE4EEF8) else Color(0xFFF1F5F9)
    val cloudStroke = if (isLightSurface) {
        ColorMath.ensureContrast(
            foreground = Color(0xFF475569),
            background = effectiveSurface,
            minRatio = 5.2f,
            preferLighter = false
        ).copy(alpha = 1f)
    } else {
        Color(0xFFFFFFFF)
    }
    val cloudBackFill = if (isLightSurface) {
        ColorMath.ensureContrast(
            foreground = Color(0xFF64748B),
            background = effectiveSurface,
            minRatio = 3.8f,
            preferLighter = false
        ).copy(alpha = 1f)
    } else {
        Color(0xFF94A3B8)
    }
    val stormCloudFill = if (isLightSurface) Color(0xFF94A3B8) else Color(0xFFCBD5E1)
    val precipAccent = ColorMath.ensureContrast(
        foreground = if (isLightSurface) Color(0xFF2563EB) else Color(0xFF60A5FA),
        background = effectiveSurface,
        minRatio = 4.2f,
        preferLighter = !isLightSurface
    ).copy(alpha = 1f)
    val mistSecondary = ColorMath.ensureContrast(
        foreground = if (isLightSurface) Color(0xFF475569) else Color(0xFFCBD5E1),
        background = effectiveSurface,
        minRatio = 4.5f,
        preferLighter = !isLightSurface
    ).copy(alpha = 1f)
    val lightningFill = ColorMath.ensureContrast(
        foreground = if (isLightSurface) Color(0xFFD97706) else Color(0xFFFACC15),
        background = effectiveSurface,
        minRatio = if (isLightSurface) 3.4f else 5.5f,
        preferLighter = !isLightSurface
    ).copy(alpha = 1f)

    return WeatherVectorPalette(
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

/**
 * Pure theme-adaptive two-tone palette derived strictly from the active [LauncherPalette] roles
 * so monochrome, AMOLED, and wallpaper-accented themes stay completely cohesive.
 */
private fun resolveThemedVectorPalette(
    palette: LauncherPalette,
    effectiveSurface: Color,
    isLightSurface: Boolean
): WeatherVectorPalette {
    val primaryOpaque = palette.primary.copy(alpha = 1f)
    val tertiaryOpaque = palette.tertiary.copy(alpha = 1f)
    val textPriOpaque = palette.textPrimary.copy(alpha = 1f)
    val textSecOpaque = palette.textSecondary.copy(alpha = 1f)

    val accentWarm = ColorMath.ensureContrast(
        foreground = tertiaryOpaque,
        background = effectiveSurface,
        minRatio = 4.0f,
        preferLighter = !isLightSurface
    ).copy(alpha = 1f)
    val accentWarmRay = ColorMath.ensureContrast(
        foreground = ColorMath.mixOklab(accentWarm, textPriOpaque, 0.18f),
        background = effectiveSurface,
        minRatio = 4.2f,
        preferLighter = !isLightSurface
    ).copy(alpha = 1f)
    val accentPrimary = ColorMath.ensureContrast(
        foreground = primaryOpaque,
        background = effectiveSurface,
        minRatio = 4.2f,
        preferLighter = !isLightSurface
    ).copy(alpha = 1f)
    val cloudStroke = ColorMath.ensureContrast(
        foreground = textPriOpaque,
        background = effectiveSurface,
        minRatio = 5.5f,
        preferLighter = !isLightSurface
    ).copy(alpha = 1f)
    val cloudFill = if (isLightSurface) {
        ColorMath.mixOklab(effectiveSurface, accentPrimary, 0.16f).copy(alpha = 1f)
    } else {
        ColorMath.mixOklab(textPriOpaque, accentPrimary, 0.14f).copy(alpha = 1f)
    }
    val cloudBackFill = ColorMath.ensureContrast(
        foreground = ColorMath.mixOklab(textSecOpaque, accentPrimary, 0.22f),
        background = effectiveSurface,
        minRatio = 3.6f,
        preferLighter = !isLightSurface
    ).copy(alpha = 1f)
    val stormCloudFill = if (isLightSurface) {
        ColorMath.mixOklab(effectiveSurface, textSecOpaque, 0.36f).copy(alpha = 1f)
    } else {
        ColorMath.mixOklab(textSecOpaque, accentPrimary, 0.20f).copy(alpha = 1f)
    }
    val mistSecondary = ColorMath.ensureContrast(
        foreground = textSecOpaque,
        background = effectiveSurface,
        minRatio = 4.5f,
        preferLighter = !isLightSurface
    ).copy(alpha = 1f)

    return WeatherVectorPalette(
        sunFill = accentWarm,
        sunRay = accentWarmRay,
        moonFill = accentPrimary,
        starFill = accentWarm,
        cloudFill = cloudFill,
        cloudStroke = cloudStroke,
        cloudBackFill = cloudBackFill,
        stormCloudFill = stormCloudFill,
        precipAccent = accentPrimary,
        mistSecondary = mistSecondary,
        lightningFill = accentWarm,
        isLightSurface = isLightSurface
    )
}

@Composable
private fun WeatherVectorCanvasIcon(
    kind: WeatherIconKind,
    colors: WeatherVectorPalette,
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

private fun resolveIsWeatherNight(snapshot: WeatherSnapshot): Boolean {
    snapshot.isDaytime?.let { return !it }
    val referenceMs = snapshot.fetchedAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
    val rise = snapshot.sunriseEpochMillis
    val set = snapshot.sunsetEpochMillis
    if (rise != null && set != null && rise < set) {
        return referenceMs < rise || referenceMs > set
    }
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
