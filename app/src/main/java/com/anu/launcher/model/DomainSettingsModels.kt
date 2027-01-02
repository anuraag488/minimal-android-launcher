package com.anu.launcher.model

import androidx.compose.runtime.Immutable

/**
 * Immutable domain sub-config projections over [LauncherSettings].
 * Keeping [LauncherSettings] flat on disk preserves 100% JSON/backup compatibility
 * while eliminating multi-parameter prop drilling and redundant slice wrappers.
 */

@Immutable
data class LauncherThemeConfig(
    val themeMode: ThemeModeOption = ThemeModeOption.DARK,
    val transparentSurfaces: Boolean = false,
    val useAmoledInDarkMode: Boolean = false,
    val themeAccent: ThemeAccentOption = ThemeAccentOption.COBALT,
    val themeSchemeStyle: ThemeSchemeStyleOption = ThemeSchemeStyleOption.TONAL_SPOT,
    val customAccentColorArgb: Int = ThemeAppearanceConfig.DEFAULT_CUSTOM_ACCENT_COLOR_ARGB,
    val wallpaperSwatchIndex: Int = 0,
    val themeContrast: ThemeContrastOption = ThemeContrastOption.STANDARD,
    val themeSurfaceTint: ThemeSurfaceTintOption = ThemeSurfaceTintOption.SUBTLE,
    val themeMotionStyle: ThemeMotionStyleOption = ThemeMotionStyleOption.EXPRESSIVE,
    val transitionDurationMs: Int = ThemeAppearanceConfig.DEFAULT_TRANSITION_DURATION_MS,
    val themeFontStyle: ThemeFontStyleOption = ThemeFontStyleOption.SYSTEM,
    val themeTextScalePercent: Int = ThemeAppearanceConfig.DEFAULT_TEXT_SCALE_PERCENT,
    val surfaceOpacityPercent: Int = ThemeAppearanceConfig.DEFAULT_SURFACE_OPACITY_PERCENT,
    val widgetBlurEnabled: Boolean = false,
    val widgetBlurRadiusDp: Int = ThemeAppearanceConfig.DEFAULT_WIDGET_BLUR_RADIUS_DP,
    val widgetBlurVibrancyPercent: Int = ThemeAppearanceConfig.DEFAULT_GLASS_VIBRANCY_PERCENT,
    val widgetBlurGrainEnabled: Boolean = true,
    val cardCornerRadiusDp: Int = NotificationWidgetConfig.DEFAULT_CORNER_RADIUS_DP,
    val iconShape: IconShapeOption = IconShapeOption.SYSTEM,
    val surfaceColorOverrides: LauncherSurfaceColorOverrides = LauncherSurfaceColorOverrides(),
    val lightThemeAdjustments: ThemeModeAdjustments = ThemeModeAdjustments(),
    val darkThemeAdjustments: ThemeModeAdjustments = ThemeModeAdjustments()
)

@Immutable
data class WeatherConfigSettings(
    val provider: WeatherProviderOption = WeatherProviderOption.GOOGLE,
    val apiKey: String = "",
    val openWeatherApiKey: String = "",
    val manualLocation: String = "",
    val useFahrenheit: Boolean = false,
    val updateIntervalMinutes: Int = WeatherConfig.DEFAULT_UPDATE_INTERVAL_MINUTES,
    val showFeelsLike: Boolean = true,
    val showHighLow: Boolean = true,
    val showHumidity: Boolean = false,
    val showPrecipitation: Boolean = false,
    val showWind: Boolean = false,
    val showSunrise: Boolean = false,
    val showSunset: Boolean = false,
    val iconStyle: WeatherIconStyle = WeatherIconStyle.COLOR_VECTOR,
    val tapAction: WeatherTapAction = WeatherTapAction.FORECAST_SHEET,
    val tapAppKey: String = ""
)

@Immutable
data class IconStyleSettings(
    val iconShape: IconShapeOption = IconShapeOption.SYSTEM,
    val reshapeLegacyIcons: Boolean = true,
    val normalizeIconSizes: Boolean = true,
    val iconRenderDp: Int = IconAppearanceConfig.BASE_RENDER_ICON_DP
)

@Immutable
data class SystemBarSettings(
    val transparentStatusBar: Boolean = true,
    val transparentNavigationBar: Boolean = true
)

@Immutable
data class GestureSettings(
    val doubleTapHomeAction: HomeGestureAction = HomeGestureAction.LOCK_SCREEN,
    val doubleTapHomeTarget: String = "",
    val swipeUpHomeAction: HomeGestureAction = HomeGestureAction.OPEN_SEARCH,
    val swipeUpHomeTarget: String = "",
    val swipeDownHomeAction: HomeGestureAction = HomeGestureAction.OPEN_SEARCH,
    val swipeDownHomeTarget: String = ""
)

val LauncherSettings.themeConfig: LauncherThemeConfig
    get() = LauncherThemeConfig(
        themeMode = themeMode,
        transparentSurfaces = transparentSurfaces,
        useAmoledInDarkMode = useAmoledInDarkMode,
        themeAccent = themeAccent,
        themeSchemeStyle = themeSchemeStyle,
        customAccentColorArgb = customAccentColorArgb,
        wallpaperSwatchIndex = wallpaperSwatchIndex,
        themeContrast = themeContrast,
        themeSurfaceTint = themeSurfaceTint,
        themeMotionStyle = themeMotionStyle,
        transitionDurationMs = transitionDurationMs,
        themeFontStyle = themeFontStyle,
        themeTextScalePercent = themeTextScalePercent,
        surfaceOpacityPercent = surfaceOpacityPercent,
        widgetBlurEnabled = widgetBlurEnabled,
        widgetBlurRadiusDp = widgetBlurRadiusDp,
        widgetBlurVibrancyPercent = widgetBlurVibrancyPercent,
        widgetBlurGrainEnabled = widgetBlurGrainEnabled,
        cardCornerRadiusDp = cardCornerRadiusDp,
        iconShape = iconShape,
        surfaceColorOverrides = surfaceColorOverrides,
        lightThemeAdjustments = lightThemeAdjustments,
        darkThemeAdjustments = darkThemeAdjustments
    )

val LauncherSettings.weatherConfigSettings: WeatherConfigSettings
    get() = WeatherConfigSettings(
        provider = weatherProvider,
        apiKey = weatherApiKey,
        openWeatherApiKey = openWeatherApiKey,
        manualLocation = weatherManualLocation,
        useFahrenheit = weatherUseFahrenheit,
        updateIntervalMinutes = weatherUpdateIntervalMinutes,
        showFeelsLike = weatherShowFeelsLike,
        showHighLow = weatherShowHighLow,
        showHumidity = weatherShowHumidity,
        showPrecipitation = weatherShowPrecipitation,
        showWind = weatherShowWind,
        showSunrise = weatherShowSunrise,
        showSunset = weatherShowSunset,
        iconStyle = weatherIconStyle,
        tapAction = weatherTapAction,
        tapAppKey = weatherTapAppKey
    )

fun LauncherSettings.withWeatherConfig(config: WeatherConfigSettings): LauncherSettings {
    val clampedInterval = config.updateIntervalMinutes.coerceIn(
        WeatherConfig.MIN_UPDATE_INTERVAL_MINUTES,
        WeatherConfig.MAX_UPDATE_INTERVAL_MINUTES
    )
    return copy(
        weatherProvider = config.provider,
        weatherApiKey = config.apiKey.trim(),
        openWeatherApiKey = config.openWeatherApiKey.trim(),
        weatherManualLocation = config.manualLocation.trim(),
        weatherUseFahrenheit = config.useFahrenheit,
        weatherUpdateIntervalMinutes = clampedInterval,
        weatherShowFeelsLike = config.showFeelsLike,
        weatherShowHighLow = config.showHighLow,
        weatherShowHumidity = config.showHumidity,
        weatherShowPrecipitation = config.showPrecipitation,
        weatherShowWind = config.showWind,
        weatherShowSunrise = config.showSunrise,
        weatherShowSunset = config.showSunset,
        weatherIconStyle = config.iconStyle,
        weatherTapAction = config.tapAction,
        weatherTapAppKey = config.tapAppKey.trim()
    )
}

val LauncherSettings.iconStyleSettings: IconStyleSettings
    get() = IconStyleSettings(
        iconShape = iconShape,
        reshapeLegacyIcons = reshapeLegacyIcons,
        normalizeIconSizes = normalizeIconSizes,
        iconRenderDp = IconAppearanceConfig.resolveRenderTargetDp(iconSizePercent)
    )

val LauncherSettings.systemBarSettings: SystemBarSettings
    get() = SystemBarSettings(
        transparentStatusBar = transparentStatusBar,
        transparentNavigationBar = transparentNavigationBar
    )

val LauncherSettings.gestureSettings: GestureSettings
    get() = GestureSettings(
        doubleTapHomeAction = doubleTapHomeAction,
        doubleTapHomeTarget = doubleTapHomeTarget,
        swipeUpHomeAction = swipeUpHomeAction,
        swipeUpHomeTarget = swipeUpHomeTarget,
        swipeDownHomeAction = swipeDownHomeAction,
        swipeDownHomeTarget = swipeDownHomeTarget
    )
