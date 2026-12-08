package com.example.minimallauncher.ui.theme

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import com.example.minimallauncher.model.ThemeModeOption
import com.example.minimallauncher.model.WallpaperThemeVariant

@Immutable
data class LauncherPalette(
    val isDark: Boolean,
    val isWallpaperBased: Boolean,
    val homeUsesDarkText: Boolean,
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
    val scrimOverlay: Color,
    val scrimOverlayLight: Color,
    val homeScrim: Color,
    val drawerBackground: Color,
    val dialogSurface: Color,
    val cardSurface: Color,
    val cardSurfaceElevated: Color,
    val cardSurfaceSubtle: Color,
    val mediaRowSurface: Color,
    val outgoingBubbleSurface: Color,
    val outgoingBubbleBorder: Color,
    val systemBarColor: Color,
    // Text & icons on themed surfaces (Drawer, Dialogs, Notification card, Menus)
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val textHint: Color,
    // Text & icons directly over Home wallpaper
    val homeTextPrimary: Color,
    val homeTextSecondary: Color,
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
    val pillBackground: Color,
    val pillActiveBackground: Color
)

private val ClassicDarkColorScheme = darkColorScheme(
    primary = Color(0xFF93C5FD),
    onPrimary = Color(0xFF0F172A),
    primaryContainer = Color(0xFF1E3A8A),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFF6EE7B7),
    onSecondary = Color(0xFF064E3B),
    tertiary = Color(0xFFFBBF24),
    surface = Color(0xFF111827),
    onSurface = Color(0xFFF9FAFB),
    surfaceVariant = Color(0xFF1F2937),
    onSurfaceVariant = Color(0xFFD1D5DB),
    background = Color(0xFF0B1120),
    onBackground = Color(0xFFF9FAFB),
    outline = Color(0x4DFFFFFF),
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
    surface = Color(0xFFF8FAFC),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF334155),
    background = Color(0xFFF1F5F9),
    onBackground = Color(0xFF0F172A),
    outline = Color(0x330F172A),
    error = Color(0xFFDC2626),
    errorContainer = Color(0xFFFEE2E2)
)

private fun buildClassicDarkPalette(homeUsesDarkText: Boolean): LauncherPalette = LauncherPalette(
    isDark = true,
    isWallpaperBased = false,
    homeUsesDarkText = homeUsesDarkText,
    primary = Color(0xFF93C5FD),
    onPrimary = Color(0xFF0F172A),
    primaryContainer = Color(0x442563EB),
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = Color(0xFF6EE7B7),
    tertiary = Color(0xFFFBBF24),
    danger = Color(0xFFFCA5A5),
    dangerContainer = Color(0xDDDC2626),
    warning = Color(0xFFFDE68A),
    warningContainer = Color(0x33D97706),
    scrimOverlay = Color(0x88000000),
    scrimOverlayLight = Color(0x55000000),
    homeScrim = Color(0x46000000),
    drawerBackground = Color(0xEB0B1120),
    dialogSurface = Color(0xF5111827),
    cardSurface = Color(0x990F172A),
    cardSurfaceElevated = Color(0xB81E293B),
    cardSurfaceSubtle = Color(0x661F2937),
    mediaRowSurface = Color(0xCC172554),
    outgoingBubbleSurface = Color(0x551D4ED8),
    outgoingBubbleBorder = Color(0x5593C5FD),
    systemBarColor = Color(0xFF0B1120),
    textPrimary = Color.White,
    textSecondary = Color(0xCCFFFFFF),
    textMuted = Color(0x99FFFFFF),
    textHint = Color(0x80FFFFFF),
    homeTextPrimary = Color.White,
    homeTextSecondary = Color(0xCCFFFFFF),
    homeTextMuted = Color(0x99FFFFFF),
    homeTextShadow = Color(0x99000000),
    homeDotActive = Color.White,
    homeDotInactive = Color(0x55FFFFFF),
    borderSubtle = Color(0x28FFFFFF),
    borderStrong = Color(0x55FFFFFF),
    divider = Color(0x22FFFFFF),
    folderIconSurface = Color(0x66111827),
    folderIconBorder = Color(0x44FFFFFF),
    widgetIdleSurface = Color(0x24000000),
    widgetIdleBorder = Color(0x22FFFFFF),
    pillBackground = Color(0x442563EB),
    pillActiveBackground = Color(0x992563EB)
)

private fun buildClassicLightPalette(homeUsesDarkText: Boolean): LauncherPalette = LauncherPalette(
    isDark = false,
    isWallpaperBased = false,
    homeUsesDarkText = homeUsesDarkText,
    primary = Color(0xFF2563EB),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = Color(0xFF059669),
    tertiary = Color(0xFFD97706),
    danger = Color(0xFFDC2626),
    dangerContainer = Color(0xDDDC2626),
    warning = Color(0xFFB45309),
    warningContainer = Color(0x33F59E0B),
    scrimOverlay = Color(0x660F172A),
    scrimOverlayLight = Color(0x400F172A),
    homeScrim = if (homeUsesDarkText) Color(0x18FFFFFF) else Color(0x24000000),
    drawerBackground = Color(0xF0F1F5F9),
    dialogSurface = Color(0xFAFFFFFF),
    cardSurface = Color(0xE8F8FAFC),
    cardSurfaceElevated = Color(0xF5FFFFFF),
    cardSurfaceSubtle = Color(0xFFE2E8F0),
    mediaRowSurface = Color(0xF0DBEAFE),
    outgoingBubbleSurface = Color(0xFFDBEAFE),
    outgoingBubbleBorder = Color(0x882563EB),
    systemBarColor = Color(0xFFF1F5F9),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF334155),
    textMuted = Color(0xFF475569),
    textHint = Color(0xFF64748B),
    homeTextPrimary = if (homeUsesDarkText) Color(0xFF0F172A) else Color.White,
    homeTextSecondary = if (homeUsesDarkText) Color(0xCC0F172A) else Color(0xDDFFFFFF),
    homeTextMuted = if (homeUsesDarkText) Color(0x990F172A) else Color(0xB3FFFFFF),
    homeTextShadow = if (homeUsesDarkText) Color(0x55FFFFFF) else Color(0xAA000000),
    homeDotActive = if (homeUsesDarkText) Color(0xFF0F172A) else Color.White,
    homeDotInactive = if (homeUsesDarkText) Color(0x4D0F172A) else Color(0x66FFFFFF),
    borderSubtle = Color(0x220F172A),
    borderStrong = Color(0x440F172A),
    divider = Color(0x1C0F172A),
    folderIconSurface = Color(0xCCF8FAFC),
    folderIconBorder = Color(0x440F172A),
    widgetIdleSurface = Color(0x33FFFFFF),
    widgetIdleBorder = Color(0x280F172A),
    pillBackground = Color(0x262563EB),
    pillActiveBackground = Color(0xFF2563EB)
)

private fun buildPaletteFromColorScheme(
    scheme: ColorScheme,
    isDark: Boolean,
    isWallpaperBased: Boolean,
    homeUsesDarkText: Boolean
): LauncherPalette {
    val surfaceBase = scheme.surface
    val surfaceElev = if (isDark) {
        lerp(scheme.surface, scheme.surfaceVariant, 0.72f)
    } else {
        lerp(scheme.surface, Color.White, 0.65f)
    }
    val surfaceSubtle = if (isDark) {
        lerp(scheme.surface, scheme.surfaceVariant, 0.50f)
    } else {
        lerp(scheme.surface, scheme.surfaceVariant, 0.55f)
    }
    val onSurf = scheme.onSurface

    return LauncherPalette(
        isDark = isDark,
        isWallpaperBased = isWallpaperBased,
        homeUsesDarkText = homeUsesDarkText,
        primary = scheme.primary,
        onPrimary = scheme.onPrimary,
        primaryContainer = if (isDark) scheme.primaryContainer.copy(alpha = 0.78f) else scheme.primaryContainer,
        onPrimaryContainer = scheme.onPrimaryContainer,
        secondary = scheme.secondary,
        tertiary = scheme.tertiary,
        danger = if (isDark) Color(0xFFFCA5A5) else Color(0xFFDC2626),
        dangerContainer = Color(0xDDDC2626),
        warning = if (isDark) Color(0xFFFDE68A) else Color(0xFFB45309),
        warningContainer = if (isDark) Color(0x33D97706) else Color(0x33F59E0B),
        scrimOverlay = if (isDark) Color(0x88000000) else Color(0x660F172A),
        scrimOverlayLight = if (isDark) Color(0x55000000) else Color(0x400F172A),
        homeScrim = when {
            isDark -> Color(0x42000000)
            homeUsesDarkText -> Color(0x18FFFFFF)
            else -> Color(0x24000000)
        },
        drawerBackground = surfaceBase.copy(alpha = if (isDark) 0.92f else 0.94f),
        dialogSurface = surfaceBase.copy(alpha = if (isDark) 0.96f else 0.98f),
        cardSurface = surfaceBase.copy(alpha = if (isDark) 0.76f else 0.91f),
        cardSurfaceElevated = surfaceElev.copy(alpha = if (isDark) 0.84f else 0.96f),
        cardSurfaceSubtle = surfaceSubtle.copy(alpha = if (isDark) 0.55f else 0.85f),
        mediaRowSurface = lerp(surfaceElev, scheme.primaryContainer, if (isDark) 0.45f else 0.65f)
            .copy(alpha = if (isDark) 0.88f else 0.95f),
        outgoingBubbleSurface = scheme.primaryContainer.copy(alpha = if (isDark) 0.75f else 0.95f),
        outgoingBubbleBorder = scheme.primary.copy(alpha = 0.45f),
        systemBarColor = surfaceBase.copy(alpha = 1f),
        textPrimary = onSurf,
        textSecondary = onSurf.copy(alpha = if (isDark) 0.82f else 0.78f),
        textMuted = onSurf.copy(alpha = if (isDark) 0.64f else 0.62f),
        textHint = onSurf.copy(alpha = if (isDark) 0.50f else 0.50f),
        homeTextPrimary = if (!isDark && homeUsesDarkText) Color(0xFF0F172A) else Color.White,
        homeTextSecondary = if (!isDark && homeUsesDarkText) Color(0xCC0F172A) else Color(0xDDFFFFFF),
        homeTextMuted = if (!isDark && homeUsesDarkText) Color(0x990F172A) else Color(0xB3FFFFFF),
        homeTextShadow = if (!isDark && homeUsesDarkText) Color(0x55FFFFFF) else Color(0xAA000000),
        homeDotActive = if (!isDark && homeUsesDarkText) Color(0xFF0F172A) else Color.White,
        homeDotInactive = if (!isDark && homeUsesDarkText) Color(0x4D0F172A) else Color(0x66FFFFFF),
        borderSubtle = onSurf.copy(alpha = if (isDark) 0.16f else 0.14f),
        borderStrong = onSurf.copy(alpha = if (isDark) 0.34f else 0.28f),
        divider = onSurf.copy(alpha = if (isDark) 0.13f else 0.11f),
        folderIconSurface = surfaceBase.copy(alpha = if (isDark) 0.55f else 0.82f),
        folderIconBorder = onSurf.copy(alpha = if (isDark) 0.28f else 0.22f),
        widgetIdleSurface = if (isDark) Color(0x24000000) else Color(0x33FFFFFF),
        widgetIdleBorder = onSurf.copy(alpha = if (isDark) 0.14f else 0.16f),
        pillBackground = scheme.primary.copy(alpha = if (isDark) 0.26f else 0.16f),
        pillActiveBackground = scheme.primary.copy(alpha = if (isDark) 0.65f else 1f)
    )
}

private fun buildLegacyWallpaperColorScheme(
    wallpaperColors: WallpaperColors?,
    isDark: Boolean
): ColorScheme {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1 || wallpaperColors == null) {
        return if (isDark) ClassicDarkColorScheme else ClassicLightColorScheme
    }
    val rawPrimary = Color(wallpaperColors.primaryColor.toArgb())
    val rawSecondary = wallpaperColors.secondaryColor?.let { Color(it.toArgb()) } ?: rawPrimary
    val rawTertiary = wallpaperColors.tertiaryColor?.let { Color(it.toArgb()) } ?: rawSecondary

    return if (isDark) {
        val primary = lerp(rawPrimary, Color.White, 0.38f)
        val secondary = lerp(rawSecondary, Color.White, 0.42f)
        val surface = lerp(Color(0xFF0E1117), rawPrimary, 0.12f)
        val surfaceVariant = lerp(Color(0xFF1B2230), rawPrimary, 0.18f)
        val primaryContainer = lerp(Color(0xFF1E293B), rawPrimary, 0.45f)
        darkColorScheme(
            primary = primary,
            onPrimary = Color(0xFF0F172A),
            primaryContainer = primaryContainer,
            onPrimaryContainer = Color(0xFFF8FAFC),
            secondary = secondary,
            onSecondary = Color(0xFF0F172A),
            tertiary = lerp(rawTertiary, Color.White, 0.45f),
            surface = surface,
            onSurface = Color(0xFFF8FAFC),
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = Color(0xFFDCE2EC),
            background = surface,
            onBackground = Color(0xFFF8FAFC),
            outline = Color(0x4DFFFFFF),
            error = Color(0xFFFCA5A5),
            errorContainer = Color(0xFF7F1D1D)
        )
    } else {
        val primary = lerp(rawPrimary, Color(0xFF0F172A), 0.28f)
        val secondary = lerp(rawSecondary, Color(0xFF0F172A), 0.25f)
        val surface = lerp(Color(0xFFF9FAFB), rawPrimary, 0.08f)
        val surfaceVariant = lerp(Color(0xFFE8EDF3), rawPrimary, 0.14f)
        val primaryContainer = lerp(Color.White, rawPrimary, 0.22f)
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primaryContainer,
            onPrimaryContainer = Color(0xFF0F172A),
            secondary = secondary,
            onSecondary = Color.White,
            tertiary = lerp(rawTertiary, Color(0xFF0F172A), 0.25f),
            surface = surface,
            onSurface = Color(0xFF0F172A),
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = Color(0xFF334155),
            background = surface,
            onBackground = Color(0xFF0F172A),
            outline = Color(0x330F172A),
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
        return (wallpaperColors.colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0
    }
    val argb = wallpaperColors.primaryColor.toArgb()
    val r = android.graphics.Color.red(argb)
    val g = android.graphics.Color.green(argb)
    val b = android.graphics.Color.blue(argb)
    val luminance = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
    return luminance > 0.72
}

val LocalLauncherPalette = staticCompositionLocalOf { buildClassicDarkPalette(homeUsesDarkText = false) }

@Composable
fun MinimalLauncherTheme(
    themeMode: ThemeModeOption = ThemeModeOption.DARK,
    wallpaperVariant: WallpaperThemeVariant = WallpaperThemeVariant.SYSTEM,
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

    val isDark = when (themeMode) {
        ThemeModeOption.DARK -> true
        ThemeModeOption.LIGHT -> false
        ThemeModeOption.SYSTEM -> systemDark
        ThemeModeOption.WALLPAPER -> when (wallpaperVariant) {
            WallpaperThemeVariant.SYSTEM -> systemDark
            WallpaperThemeVariant.LIGHT -> false
            WallpaperThemeVariant.DARK -> true
        }
    }

    val isWallpaperMode = themeMode == ThemeModeOption.WALLPAPER
    val wallpaperColors = remember(context, wallpaperTick) {
        readWallpaperColors(context)
    }
    val homeUsesDarkText = remember(isDark, wallpaperColors) {
        !isDark && doesWallpaperSupportDarkText(wallpaperColors)
    }

    val colorScheme = remember(isDark, isWallpaperMode, wallpaperTick, wallpaperColors) {
        when {
            isWallpaperMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
            isWallpaperMode -> buildLegacyWallpaperColorScheme(wallpaperColors, isDark)
            isDark -> ClassicDarkColorScheme
            else -> ClassicLightColorScheme
        }
    }

    val palette = remember(colorScheme, isDark, isWallpaperMode, homeUsesDarkText) {
        if (isWallpaperMode) {
            buildPaletteFromColorScheme(
                scheme = colorScheme,
                isDark = isDark,
                isWallpaperBased = true,
                homeUsesDarkText = homeUsesDarkText
            )
        } else if (isDark) {
            buildClassicDarkPalette(homeUsesDarkText = false)
        } else {
            buildClassicLightPalette(homeUsesDarkText = homeUsesDarkText)
        }
    }

    CompositionLocalProvider(LocalLauncherPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
