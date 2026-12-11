package com.anu.launcher.ui.theme

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anu.launcher.model.ThemeAccentOption
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.ThemeModeOption
import com.anu.launcher.model.WallpaperColorSource
import com.anu.launcher.model.WallpaperThemeVariant

@Immutable
data class LauncherPalette(
    val isDark: Boolean,
    val isTransparentTheme: Boolean,
    val homeUsesDarkText: Boolean,
    val extractedWallpaperColors: List<Color>,
    // Brand & semantic accents
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val tertiary: Color,
    val danger: Color,
    val dangerContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    // Surfaces & overlays
    val scrimOverlayLight: Color,
    val homeScrimTop: Color,
    val homeScrimCenter: Color,
    val homeScrimBottom: Color,
    val drawerBackground: Color,
    val dialogSurface: Color,
    val cardSurface: Color,
    val cardSurfaceElevated: Color,
    val cardSurfaceSubtle: Color,
    val mediaRowSurface: Color,
    val outgoingBubbleSurface: Color,
    val outgoingBubbleBorder: Color,
    // Text & icons on themed surfaces (Drawer, Dialogs, Notification card, Menus)
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val textHint: Color,
    // Text & icons directly over Home wallpaper
    val homeTextPrimary: Color,
    val homeTextMuted: Color,
    val homeTextShadow: Color,
    val homeDotActive: Color,
    val homeDotInactive: Color,
    // Borders & dividers
    val borderSubtle: Color,
    val borderStrong: Color,
    val divider: Color,
    // Folder icon, lock icon & widget chrome
    val folderIconSurface: Color,
    val folderIconBorder: Color,
    val widgetIdleSurface: Color,
    val widgetIdleBorder: Color,
    val pillBackground: Color
)

private val LauncherTypography = Typography(
    displayLarge = TextStyle(
        fontWeight = FontWeight.Light,
        fontSize = 56.sp,
        lineHeight = 62.sp,
        letterSpacing = (-1.2).sp
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.1).sp
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.sp
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.1.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.1.sp
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.15.sp
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.25.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.25.sp
    )
)

private val ClassicDarkColorScheme = darkColorScheme(
    primary = Color(0xFF60A5FA),
    onPrimary = Color(0xFF071326),
    primaryContainer = Color(0xFF172B4D),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFF34D399),
    onSecondary = Color(0xFF042F22),
    tertiary = Color(0xFFFBBF24),
    surface = Color(0xFF0E1117),
    onSurface = Color(0xFFF3F6FC),
    surfaceVariant = Color(0xFF1A202C),
    onSurfaceVariant = Color(0xFFC9D2E3),
    background = Color(0xFF090C11),
    onBackground = Color(0xFFF3F6FC),
    outline = Color(0x3DFFFFFF),
    error = Color(0xFFFCA5A5),
    errorContainer = Color(0xFF7F1D1D)
)

private val AmoledDarkColorScheme = darkColorScheme(
    primary = Color(0xFF60A5FA),
    onPrimary = Color(0xFF050B14),
    primaryContainer = Color(0xFF142238),
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = Color(0xFF34D399),
    onSecondary = Color(0xFF042F22),
    tertiary = Color(0xFFFBBF24),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFF9FAFB),
    surfaceVariant = Color(0xFF111318),
    onSurfaceVariant = Color(0xFFD1D5DB),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF9FAFB),
    outline = Color(0x38FFFFFF),
    error = Color(0xFFFCA5A5),
    errorContainer = Color(0xFF7F1D1D)
)

private val ClassicLightColorScheme = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = Color(0xFF059669),
    onSecondary = Color.White,
    tertiary = Color(0xFFD97706),
    surface = Color(0xFFF7F8FB),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE6EAF2),
    onSurfaceVariant = Color(0xFF334155),
    background = Color(0xFFF1F4F9),
    onBackground = Color(0xFF0F172A),
    outline = Color(0x2E0F172A),
    error = Color(0xFFDC2626),
    errorContainer = Color(0xFFFEE2E2)
)

private fun relativeLuminance(c: Color): Float =
    0.2126f * c.red + 0.7152f * c.green + 0.0722f * c.blue

private fun contrastingOnColor(background: Color): Color =
    if (relativeLuminance(background) > 0.46f) Color(0xFF07101C) else Color.White

private fun tuneWallpaperAccentColor(
    rawArgb: Int,
    isDark: Boolean,
    hueShiftDegrees: Float = 0f
): Color {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(rawArgb, hsv)
    hsv[0] = (hsv[0] + hueShiftDegrees + 360f) % 360f
    val isNeutral = hsv[1] < 0.08f
    if (isDark) {
        if (isNeutral) {
            hsv[1] = hsv[1].coerceAtMost(0.08f)
            hsv[2] = 0.86f
        } else {
            hsv[1] = hsv[1].coerceIn(0.36f, 0.78f)
            hsv[2] = hsv[2].coerceIn(0.78f, 0.96f)
        }
    } else {
        if (isNeutral) {
            hsv[1] = hsv[1].coerceAtMost(0.10f)
            hsv[2] = 0.28f
        } else {
            hsv[1] = hsv[1].coerceIn(0.45f, 0.88f)
            hsv[2] = hsv[2].coerceIn(0.34f, 0.58f)
        }
    }
    return Color(AndroidColor.HSVToColor(hsv))
}

private fun extractWallpaperSwatchList(wallpaperColors: WallpaperColors?): List<Color> {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1 || wallpaperColors == null) {
        return emptyList()
    }
    return buildList {
        add(Color(wallpaperColors.primaryColor.toArgb()))
        wallpaperColors.secondaryColor?.let { add(Color(it.toArgb())) }
        wallpaperColors.tertiaryColor?.let { add(Color(it.toArgb())) }
    }
}

private fun applyAccentOverride(
    base: ColorScheme,
    accent: ThemeAccentOption,
    isDark: Boolean,
    wallpaperColors: WallpaperColors?
): ColorScheme {
    if (accent == ThemeAccentOption.AUTO) return base

    val primary: Color = if (accent == ThemeAccentOption.WALLPAPER) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && wallpaperColors != null) {
            tuneWallpaperAccentColor(wallpaperColors.primaryColor.toArgb(), isDark = isDark)
        } else {
            return base
        }
    } else {
        val rawArgb = if (isDark) accent.darkPrimaryArgb else accent.lightPrimaryArgb
        if (rawArgb == null) return base
        Color(rawArgb)
    }

    return if (isDark) {
        val isMono = accent == ThemeAccentOption.MONO
        val onPrimary = if (isMono) Color(0xFF0B0E14) else contrastingOnColor(primary)
        val container = if (isMono) {
            Color(0xFF272B35)
        } else {
            lerp(base.surface, primary, 0.30f)
        }
        val onContainer = if (isMono) Color(0xFFF8FAFC) else lerp(primary, Color.White, 0.68f)
        base.copy(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = container,
            onPrimaryContainer = onContainer
        )
    } else {
        val isMono = accent == ThemeAccentOption.MONO
        val onPrimary = if (isMono) Color.White else contrastingOnColor(primary)
        val container = if (isMono) {
            Color(0xFFE2E6EE)
        } else {
            lerp(Color.White, primary, 0.17f)
        }
        val onContainer = if (isMono) Color(0xFF0F172A) else lerp(primary, Color(0xFF0F172A), 0.38f)
        base.copy(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = container,
            onPrimaryContainer = onContainer
        )
    }
}

private fun scaleSurfaceAlpha(baseAlpha: Float, opacityPercent: Int, minAlpha: Float = 0.28f): Float {
    val clamped = opacityPercent.coerceIn(
        ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT,
        ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT
    )
    if (clamped == 0 && minAlpha == 0f) return 0f
    val factor = clamped / ThemeAppearanceConfig.DEFAULT_SURFACE_OPACITY_PERCENT.toFloat()
    return (baseAlpha * factor).coerceIn(minAlpha, 1f)
}

private fun buildPaletteFromColorScheme(
    scheme: ColorScheme,
    isDark: Boolean,
    isAmoled: Boolean,
    isTransparentTheme: Boolean = false,
    homeUsesDarkText: Boolean,
    surfaceOpacityPercent: Int,
    extractedWallpaperColors: List<Color>
): LauncherPalette {
    if (isTransparentTheme) {
        val primary = ensureAccentContrastForSurface(scheme.primary, onDarkSurface = isDark)
        val secondary = ensureAccentContrastForSurface(scheme.secondary, onDarkSurface = isDark)
        val tertiary = ensureAccentContrastForSurface(scheme.tertiary, onDarkSurface = isDark)
        val wallpaperTint = extractedWallpaperColors.firstOrNull()
        val glassBase = if (isDark) {
            if (wallpaperTint != null) lerp(Color(0xFF0B101B), wallpaperTint, 0.14f) else Color(0xFF0B101B)
        } else {
            if (wallpaperTint != null) lerp(Color(0xFFF6F9FF), wallpaperTint, 0.10f) else Color(0xFFF6F9FF)
        }
        val frostFactor = (
            surfaceOpacityPercent.coerceIn(
                ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT,
                ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT
            ) / 100f
            )
        fun glassAlpha(minA: Float, maxA: Float): Float =
            (minA + (maxA - minA) * frostFactor).coerceIn(0f, 0.94f)

        val drawerGlassAlpha = if (isDark) glassAlpha(0.26f, 0.68f) else glassAlpha(0.36f, 0.76f)
        val dialogGlassAlpha = if (isDark) glassAlpha(0.42f, 0.80f) else glassAlpha(0.52f, 0.86f)
        val cardElevGlassAlpha = if (isDark) glassAlpha(0.22f, 0.56f) else glassAlpha(0.34f, 0.72f)
        val cardSubtleGlassAlpha = if (isDark) glassAlpha(0.16f, 0.42f) else glassAlpha(0.26f, 0.58f)
        val folderGlassAlpha = if (isDark) glassAlpha(0.18f, 0.46f) else glassAlpha(0.28f, 0.60f)
        val pillGlassAlpha = if (isDark) glassAlpha(0.30f, 0.64f) else glassAlpha(0.44f, 0.78f)

        val primaryCont = if (isDark) {
            lerp(glassBase, primary, 0.36f).copy(alpha = glassAlpha(0.48f, 0.82f))
        } else {
            lerp(Color.White, primary, 0.22f).copy(alpha = glassAlpha(0.62f, 0.90f))
        }
        val onPrimaryCont = if (isDark) {
            lerp(primary, Color.White, 0.74f)
        } else {
            lerp(primary, Color(0xFF0F172A), 0.42f)
        }
        return LauncherPalette(
            isDark = isDark,
            isTransparentTheme = true,
            homeUsesDarkText = homeUsesDarkText,
            extractedWallpaperColors = extractedWallpaperColors,
            primary = primary,
            onPrimary = contrastingOnColor(primary),
            primaryContainer = primaryCont,
            onPrimaryContainer = onPrimaryCont,
            secondary = secondary,
            tertiary = tertiary,
            danger = if (isDark) Color(0xFFFCA5A5) else Color(0xFFDC2626),
            dangerContainer = Color(0xDDDC2626),
            warning = if (isDark) Color(0xFFFDE68A) else Color(0xFFB45309),
            warningContainer = if (isDark) Color(0x40D97706) else Color(0x38F59E0B),
            scrimOverlayLight = if (isDark) Color(0x38000000) else Color(0x240F172A),
            homeScrimTop = if (homeUsesDarkText) Color(0x18FFFFFF) else Color(0x3A000000),
            homeScrimCenter = Color.Transparent,
            homeScrimBottom = if (homeUsesDarkText) Color(0x14FFFFFF) else Color(0x30000000),
            drawerBackground = glassBase.copy(alpha = drawerGlassAlpha),
            dialogSurface = glassBase.copy(alpha = dialogGlassAlpha),
            cardSurface = Color.Transparent,
            cardSurfaceElevated = glassBase.copy(alpha = cardElevGlassAlpha),
            cardSurfaceSubtle = glassBase.copy(alpha = cardSubtleGlassAlpha),
            mediaRowSurface = lerp(glassBase, primary, if (isDark) 0.16f else 0.12f)
                .copy(alpha = (cardElevGlassAlpha + 0.08f).coerceAtMost(0.84f)),
            outgoingBubbleSurface = primaryCont.copy(alpha = (cardElevGlassAlpha + 0.24f).coerceIn(0.65f, 0.92f)),
            outgoingBubbleBorder = primary.copy(alpha = 0.50f),
            textPrimary = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A),
            textSecondary = if (isDark) Color(0xFFE2E8F0) else Color(0xFF1E293B),
            textMuted = if (isDark) Color(0xFFCBD5E1) else Color(0xFF334155),
            textHint = if (isDark) Color(0xFF94A3B8) else Color(0xFF475569),
            homeTextPrimary = if (homeUsesDarkText) Color(0xFF0F172A) else Color.White,
            homeTextMuted = if (homeUsesDarkText) Color(0xB80F172A) else Color(0xCCFFFFFF),
            homeTextShadow = if (homeUsesDarkText) Color(0xCCFFFFFF) else Color(0xD9000000),
            homeDotActive = if (homeUsesDarkText) Color(0xFF0F172A) else Color.White,
            homeDotInactive = if (homeUsesDarkText) Color(0x550F172A) else Color(0x70FFFFFF),
            borderSubtle = if (isDark) Color(0x42FFFFFF) else Color(0x88FFFFFF),
            borderStrong = if (isDark) Color(0x6EFFFFFF) else Color(0xC8FFFFFF),
            divider = if (isDark) Color(0x2EFFFFFF) else Color(0x280F172A),
            folderIconSurface = glassBase.copy(alpha = folderGlassAlpha),
            folderIconBorder = if (isDark) Color(0x4DFFFFFF) else Color(0x99FFFFFF),
            widgetIdleSurface = Color.Transparent,
            widgetIdleBorder = Color.Transparent,
            pillBackground = glassBase.copy(alpha = pillGlassAlpha)
        )
    }

    val surfaceBase = if (isAmoled) Color.Black else scheme.surface
    val surfaceElev = when {
        isAmoled -> Color(0xFF0C0E13)
        isDark -> lerp(scheme.surface, scheme.surfaceVariant, 0.72f)
        else -> lerp(scheme.surface, Color.White, 0.72f)
    }
    val surfaceSubtle = when {
        isAmoled -> Color(0xFF14171F)
        isDark -> lerp(scheme.surface, scheme.surfaceVariant, 0.50f)
        else -> lerp(scheme.surface, scheme.surfaceVariant, 0.55f)
    }
    val onSurf = scheme.onSurface

    val cardAlpha = scaleSurfaceAlpha(if (isAmoled) 0.84f else if (isDark) 0.74f else 0.88f, surfaceOpacityPercent, minAlpha = 0f)
    val elevAlpha = scaleSurfaceAlpha(if (isAmoled) 0.90f else if (isDark) 0.84f else 0.95f, surfaceOpacityPercent, minAlpha = 0.28f)
    val subtleAlpha = scaleSurfaceAlpha(if (isAmoled) 0.78f else if (isDark) 0.58f else 0.82f, surfaceOpacityPercent, minAlpha = 0.22f)
    val drawerAlpha = scaleSurfaceAlpha(if (isAmoled) 0.96f else if (isDark) 0.91f else 0.93f, surfaceOpacityPercent, minAlpha = 0.62f)
    val dialogAlpha = scaleSurfaceAlpha(if (isAmoled) 0.98f else if (isDark) 0.96f else 0.98f, surfaceOpacityPercent, minAlpha = 0.86f)
    val folderAlpha = scaleSurfaceAlpha(if (isAmoled) 0.72f else if (isDark) 0.56f else 0.82f, surfaceOpacityPercent, minAlpha = 0.20f)

    val mediaBase = lerp(surfaceElev, scheme.primaryContainer, if (isDark) 0.42f else 0.58f)

    return LauncherPalette(
        isDark = isDark,
        isTransparentTheme = false,
        homeUsesDarkText = homeUsesDarkText,
        extractedWallpaperColors = extractedWallpaperColors,
        primary = scheme.primary,
        onPrimary = scheme.onPrimary,
        primaryContainer = if (isDark) scheme.primaryContainer.copy(alpha = 0.82f) else scheme.primaryContainer,
        onPrimaryContainer = scheme.onPrimaryContainer,
        secondary = scheme.secondary,
        tertiary = scheme.tertiary,
        danger = if (isDark) Color(0xFFFCA5A5) else Color(0xFFDC2626),
        dangerContainer = Color(0xDDDC2626),
        warning = if (isDark) Color(0xFFFDE68A) else Color(0xFFB45309),
        warningContainer = if (isDark) Color(0x33D97706) else Color(0x33F59E0B),
        scrimOverlayLight = if (isDark) Color(0x55000000) else Color(0x400F172A),
        homeScrimTop = when {
            isDark -> Color(0x52000000)
            homeUsesDarkText -> Color(0x22FFFFFF)
            else -> Color(0x36000000)
        },
        homeScrimCenter = when {
            isDark -> Color(0x16000000)
            homeUsesDarkText -> Color(0x06FFFFFF)
            else -> Color(0x10000000)
        },
        homeScrimBottom = when {
            isDark -> Color(0x48000000)
            homeUsesDarkText -> Color(0x1CFFFFFF)
            else -> Color(0x2E000000)
        },
        drawerBackground = surfaceBase.copy(alpha = drawerAlpha),
        dialogSurface = surfaceBase.copy(alpha = dialogAlpha),
        cardSurface = surfaceBase.copy(alpha = cardAlpha),
        cardSurfaceElevated = surfaceElev.copy(alpha = elevAlpha),
        cardSurfaceSubtle = surfaceSubtle.copy(alpha = subtleAlpha),
        mediaRowSurface = mediaBase.copy(alpha = elevAlpha),
        outgoingBubbleSurface = scheme.primaryContainer.copy(alpha = if (isDark) 0.80f else 0.94f),
        outgoingBubbleBorder = scheme.primary.copy(alpha = 0.45f),
        textPrimary = onSurf,
        textSecondary = onSurf.copy(alpha = if (isDark) 0.84f else 0.78f),
        textMuted = onSurf.copy(alpha = if (isDark) 0.64f else 0.60f),
        textHint = onSurf.copy(alpha = if (isDark) 0.48f else 0.48f),
        homeTextPrimary = if (!isDark && homeUsesDarkText) Color(0xFF0F172A) else Color.White,
        homeTextMuted = if (!isDark && homeUsesDarkText) Color(0x990F172A) else Color(0xB3FFFFFF),
        homeTextShadow = if (!isDark && homeUsesDarkText) Color(0x55FFFFFF) else Color(0xAA000000),
        homeDotActive = if (!isDark && homeUsesDarkText) Color(0xFF0F172A) else Color.White,
        homeDotInactive = if (!isDark && homeUsesDarkText) Color(0x4D0F172A) else Color(0x66FFFFFF),
        borderSubtle = onSurf.copy(alpha = if (isAmoled) 0.19f else if (isDark) 0.15f else 0.12f),
        borderStrong = onSurf.copy(alpha = if (isAmoled) 0.36f else if (isDark) 0.32f else 0.26f),
        divider = onSurf.copy(alpha = if (isAmoled) 0.15f else if (isDark) 0.12f else 0.10f),
        folderIconSurface = surfaceBase.copy(alpha = folderAlpha),
        folderIconBorder = onSurf.copy(alpha = if (isAmoled) 0.28f else if (isDark) 0.24f else 0.20f),
        widgetIdleSurface = Color.Transparent,
        widgetIdleBorder = Color.Transparent,
        pillBackground = scheme.primary.copy(alpha = if (isDark) 0.22f else 0.14f)
    )
}

/**
 * Builds a complete Material 3 [ColorScheme] directly from [WallpaperManager.getWallpaperColors].
 * Works across all Android 8.1+ devices — including Android 12+ OEM skins where OS Material You
 * dynamic color does not automatically update with the wallpaper.
 */
private fun buildDirectWallpaperColorScheme(
    wallpaperColors: WallpaperColors?,
    isDark: Boolean
): ColorScheme {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1 || wallpaperColors == null) {
        return if (isDark) ClassicDarkColorScheme else ClassicLightColorScheme
    }
    val rawPrimaryArgb = wallpaperColors.primaryColor.toArgb()
    val rawSecondaryArgb = wallpaperColors.secondaryColor?.toArgb()
    val rawTertiaryArgb = wallpaperColors.tertiaryColor?.toArgb()

    val primary = tuneWallpaperAccentColor(rawPrimaryArgb, isDark = isDark)
    val secondary = if (rawSecondaryArgb != null && rawSecondaryArgb != rawPrimaryArgb) {
        tuneWallpaperAccentColor(rawSecondaryArgb, isDark = isDark)
    } else {
        tuneWallpaperAccentColor(rawPrimaryArgb, isDark = isDark, hueShiftDegrees = 32f)
    }
    val tertiary = if (rawTertiaryArgb != null && rawTertiaryArgb != rawPrimaryArgb && rawTertiaryArgb != rawSecondaryArgb) {
        tuneWallpaperAccentColor(rawTertiaryArgb, isDark = isDark)
    } else {
        tuneWallpaperAccentColor(rawSecondaryArgb ?: rawPrimaryArgb, isDark = isDark, hueShiftDegrees = -36f)
    }

    val tintSeed = Color(rawPrimaryArgb)

    return if (isDark) {
        val surface = lerp(Color(0xFF0B0E14), tintSeed, 0.13f)
        val surfaceVariant = lerp(Color(0xFF171D28), tintSeed, 0.20f)
        val primaryContainer = lerp(surface, primary, 0.32f)
        darkColorScheme(
            primary = primary,
            onPrimary = contrastingOnColor(primary),
            primaryContainer = primaryContainer,
            onPrimaryContainer = lerp(primary, Color.White, 0.70f),
            secondary = secondary,
            onSecondary = contrastingOnColor(secondary),
            tertiary = tertiary,
            surface = surface,
            onSurface = Color(0xFFF6F8FC),
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = Color(0xFFD6DEEC),
            background = lerp(Color(0xFF07090D), tintSeed, 0.10f),
            onBackground = Color(0xFFF6F8FC),
            outline = Color(0x40FFFFFF),
            error = Color(0xFFFCA5A5),
            errorContainer = Color(0xFF7F1D1D)
        )
    } else {
        val surface = lerp(Color(0xFFF8F9FC), tintSeed, 0.08f)
        val surfaceVariant = lerp(Color(0xFFE8EDF5), tintSeed, 0.15f)
        val primaryContainer = lerp(Color.White, primary, 0.18f)
        lightColorScheme(
            primary = primary,
            onPrimary = contrastingOnColor(primary),
            primaryContainer = primaryContainer,
            onPrimaryContainer = lerp(primary, Color(0xFF0F172A), 0.42f),
            secondary = secondary,
            onSecondary = contrastingOnColor(secondary),
            tertiary = tertiary,
            surface = surface,
            onSurface = Color(0xFF0F172A),
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = Color(0xFF334155),
            background = lerp(Color(0xFFF2F4F8), tintSeed, 0.06f),
            onBackground = Color(0xFF0F172A),
            outline = Color(0x2E0F172A),
            error = Color(0xFFDC2626),
            errorContainer = Color(0xFFFEE2E2)
        )
    }
}

private fun readWallpaperColors(context: Context): WallpaperColors? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return null
    return runCatching {
        WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
    }.getOrNull()
}

private fun doesWallpaperSupportDarkText(wallpaperColors: WallpaperColors?): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1 || wallpaperColors == null) return false
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val hints = wallpaperColors.colorHints
        if ((hints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0) return true
        if ((hints and WallpaperColors.HINT_SUPPORTS_DARK_THEME) != 0) return false
    }
    val argb = wallpaperColors.primaryColor.toArgb()
    val r = AndroidColor.red(argb)
    val g = AndroidColor.green(argb)
    val b = AndroidColor.blue(argb)
    val luminance = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
    return luminance > 0.72
}

val LocalWallpaperChangeTick = staticCompositionLocalOf { 0 }

val LocalLauncherPalette = staticCompositionLocalOf {
    buildPaletteFromColorScheme(
        scheme = ClassicDarkColorScheme,
        isDark = true,
        isAmoled = false,
        homeUsesDarkText = false,
        surfaceOpacityPercent = ThemeAppearanceConfig.DEFAULT_SURFACE_OPACITY_PERCENT,
        extractedWallpaperColors = emptyList()
    )
}

@Composable
fun MinimalLauncherTheme(
    themeMode: ThemeModeOption = ThemeModeOption.DARK,
    wallpaperVariant: WallpaperThemeVariant = WallpaperThemeVariant.SYSTEM,
    wallpaperColorSource: WallpaperColorSource = WallpaperColorSource.DIRECT,
    themeAccent: ThemeAccentOption = ThemeAccentOption.AUTO,
    surfaceOpacityPercent: Int = ThemeAppearanceConfig.DEFAULT_SURFACE_OPACITY_PERCENT,
    refreshTick: Int = 0,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    var wallpaperTick by remember { mutableIntStateOf(0) }

    DisposableEffect(context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            val wm = runCatching { WallpaperManager.getInstance(context) }.getOrNull()
            val listener = WallpaperManager.OnColorsChangedListener { _, which ->
                if ((which and WallpaperManager.FLAG_SYSTEM) != 0) {
                    wallpaperTick++
                }
            }
            if (wm != null) {
                runCatching {
                    wm.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper()))
                }
            }
            onDispose {
                if (wm != null) {
                    runCatching { wm.removeOnColorsChangedListener(listener) }
                }
            }
        } else {
            onDispose {}
        }
    }

    val isAmoled = themeMode == ThemeModeOption.AMOLED
    val isTransparentTheme = themeMode == ThemeModeOption.TRANSPARENT
    val isWallpaperMode = themeMode == ThemeModeOption.WALLPAPER
    val wallpaperColors = remember(context, wallpaperTick) {
        readWallpaperColors(context)
    }
    val extractedSwatches = remember(wallpaperColors) {
        extractWallpaperSwatchList(wallpaperColors)
    }
    val wallpaperIsBright = remember(wallpaperColors) {
        doesWallpaperSupportDarkText(wallpaperColors)
    }
    val isDark = when (themeMode) {
        ThemeModeOption.DARK, ThemeModeOption.AMOLED -> true
        ThemeModeOption.LIGHT -> false
        ThemeModeOption.SYSTEM -> systemDark
        ThemeModeOption.WALLPAPER -> when (wallpaperVariant) {
            WallpaperThemeVariant.SYSTEM -> systemDark
            WallpaperThemeVariant.LIGHT -> false
            WallpaperThemeVariant.DARK -> true
        }
        ThemeModeOption.TRANSPARENT -> when (wallpaperVariant) {
            WallpaperThemeVariant.SYSTEM -> systemDark
            WallpaperThemeVariant.LIGHT -> false
            WallpaperThemeVariant.DARK -> true
        }
    }
    // Icon labels directly over wallpaper only switch to dark text when the wallpaper itself is genuinely bright.
    // This prevents unreadable dark icon labels in Transparent Light mode over dark or colorful wallpapers.
    val homeUsesDarkText = remember(isDark, isTransparentTheme, wallpaperIsBright) {
        if (isTransparentTheme) {
            wallpaperIsBright
        } else {
            !isDark && wallpaperIsBright
        }
    }

    val colorScheme = remember(
        isDark,
        isAmoled,
        isWallpaperMode,
        wallpaperColorSource,
        themeAccent,
        wallpaperTick,
        refreshTick,
        wallpaperColors
    ) {
        val base = when {
            isWallpaperMode &&
                wallpaperColorSource == WallpaperColorSource.MATERIAL_YOU &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
            isWallpaperMode -> buildDirectWallpaperColorScheme(wallpaperColors, isDark)
            isAmoled -> AmoledDarkColorScheme
            isDark -> ClassicDarkColorScheme
            else -> ClassicLightColorScheme
        }
        applyAccentOverride(
            base = base,
            accent = themeAccent,
            isDark = isDark,
            wallpaperColors = wallpaperColors
        )
    }

    val palette = remember(
        colorScheme,
        isDark,
        isAmoled,
        isTransparentTheme,
        isWallpaperMode,
        homeUsesDarkText,
        surfaceOpacityPercent,
        extractedSwatches
    ) {
        buildPaletteFromColorScheme(
            scheme = colorScheme,
            isDark = isDark,
            isAmoled = isAmoled,
            isTransparentTheme = isTransparentTheme,
            homeUsesDarkText = homeUsesDarkText,
            surfaceOpacityPercent = surfaceOpacityPercent,
            extractedWallpaperColors = extractedSwatches
        )
    }

    CompositionLocalProvider(
        LocalLauncherPalette provides palette,
        LocalWallpaperChangeTick provides wallpaperTick
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LauncherTypography,
            content = content
        )
    }
}

private fun ensureAccentContrastForSurface(
    color: Color,
    onDarkSurface: Boolean
): Color {
    val lum = relativeLuminance(color)
    return if (onDarkSurface) {
        if (lum < 0.36f) lerp(color, Color.White, 0.52f) else color
    } else {
        if (lum > 0.42f) lerp(color, Color(0xFF0F172A), 0.45f) else color
    }
}

/**
 * Applies a layered Frosted Glass finish (vertical specular sheen + top-lit luminous rim border)
 * when [LauncherPalette.isTransparentTheme] is active, and standard flat surface styling otherwise.
 */
fun Modifier.frostedGlassSurface(
    palette: LauncherPalette,
    shape: Shape,
    surfaceColor: Color = palette.dialogSurface,
    borderWidth: Dp = 1.dp,
    elevatedSheen: Boolean = false
): Modifier {
    if (!palette.isTransparentTheme) {
        return this
            .clip(shape)
            .background(surfaceColor)
            .then(
                if (borderWidth > 0.dp) {
                    Modifier.border(borderWidth, palette.borderSubtle, shape)
                } else {
                    Modifier
                }
            )
    }

    val topSheenColor = if (palette.isDark) {
        lerp(surfaceColor, Color.White, if (elevatedSheen) 0.16f else 0.10f)
            .copy(alpha = (surfaceColor.alpha + 0.08f).coerceAtMost(0.92f))
    } else {
        lerp(surfaceColor, Color.White, if (elevatedSheen) 0.42f else 0.28f)
            .copy(alpha = (surfaceColor.alpha + 0.10f).coerceAtMost(0.94f))
    }
    val bottomDepthColor = if (palette.isDark) {
        lerp(surfaceColor, Color(0xFF020617), 0.18f)
            .copy(alpha = surfaceColor.alpha)
    } else {
        lerp(surfaceColor, Color(0xFFCBD5E1), 0.12f)
            .copy(alpha = (surfaceColor.alpha - 0.04f).coerceAtLeast(0.14f))
    }
    val fillBrush = Brush.verticalGradient(
        colors = listOf(topSheenColor, surfaceColor, bottomDepthColor)
    )
    val rimBrush = if (palette.isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = if (elevatedSheen) 0.42f else 0.30f),
                Color.White.copy(alpha = 0.14f),
                Color.White.copy(alpha = 0.08f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = if (elevatedSheen) 0.88f else 0.74f),
                Color.White.copy(alpha = 0.40f),
                Color(0x280F172A)
            )
        )
    }

    return this
        .clip(shape)
        .background(fillBrush)
        .then(
            if (borderWidth > 0.dp) {
                Modifier.border(borderWidth, rimBrush, shape)
            } else {
                Modifier
            }
        )
}
