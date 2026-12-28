package com.anu.launcher.ui.theme
import com.anu.launcher.core.runQuietly

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers

import androidx.compose.ui.platform.LocalWindowInfo
import android.app.WallpaperManager
import android.os.Build
import android.provider.Settings
import android.database.ContentObserver
import android.text.format.DateFormat
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anu.launcher.model.HomeTextColorMode
import com.anu.launcher.model.ThemeAccentOption
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.LauncherSurfaceColorOverrides
import com.anu.launcher.model.ThemeColorOverrides
import com.anu.launcher.model.ThemeContrastOption
import com.anu.launcher.model.ThemeSurfaceTintOption
import com.anu.launcher.model.ThemeMotionStyleOption
import com.anu.launcher.model.ThemeFontStyleOption
import com.anu.launcher.model.ThemeModeAdjustments
import com.anu.launcher.model.ThemeModeOption
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import com.anu.launcher.model.ThemeSchemeStyleOption
import com.anu.launcher.core.SharedMainHandler
import android.content.Context
import androidx.compose.ui.unit.IntSize

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun buildLauncherShapes(cornerRadiusDp: Int): Shapes {
    val r = cornerRadiusDp.coerceIn(
        NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
    )
    return Shapes(
        extraSmall = RoundedCornerShape((r * 0.36f).roundToInt().dp),
        small = RoundedCornerShape((r * 0.55f).roundToInt().dp),
        medium = RoundedCornerShape((r * 0.78f).roundToInt().dp),
        large = RoundedCornerShape(r.dp),
        extraLarge = RoundedCornerShape((r * 1.18f).roundToInt().coerceAtMost(32).dp),
        largeIncreased = RoundedCornerShape((r * 1.10f).roundToInt().coerceAtMost(28).dp),
        extraLargeIncreased = RoundedCornerShape((r * 1.35f).roundToInt().coerceAtMost(36).dp),
        extraExtraLarge = RoundedCornerShape((r * 1.65f).roundToInt().coerceAtMost(44).dp)
    )
}

fun fontFamilyForStyle(style: ThemeFontStyleOption): FontFamily = when (style) {
    ThemeFontStyleOption.SYSTEM -> FontFamily.Default
    ThemeFontStyleOption.SANS -> FontFamily.SansSerif
    ThemeFontStyleOption.SERIF -> FontFamily.Serif
    ThemeFontStyleOption.MONO -> FontFamily.Monospace
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun buildLauncherTypography(fontStyle: ThemeFontStyleOption): Typography {
    val family = fontFamilyForStyle(fontStyle)
    val displayLarge = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Light,
        fontSize = 61.5.sp,
        lineHeight = 68.sp,
        letterSpacing = (-1.4).sp,
        fontFeatureSettings = "tnum"
    )
    val displayMedium = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Normal,
        fontSize = 48.5.sp,
        lineHeight = 55.sp,
        letterSpacing = (-0.8).sp,
        fontFeatureSettings = "tnum"
    )
    val displaySmall = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Normal,
        fontSize = 37.5.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.4).sp
    )
    val headlineLarge = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.SemiBold,
        fontSize = 33.sp,
        lineHeight = 39.5.sp,
        letterSpacing = (-0.4).sp
    )
    val headlineMedium = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.5.sp,
        lineHeight = 35.sp,
        letterSpacing = (-0.35).sp
    )
    val headlineSmall = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 31.sp,
        letterSpacing = (-0.35).sp
    )
    val titleLarge = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 27.5.sp,
        letterSpacing = (-0.25).sp
    )
    val titleMedium = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.5.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.15).sp
    )
    val titleSmall = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Medium,
        fontSize = 15.5.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.sp
    )
    val bodyLarge = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Normal,
        fontSize = 16.5.sp,
        lineHeight = 23.sp,
        letterSpacing = 0.1.sp
    )
    val bodyMedium = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Normal,
        fontSize = 15.5.sp,
        lineHeight = 21.5.sp,
        letterSpacing = 0.1.sp
    )
    val bodySmall = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Normal,
        fontSize = 13.75.sp,
        lineHeight = 18.5.sp,
        letterSpacing = 0.15.sp
    )
    val labelLarge = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    )
    val labelMedium = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 17.5.sp,
        letterSpacing = 0.2.sp
    )
    val labelSmall = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 15.5.sp,
        letterSpacing = 0.25.sp
    )
    return Typography(
        displayLarge = displayLarge,
        displayMedium = displayMedium,
        displaySmall = displaySmall,
        headlineLarge = headlineLarge,
        headlineMedium = headlineMedium,
        headlineSmall = headlineSmall,
        titleLarge = titleLarge,
        titleMedium = titleMedium,
        titleSmall = titleSmall,
        bodyLarge = bodyLarge,
        bodyMedium = bodyMedium,
        bodySmall = bodySmall,
        labelLarge = labelLarge,
        labelMedium = labelMedium,
        labelSmall = labelSmall,
        displayLargeEmphasized = displayLarge.copy(fontWeight = FontWeight.Medium),
        displayMediumEmphasized = displayMedium.copy(fontWeight = FontWeight.SemiBold),
        displaySmallEmphasized = displaySmall.copy(fontWeight = FontWeight.SemiBold),
        headlineLargeEmphasized = headlineLarge.copy(fontWeight = FontWeight.Bold),
        headlineMediumEmphasized = headlineMedium.copy(fontWeight = FontWeight.Bold),
        headlineSmallEmphasized = headlineSmall.copy(fontWeight = FontWeight.Bold),
        titleLargeEmphasized = titleLarge.copy(fontWeight = FontWeight.Bold),
        titleMediumEmphasized = titleMedium.copy(fontWeight = FontWeight.Bold),
        titleSmallEmphasized = titleSmall.copy(fontWeight = FontWeight.SemiBold),
        bodyLargeEmphasized = bodyLarge.copy(fontWeight = FontWeight.Medium),
        bodyMediumEmphasized = bodyMedium.copy(fontWeight = FontWeight.Medium),
        bodySmallEmphasized = bodySmall.copy(fontWeight = FontWeight.Medium),
        labelLargeEmphasized = labelLarge.copy(fontWeight = FontWeight.Bold),
        labelMediumEmphasized = labelMedium.copy(fontWeight = FontWeight.Bold),
        labelSmallEmphasized = labelSmall.copy(fontWeight = FontWeight.Bold)
    )
}

@Composable
fun rememberLauncherColorSchemeForMode(
    isDark: Boolean,
    useAmoledInDarkMode: Boolean,
    isTransparentTheme: Boolean,
    themeAccent: ThemeAccentOption,
    themeSchemeStyle: ThemeSchemeStyleOption,
    customAccentColorArgb: Int,
    wallpaperSwatchIndex: Int,
    themeContrast: ThemeContrastOption,
    themeSurfaceTint: ThemeSurfaceTintOption,
    extractedSwatches: List<Color>,
    wallpaperTick: Int = 0,
    themeRefreshTick: Int = 0
): ColorScheme {
    val context = LocalContext.current
    val isAmoled = isDark && useAmoledInDarkMode
    return remember(
        context,
        isDark,
        isAmoled,
        isTransparentTheme,
        themeAccent,
        themeSchemeStyle,
        customAccentColorArgb,
        wallpaperSwatchIndex,
        themeContrast,
        themeSurfaceTint,
        wallpaperTick,
        themeRefreshTick,
        extractedSwatches
    ) {
        if (
            themeAccent == ThemeAccentOption.MATERIAL_YOU &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        ) {
            val dynamicBase = if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            if (themeSchemeStyle == ThemeSchemeStyleOption.TONAL_SPOT) {
                tuneDynamicColorScheme(
                    base = dynamicBase,
                    isDark = isDark,
                    isAmoled = isAmoled,
                    contrast = themeContrast,
                    surfaceTint = themeSurfaceTint
                )
            } else {
                val dynamicSeeds = TonalSeeds(
                    primary = dynamicBase.primary,
                    secondaryOverride = dynamicBase.secondary,
                    tertiaryOverride = dynamicBase.tertiary,
                    neutralTint = dynamicBase.primary,
                    isMonochrome = ColorMath.toOklch(dynamicBase.primary).c < 0.02f
                )
                buildTonalColorScheme(
                    seeds = dynamicSeeds,
                    isDark = isDark,
                    isAmoled = isAmoled,
                    contrast = themeContrast,
                    surfaceTint = themeSurfaceTint,
                    schemeStyle = themeSchemeStyle
                )
            }
        } else {
            val seeds = resolveSeedsForConfig(
                accent = themeAccent,
                customAccentColorArgb = customAccentColorArgb,
                wallpaperSwatchIndex = wallpaperSwatchIndex,
                isTransparentMode = isTransparentTheme,
                isDark = isDark,
                wallpaperSwatches = extractedSwatches
            )
            buildTonalColorScheme(
                seeds = seeds,
                isDark = isDark,
                isAmoled = isAmoled,
                contrast = themeContrast,
                surfaceTint = themeSurfaceTint,
                schemeStyle = themeSchemeStyle
            )
        }
    }
}

@Composable
fun rememberLauncherHomePaletteForMode(
    isDark: Boolean,
    transparentSurfaces: Boolean,
    useAmoledInDarkMode: Boolean,
    themeAccent: ThemeAccentOption,
    themeSchemeStyle: ThemeSchemeStyleOption,
    customAccentColorArgb: Int,
    wallpaperSwatchIndex: Int,
    themeContrast: ThemeContrastOption,
    themeSurfaceTint: ThemeSurfaceTintOption,
    surfaceOpacityPercent: Int,
    extractedSwatches: List<Color>,
    wallpaperIsBright: Boolean,
    colorOverrides: ThemeColorOverrides,
    primaryTextOpacityPercent: Int? = null,
    secondaryTextOpacityPercent: Int? = null,
    homeTextOpacityPercent: Int? = null,
    homeTextColorMode: HomeTextColorMode = HomeTextColorMode.AUTO,
    homeTextShadowStrengthPercent: Int? = null,
    wallpaperTick: Int = 0,
    themeRefreshTick: Int = 0
): LauncherPalette {
    val baseColorScheme = rememberLauncherColorSchemeForMode(
        isDark = isDark,
        useAmoledInDarkMode = useAmoledInDarkMode,
        isTransparentTheme = transparentSurfaces,
        themeAccent = themeAccent,
        themeSchemeStyle = themeSchemeStyle,
        customAccentColorArgb = customAccentColorArgb,
        wallpaperSwatchIndex = wallpaperSwatchIndex,
        themeContrast = themeContrast,
        themeSurfaceTint = themeSurfaceTint,
        extractedSwatches = extractedSwatches,
        wallpaperTick = wallpaperTick,
        themeRefreshTick = themeRefreshTick
    )
    val tuned = remember(baseColorScheme, colorOverrides.seedAdjustments, isDark, themeContrast) {
        applyRoleSeedAdjustmentsToColorScheme(
            scheme = baseColorScheme,
            colorOverrides = colorOverrides,
            isDark = isDark,
            contrast = themeContrast
        )
    }
    val isAmoled = isDark && useAmoledInDarkMode
    val homeUsesDarkText = !isDark && wallpaperIsBright
    val preferWallpaperGlassTint = themeAccent == ThemeAccentOption.WALLPAPER
    return remember(
        tuned,
        isDark,
        isAmoled,
        transparentSurfaces,
        homeUsesDarkText,
        wallpaperIsBright,
        surfaceOpacityPercent,
        themeContrast,
        themeSurfaceTint,
        preferWallpaperGlassTint,
        wallpaperSwatchIndex,
        extractedSwatches,
        colorOverrides,
        primaryTextOpacityPercent,
        secondaryTextOpacityPercent,
        homeTextOpacityPercent,
        homeTextColorMode,
        homeTextShadowStrengthPercent
    ) {
        buildPaletteFromColorScheme(
            scheme = tuned.scheme,
            isDark = isDark,
            isAmoled = isAmoled,
            isTransparentTheme = transparentSurfaces,
            homeUsesDarkText = homeUsesDarkText,
            wallpaperIsBright = wallpaperIsBright,
            surfaceOpacityPercent = surfaceOpacityPercent,
            contrast = themeContrast,
            surfaceTint = themeSurfaceTint,
            preferWallpaperGlassTint = preferWallpaperGlassTint,
            selectedWallpaperSwatchIndex = wallpaperSwatchIndex,
            extractedWallpaperColors = extractedSwatches,
            colorOverrides = colorOverrides,
            primaryTextOpacityPercent = primaryTextOpacityPercent,
            secondaryTextOpacityPercent = secondaryTextOpacityPercent,
            homeTextOpacityPercent = homeTextOpacityPercent,
            homeTextColorMode = homeTextColorMode,
            homeTextShadowStrengthPercent = homeTextShadowStrengthPercent,
            keyPrimarySeedOverride = tuned.primarySeed,
            keySecondarySeedOverride = tuned.secondarySeed,
            keyTertiarySeedOverride = tuned.tertiarySeed
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MinimalLauncherTheme(
    themeMode: ThemeModeOption = ThemeModeOption.DARK,
    transparentSurfaces: Boolean = false,
    useAmoledInDarkMode: Boolean = false,
    themeAccent: ThemeAccentOption = ThemeAccentOption.COBALT,
    themeSchemeStyle: ThemeSchemeStyleOption = ThemeSchemeStyleOption.TONAL_SPOT,
    customAccentColorArgb: Int = ThemeAppearanceConfig.DEFAULT_CUSTOM_ACCENT_COLOR_ARGB,
    wallpaperSwatchIndex: Int = 0,
    themeContrast: ThemeContrastOption = ThemeContrastOption.STANDARD,
    themeSurfaceTint: ThemeSurfaceTintOption = ThemeSurfaceTintOption.SUBTLE,
    themeMotionStyle: ThemeMotionStyleOption = ThemeMotionStyleOption.EXPRESSIVE,
    transitionDurationMs: Int = ThemeAppearanceConfig.DEFAULT_TRANSITION_DURATION_MS,
    themeFontStyle: ThemeFontStyleOption = ThemeFontStyleOption.SYSTEM,
    themeTextScalePercent: Int = ThemeAppearanceConfig.DEFAULT_TEXT_SCALE_PERCENT,
    surfaceOpacityPercent: Int = ThemeAppearanceConfig.DEFAULT_SURFACE_OPACITY_PERCENT,
    widgetBlurEnabled: Boolean = false,
    widgetBlurRadiusDp: Int = ThemeAppearanceConfig.DEFAULT_WIDGET_BLUR_RADIUS_DP,
    widgetBlurVibrancyPercent: Int = ThemeAppearanceConfig.DEFAULT_GLASS_VIBRANCY_PERCENT,
    widgetBlurGrainEnabled: Boolean = true,
    cornerRadiusDp: Int = NotificationWidgetConfig.DEFAULT_CORNER_RADIUS_DP,
    iconShape: IconShapeOption = IconShapeOption.SYSTEM,
    surfaceColorOverrides: LauncherSurfaceColorOverrides = LauncherSurfaceColorOverrides(),
    lightThemeAdjustments: ThemeModeAdjustments = ThemeModeAdjustments(),
    darkThemeAdjustments: ThemeModeAdjustments = ThemeModeAdjustments(),
    solidWindowBackground: Boolean = false,
    themeRefreshTick: Int = 0,
    resumeTick: Int = 0,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val baseDensity = LocalDensity.current
    val globalTextScale = themeTextScalePercent.coerceIn(
        ThemeAppearanceConfig.MIN_TEXT_SCALE_PERCENT,
        ThemeAppearanceConfig.MAX_TEXT_SCALE_PERCENT
    ) / 100f
    val rootFontScale = (baseDensity.fontScale * globalTextScale).coerceIn(0.5f, 3.0f)
    val rootDensity = remember(baseDensity.density, rootFontScale) {
        Density(density = baseDensity.density, fontScale = rootFontScale)
    }
    val containerSize = LocalWindowInfo.current.containerSize
    val systemDark = isSystemInDarkTheme()
    val wallpaperColorState = rememberWallpaperColorState(
        context = context,
        themeRefreshTick = themeRefreshTick,
        resumeTick = resumeTick,
        needQuantizedSwatches = solidWindowBackground || themeAccent == ThemeAccentOption.WALLPAPER
    )
    val wallpaperTick = wallpaperColorState.wallpaperTick
    val extractedSwatches = wallpaperColorState.extractedSwatches
    val wallpaperIsBright = wallpaperColorState.wallpaperIsBright
    val isTransparentTheme = transparentSurfaces
    val isDark = when (themeMode) {
        ThemeModeOption.DARK -> true
        ThemeModeOption.LIGHT -> false
        ThemeModeOption.SYSTEM -> systemDark
    }
    val isAmoled = isDark && useAmoledInDarkMode
    val homeUsesDarkText = remember(isDark, wallpaperIsBright) {
        !isDark && wallpaperIsBright
    }

    val activeModeAdjustments = if (isDark) darkThemeAdjustments else lightThemeAdjustments
    val activeColorOverrides = activeModeAdjustments.colorOverrides
    val activeSurfaceColorOverrides = remember(activeModeAdjustments, surfaceColorOverrides) {
        activeModeAdjustments.surfaceColorOverrides.mergedWithSharedMetrics(surfaceColorOverrides)
    }
    val effectiveSurfaceOpacityPercent = activeModeAdjustments.surfaceOpacityPercent ?: surfaceOpacityPercent
    val effectivePrimaryTextOpacityPercent = activeModeAdjustments.primaryTextOpacityPercent
    val effectiveSecondaryTextOpacityPercent = activeModeAdjustments.secondaryTextOpacityPercent
    val effectiveHomeTextOpacityPercent = activeModeAdjustments.homeTextOpacityPercent
    val effectiveHomeTextColorMode = activeModeAdjustments.homeTextColorMode
    val effectiveHomeTextShadowStrengthPercent = activeModeAdjustments.homeTextShadowStrengthPercent

    val baseColorScheme = rememberLauncherColorSchemeForMode(
        isDark = isDark,
        useAmoledInDarkMode = useAmoledInDarkMode,
        isTransparentTheme = isTransparentTheme,
        themeAccent = themeAccent,
        themeSchemeStyle = themeSchemeStyle,
        customAccentColorArgb = customAccentColorArgb,
        wallpaperSwatchIndex = wallpaperSwatchIndex,
        themeContrast = themeContrast,
        themeSurfaceTint = themeSurfaceTint,
        extractedSwatches = extractedSwatches,
        wallpaperTick = wallpaperTick,
        themeRefreshTick = themeRefreshTick
    )
    val tunedScheme = remember(baseColorScheme, activeColorOverrides.seedAdjustments, isDark, themeContrast) {
        applyRoleSeedAdjustmentsToColorScheme(
            scheme = baseColorScheme,
            colorOverrides = activeColorOverrides,
            isDark = isDark,
            contrast = themeContrast
        )
    }
    val colorScheme = tunedScheme.scheme

    val preferWallpaperGlassTint = themeAccent == ThemeAccentOption.WALLPAPER
    val homePalette = remember(
        tunedScheme,
        isDark,
        isAmoled,
        isTransparentTheme,
        homeUsesDarkText,
        wallpaperIsBright,
        effectiveSurfaceOpacityPercent,
        themeContrast,
        themeSurfaceTint,
        preferWallpaperGlassTint,
        wallpaperSwatchIndex,
        extractedSwatches,
        activeColorOverrides,
        effectivePrimaryTextOpacityPercent,
        effectiveSecondaryTextOpacityPercent,
        effectiveHomeTextOpacityPercent,
        effectiveHomeTextColorMode,
        effectiveHomeTextShadowStrengthPercent
    ) {
        buildPaletteFromColorScheme(
            scheme = colorScheme,
            isDark = isDark,
            isAmoled = isAmoled,
            isTransparentTheme = isTransparentTheme,
            homeUsesDarkText = homeUsesDarkText,
            wallpaperIsBright = wallpaperIsBright,
            surfaceOpacityPercent = effectiveSurfaceOpacityPercent,
            contrast = themeContrast,
            surfaceTint = themeSurfaceTint,
            preferWallpaperGlassTint = preferWallpaperGlassTint,
            selectedWallpaperSwatchIndex = wallpaperSwatchIndex,
            extractedWallpaperColors = extractedSwatches,
            colorOverrides = activeColorOverrides,
            primaryTextOpacityPercent = effectivePrimaryTextOpacityPercent,
            secondaryTextOpacityPercent = effectiveSecondaryTextOpacityPercent,
            homeTextOpacityPercent = effectiveHomeTextOpacityPercent,
            homeTextColorMode = effectiveHomeTextColorMode,
            homeTextShadowStrengthPercent = effectiveHomeTextShadowStrengthPercent,
            keyPrimarySeedOverride = tunedScheme.primarySeed,
            keySecondarySeedOverride = tunedScheme.secondarySeed,
            keyTertiarySeedOverride = tunedScheme.tertiarySeed
        )
    }
    val palette = remember(homePalette, solidWindowBackground) {
        if (solidWindowBackground) homePalette.toSolidSurfacePalette() else homePalette
    }

    val settingsAppCtx = remember(context) { context.applicationContext }
    var systemSettingsObserverTick by remember { mutableIntStateOf(0) }
    DisposableEffect(settingsAppCtx) {
        val resolver = settingsAppCtx.contentResolver
        val observer = object : ContentObserver(SharedMainHandler) {
            override fun onChange(selfChange: Boolean) {
                systemSettingsObserverTick++
            }
        }
        val animUri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        val timeFmtUri = Settings.System.getUriFor(Settings.System.TIME_12_24)
        val regAnim = animUri != null && runCatching {
            resolver.registerContentObserver(animUri, false, observer)
            true
        }.getOrDefault(false)
        val regTime = timeFmtUri != null && runCatching {
            resolver.registerContentObserver(timeFmtUri, false, observer)
            true
        }.getOrDefault(false)
        onDispose {
            if (regAnim || regTime) {
                runQuietly { resolver.unregisterContentObserver(observer) }
            }
        }
    }
    val systemReducedMotion = remember(settingsAppCtx, systemSettingsObserverTick, themeRefreshTick) {
        runCatching {
            Settings.Global.getFloat(settingsAppCtx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
    val is24HourFormat = remember(settingsAppCtx, systemSettingsObserverTick, themeRefreshTick) {
        DateFormat.is24HourFormat(settingsAppCtx)
    }
    val effectiveTransitionMs = if (systemReducedMotion) {
        0
    } else {
        transitionDurationMs.coerceIn(
            ThemeAppearanceConfig.MIN_TRANSITION_DURATION_MS,
            ThemeAppearanceConfig.MAX_TRANSITION_DURATION_MS
        )
    }
    val transitions = remember(effectiveTransitionMs, themeMotionStyle) {
        LauncherTransitionConfig(
            durationMs = effectiveTransitionMs,
            expressive = themeMotionStyle == ThemeMotionStyleOption.EXPRESSIVE
        )
    }
    val activeMotionScheme = remember(themeMotionStyle, systemReducedMotion, effectiveTransitionMs) {
        if (systemReducedMotion || effectiveTransitionMs == 0 || themeMotionStyle == ThemeMotionStyleOption.STANDARD) {
            MotionScheme.standard()
        } else {
            MotionScheme.expressive()
        }
    }

    val blurEnabledInSettings = widgetBlurEnabled &&
        (isTransparentTheme || effectiveSurfaceOpacityPercent < ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT)
    val (blurRenderState, widgetBlurStatus) = rememberWallpaperBlurBackdropState(
        context = context,
        widgetBlurEnabled = blurEnabledInSettings && !solidWindowBackground,
        blurEnabledInSettings = blurEnabledInSettings,
        solidWindowBackground = solidWindowBackground,
        widgetBlurRadiusDp = widgetBlurRadiusDp,
        widgetBlurVibrancyPercent = widgetBlurVibrancyPercent,
        widgetBlurGrainEnabled = widgetBlurGrainEnabled,
        wallpaperTick = wallpaperTick,
        themeRefreshTick = themeRefreshTick,
        resumeTick = resumeTick,
        containerSize = containerSize,
        transitions = transitions
    )

    val safeCornerRadiusDp = cornerRadiusDp.coerceIn(
        NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
    )
    val dynamicShapes = remember(safeCornerRadiusDp) { buildLauncherShapes(safeCornerRadiusDp) }
    val dynamicTypography = remember(themeFontStyle) { buildLauncherTypography(themeFontStyle) }
    val rootFontTextStyle = remember(themeFontStyle) { TextStyle(fontFamily = fontFamilyForStyle(themeFontStyle)) }
    val rippleConfiguration = remember(palette.primary, palette.isDark, palette.isTransparentTheme) {
        val rippleColor = if (palette.isTransparentTheme && palette.isDark) {
            ColorMath.mixOklab(Color.White, palette.primary, 0.35f)
        } else {
            palette.primary
        }
        RippleConfiguration(color = rippleColor)
    }
    val resolvedColorScheme = remember(colorScheme, palette) {
        colorScheme.withLauncherPalette(palette)
    }

    CompositionLocalProvider(
        LocalDensity provides rootDensity,
        LocalBaseFontScale provides rootFontScale,
        LocalWallpaperIsBright provides wallpaperIsBright,
        LocalIs24HourFormat provides is24HourFormat,
        LocalHomePreviewPalette provides homePalette,
        LocalLauncherPalette provides palette,
        LocalSurfaceColorOverrides provides activeSurfaceColorOverrides,
        LocalLauncherCornerRadiusDp provides safeCornerRadiusDp,
        LocalLauncherIconShape provides iconShape,
        LocalLauncherTransitions provides transitions,
        LocalRippleConfiguration provides rippleConfiguration,
        LocalWallpaperBlurRenderState provides blurRenderState,
        LocalWallpaperBlurStatus provides widgetBlurStatus
    ) {
        MaterialExpressiveTheme(
            colorScheme = resolvedColorScheme,
            motionScheme = activeMotionScheme,
            shapes = dynamicShapes,
            typography = dynamicTypography
        ) {
            ProvideTextStyle(value = rootFontTextStyle, content = content)
        }
    }
}

internal fun ColorScheme.withLauncherPalette(palette: LauncherPalette): ColorScheme {
    val baseBg = palette.dialogSurface.copy(alpha = 1f)
    val liftTarget = if (palette.isDark) Color.White else Color.Black
    val lowest = ColorMath.mixOklab(
        baseBg,
        if (palette.isDark) Color.Black else Color.White,
        if (palette.isDark) 0.14f else 0.25f
    )
    val lowBase = if (palette.isTransparentTheme) {
        ColorMath.mixOklab(baseBg, liftTarget, if (palette.isDark) 0.045f else 0.025f)
    } else {
        ColorMath.compositeOver(palette.cardSurfaceSubtle, baseBg)
    }
    val midBase = if (palette.isTransparentTheme) {
        ColorMath.mixOklab(baseBg, liftTarget, if (palette.isDark) 0.07f else 0.04f)
    } else {
        ColorMath.compositeOver(palette.cardSurface, baseBg)
    }
    val highBase = if (palette.isTransparentTheme) {
        ColorMath.mixOklab(baseBg, liftTarget, if (palette.isDark) 0.095f else 0.055f)
    } else {
        ColorMath.compositeOver(palette.cardSurfaceElevated, baseBg)
    }
    val highestBase = ColorMath.mixOklab(highBase, liftTarget, if (palette.isDark) 0.04f else 0.025f)
    return copy(
        primary = palette.primary.copy(alpha = 1f),
        onPrimary = palette.onPrimary.copy(alpha = 1f),
        primaryContainer = ColorMath.compositeOver(palette.primaryContainer, baseBg),
        onPrimaryContainer = palette.onPrimaryContainer.copy(alpha = 1f),
        secondary = palette.secondary.copy(alpha = 1f),
        onSecondary = palette.onSecondary.copy(alpha = 1f),
        secondaryContainer = ColorMath.compositeOver(palette.secondaryContainer, baseBg),
        onSecondaryContainer = palette.onSecondaryContainer.copy(alpha = 1f),
        tertiary = palette.tertiary.copy(alpha = 1f),
        onTertiary = palette.onTertiary.copy(alpha = 1f),
        tertiaryContainer = ColorMath.compositeOver(palette.tertiaryContainer, baseBg),
        onTertiaryContainer = palette.onTertiaryContainer.copy(alpha = 1f),
        error = palette.danger.copy(alpha = 1f),
        onError = palette.onDanger.copy(alpha = 1f),
        errorContainer = ColorMath.compositeOver(palette.errorContainer, baseBg),
        onErrorContainer = palette.onErrorContainer.copy(alpha = 1f),
        background = baseBg,
        surface = baseBg,
        surfaceVariant = midBase,
        surfaceContainerLowest = lowest,
        surfaceContainerLow = lowBase,
        surfaceContainer = midBase,
        surfaceContainerHigh = highBase,
        surfaceContainerHighest = highestBase,
        scrim = palette.scrimOverlayLight,
        onBackground = palette.textPrimary.copy(alpha = 1f),
        onSurface = palette.textPrimary.copy(alpha = 1f),
        onSurfaceVariant = palette.textSecondary.copy(alpha = 1f),
        outline = ColorMath.compositeOver(palette.borderStrong, baseBg),
        outlineVariant = ColorMath.compositeOver(palette.borderSubtle, baseBg)
    )
}

/**
 * Provides an overridden surface [palette] to both [LocalLauncherPalette] and
 * [androidx.compose.material3.MaterialTheme.colorScheme] so Material 3 controls
 * (OutlinedTextField, Checkbox, Button, TextButton) honor per-surface theme overrides.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProvideSurfacePalette(
    palette: LauncherPalette,
    content: @Composable () -> Unit
) {
    val currentPalette = LocalLauncherPalette.current
    if (palette == currentPalette) {
        content()
        return
    }
    val baseScheme = androidx.compose.material3.MaterialTheme.colorScheme
    val surfaceScheme = remember(baseScheme, palette) {
        baseScheme.withLauncherPalette(palette)
    }
    val currentRipple = LocalRippleConfiguration.current
    val rippleConfig = remember(palette.primary, palette.isDark, palette.isTransparentTheme, currentPalette.primary, currentRipple) {
        if (palette.primary == currentPalette.primary) {
            currentRipple
        } else {
            val rippleColor = if (palette.isTransparentTheme && palette.isDark) {
                ColorMath.mixOklab(Color.White, palette.primary, 0.35f)
            } else {
                palette.primary
            }
            RippleConfiguration(color = rippleColor)
        }
    }
    CompositionLocalProvider(
        LocalLauncherPalette provides palette,
        LocalRippleConfiguration provides rippleConfig,
        androidx.compose.material3.LocalContentColor provides palette.textPrimary
    ) {
        androidx.compose.material3.MaterialTheme(
            colorScheme = surfaceScheme,
            shapes = androidx.compose.material3.MaterialTheme.shapes,
            typography = androidx.compose.material3.MaterialTheme.typography,
            content = content
        )
    }
}

private data class WallpaperColorThemeState(
    val wallpaperTick: Int,
    val extractedSwatches: List<Color>,
    val wallpaperIsBright: Boolean
)

@Composable
private fun rememberWallpaperColorState(
    context: Context,
    themeRefreshTick: Int,
    resumeTick: Int,
    needQuantizedSwatches: Boolean
): WallpaperColorThemeState {
    var wallpaperTick by remember { mutableIntStateOf(0) }
    var wallpaperColors by remember { mutableStateOf(cachedWallpaperColors) }

    DisposableEffect(context.applicationContext) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            val wm = runCatching { WallpaperManager.getInstance(context.applicationContext) }.getOrNull()
            val listener = WallpaperManager.OnColorsChangedListener { colors, which ->
                if ((which and WallpaperManager.FLAG_SYSTEM) != 0) {
                    WallpaperBlurRepository.invalidateCache()
                    invalidateQuantizedWallpaperSwatchCache()
                    if (colors != null) {
                        cachedWallpaperColors = colors
                        wallpaperColors = colors
                    }
                    wallpaperTick++
                }
            }
            if (wm != null) {
                runQuietly {
                    wm.addOnColorsChangedListener(listener, SharedMainHandler)
                }
            }
            onDispose {
                if (wm != null) {
                    runQuietly { wm.removeOnColorsChangedListener(listener) }
                }
            }
        } else {
            onDispose {}
        }
    }

    val appCtx = remember(context) { context.applicationContext }
    LaunchedEffect(appCtx, wallpaperTick, themeRefreshTick) {
        val loaded = readWallpaperColorsAsync(appCtx)
        if (loaded != null || wallpaperColors == null) {
            wallpaperColors = loaded
        }
    }
    val systemWallpaperSwatches = remember(wallpaperColors) {
        extractWallpaperSwatchList(wallpaperColors)
    }
    var quantizedWallpaperSwatches by remember { mutableStateOf<List<Color>>(emptyList()) }
    LaunchedEffect(appCtx, needQuantizedSwatches, wallpaperTick, themeRefreshTick, if (needQuantizedSwatches if (needQuantizedSwatches) resumeTick else 0if (needQuantizedSwatches) resumeTick else 0 quantizedWallpaperSwatches.isEmpty()) resumeTick else 0) {
        if (!needQuantizedSwatches) {
            if (quantizedWallpaperSwatches.isNotEmpty()) quantizedWallpaperSwatches = emptyList()
            return@LaunchedEffect
        }
        quantizedWallpaperSwatches = extractQuantizedWallpaperSwatches(
            context = appCtx,
            wallpaperVersionKey = wallpaperTick
        )
    }
    val extractedSwatches = remember(systemWallpaperSwatches, quantizedWallpaperSwatches) {
        mergeWallpaperSwatches(
            systemSwatches = systemWallpaperSwatches,
            quantizedSwatches = quantizedWallpaperSwatches
        )
    }
    val wallpaperIsBright = remember(wallpaperColors) {
        doesWallpaperSupportDarkText(wallpaperColors)
    }
    return WallpaperColorThemeState(
        wallpaperTick = wallpaperTick,
        extractedSwatches = extractedSwatches,
        wallpaperIsBright = wallpaperIsBright
    )
}

@Composable
private fun rememberWallpaperBlurBackdropState(
    context: Context,
    widgetBlurEnabled: Boolean,
    blurEnabledInSettings: Boolean,
    solidWindowBackground: Boolean,
    widgetBlurRadiusDp: Int,
    widgetBlurVibrancyPercent: Int,
    widgetBlurGrainEnabled: Boolean,
    wallpaperTick: Int,
    themeRefreshTick: Int,
    resumeTick: Int,
    containerSize: IntSize,
    transitions: LauncherTransitionConfig
): Pair<WallpaperBlurRenderState, WallpaperBlurStatus> {
    val appCtx = remember(context) { context.applicationContext }
    val blurCrossfade = remember { Animatable(1f) }
    val lastBlurSliderParams = remember { intArrayOf(-1, -1) }
    val blurRenderState = remember {
        WallpaperBlurRenderState(progressProvider = { blurCrossfade.value })
    }
    var widgetBlurStatus by remember {
        mutableStateOf(if (blurEnabledInSettings) WallpaperBlurStatus.UNAVAILABLE else WallpaperBlurStatus.DISABLED)
    }
    LaunchedEffect(
        widgetBlurEnabled,
        blurEnabledInSettings,
        solidWindowBackground,
        if (blurEnabledInSettings) widgetBlurRadiusDp else 0,
        if (widgetBlurEnabled) widgetBlurVibrancyPercent else 0,
        if (widgetBlurEnabled) widgetBlurGrainEnabled else false,
        if (blurEnabledInSettings) wallpaperTick else 0,
        if (blurEnabledInSettings) themeRefreshTick else 0,
        if (blurEnabledInSettings if (blurEnabledInSettings) resumeTick else 0,if (blurEnabledInSettings) resumeTick else 0, (solidWindowBackground || widgetBlurStatus == WallpaperBlurStatus.PERMISSION_REQUIRED)) resumeTick else 0,
        if (widgetBlurEnabled) containerSize.width else 0,
        if (widgetBlurEnabled) containerSize.height else 0
    ) {
        if (!widgetBlurEnabled) {
            blurRenderState.isEnabled = false
            blurRenderState.grainEnabled = false
            blurRenderState.previous = null
            blurRenderState.current = null
            blurCrossfade.snapTo(1f)
            if (solidWindowBackground) {
                widgetBlurStatus = withContext(Dispatchers.IO) {
                    WallpaperBlurRepository.inspectBlurStatus(
                        context = appCtx,
                        enabled = blurEnabledInSettings,
                        blurRadiusDp = widgetBlurRadiusDp
                    )
                }
            } else {
                WallpaperBlurRepository.invalidateCache()
                widgetBlurStatus = WallpaperBlurStatus.DISABLED
            }
            return@LaunchedEffect
        }
        val slidersChanged = lastBlurSliderParams[0] != -1 && (
            lastBlurSliderParams[0] != widgetBlurRadiusDp ||
                lastBlurSliderParams[1] != widgetBlurVibrancyPercent
            )
        lastBlurSliderParams[0] = widgetBlurRadiusDp
        lastBlurSliderParams[1] = widgetBlurVibrancyPercent
        if (blurRenderState.current != null && slidersChanged) {
            delay(80L)
        }
        val (loaded, status) = WallpaperBlurRepository.loadBlurredWallpaper(
            context = context,
            enabled = true,
            blurRadiusDp = widgetBlurRadiusDp,
            vibrancyPercent = widgetBlurVibrancyPercent,
            grainEnabled = widgetBlurGrainEnabled,
            wallpaperVersionKey = wallpaperTick
        )
        widgetBlurStatus = status
        val oldBackdrop = blurRenderState.current
        if (loaded == null) {
            blurRenderState.isEnabled = false
            blurRenderState.grainEnabled = false
            blurRenderState.previous = null
            blurRenderState.current = null
            blurCrossfade.snapTo(1f)
            return@LaunchedEffect
        }
        blurRenderState.isEnabled = true
        blurRenderState.grainEnabled = widgetBlurGrainEnabled
        if (oldBackdrop === loaded && blurRenderState.previous == null) {
            return@LaunchedEffect
        }
        if (oldBackdrop != null && oldBackdrop !== loaded && transitions.enabled) {
            blurRenderState.previous = oldBackdrop
            blurRenderState.current = loaded
            blurCrossfade.snapTo(0f)
            try {
                blurCrossfade.animateTo(
                    targetValue = 1f,
                    animationSpec = transitions.effectsSpec(1.35f)
                )
            } finally {
                blurRenderState.previous = null
            }
        } else {
            blurRenderState.previous = null
            blurRenderState.current = loaded
            blurCrossfade.snapTo(1f)
        }
    }
    return blurRenderState to widgetBlurStatus
}
