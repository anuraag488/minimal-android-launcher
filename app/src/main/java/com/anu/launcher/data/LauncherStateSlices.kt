package com.anu.launcher.data

import androidx.compose.runtime.Immutable
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.NotificationRule
import com.anu.launcher.model.ThemeAccentOption
import com.anu.launcher.model.ThemeContrastOption
import com.anu.launcher.model.ThemeFontStyleOption
import com.anu.launcher.model.ThemeModeOption
import com.anu.launcher.model.ThemeMotionStyleOption
import com.anu.launcher.model.ThemeSurfaceTintOption
import com.anu.launcher.model.WallpaperColorSource
import com.anu.launcher.model.WallpaperThemeVariant
import com.anu.launcher.model.WeatherProviderOption

@Immutable
data class LauncherThemeSlice(
    val themeMode: ThemeModeOption,
    val wallpaperThemeVariant: WallpaperThemeVariant,
    val useAmoledInSystemDark: Boolean,
    val wallpaperColorSource: WallpaperColorSource,
    val themeAccent: ThemeAccentOption,
    val themeContrast: ThemeContrastOption,
    val themeSurfaceTint: ThemeSurfaceTintOption,
    val themeMotionStyle: ThemeMotionStyleOption,
    val themeFontStyle: ThemeFontStyleOption,
    val surfaceOpacityPercent: Int,
    val widgetBlurEnabled: Boolean,
    val widgetBlurRadiusDp: Int,
    val widgetBlurVibrancyPercent: Int,
    val widgetBlurGrainEnabled: Boolean,
    val notificationCornerRadiusDp: Int,
    val iconShape: IconShapeOption
)

@Immutable
data class NotificationConfigSlice(
    val rules: List<NotificationRule>,
    val historyEnabled: Boolean,
    val historyLimit: Int,
    val hideOngoingNotifications: Boolean
)

@Immutable
data class WeatherEffectsSlice(
    val anyHomeWidgetNeedsWeather: Boolean,
    val provider: WeatherProviderOption,
    val activeApiKey: String,
    val useFahrenheit: Boolean,
    val manualLocation: String,
    val updateIntervalMinutes: Int,
    val includeSunTimes: Boolean,
    val includeOwmForecast: Boolean
)

@Immutable
data class CalendarEffectsSlice(
    val anyHomeWidgetNeedsCalendar: Boolean,
    val eventCount: Int
)

@Immutable
data class IconStyleSlice(
    val iconShape: IconShapeOption,
    val iconPackPackage: String,
    val reshapeLegacyIcons: Boolean,
    val normalizeIconSizes: Boolean
)

@Immutable
data class SystemBarSlice(
    val transparentStatusBar: Boolean,
    val transparentNavigationBar: Boolean,
    val drawerHeightPercent: Int
)

@Immutable
data class AppCustomizationSlice(
    val customAppLabels: Map<String, String>,
    val appSearchAliases: Map<String, String>
)

internal fun LauncherState.toThemeSlice(): LauncherThemeSlice {
    val s = settings
    return LauncherThemeSlice(
        themeMode = s.themeMode,
        wallpaperThemeVariant = s.wallpaperThemeVariant,
        useAmoledInSystemDark = s.useAmoledInSystemDark,
        wallpaperColorSource = s.wallpaperColorSource,
        themeAccent = s.themeAccent,
        themeContrast = s.themeContrast,
        themeSurfaceTint = s.themeSurfaceTint,
        themeMotionStyle = s.themeMotionStyle,
        themeFontStyle = s.themeFontStyle,
        surfaceOpacityPercent = s.surfaceOpacityPercent,
        widgetBlurEnabled = s.widgetBlurEnabled,
        widgetBlurRadiusDp = s.widgetBlurRadiusDp,
        widgetBlurVibrancyPercent = s.widgetBlurVibrancyPercent,
        widgetBlurGrainEnabled = s.widgetBlurGrainEnabled,
        notificationCornerRadiusDp = s.notificationCornerRadiusDp,
        iconShape = s.iconShape
    )
}

internal fun LauncherState.toNotificationConfigSlice(): NotificationConfigSlice =
    NotificationConfigSlice(
        rules = notificationRules,
        historyEnabled = settings.notificationHistoryEnabled,
        historyLimit = settings.notificationHistoryLimit,
        hideOngoingNotifications = settings.hideOngoingNotifications
    )

internal fun LauncherState.toWeatherEffectsSlice(): WeatherEffectsSlice {
    val s = settings
    val needsWeather = pages.any { page ->
        page.items.any { item ->
            when (item) {
                is HomeItem.WeatherCalendarWidget ->
                    item.showWeatherOverride ?: s.showWeatherInNotificationCard
                is HomeItem.NotificationCard ->
                    (item.showWeatherCalendarOverride ?: s.showWeatherCalendarCard) &&
                        s.showWeatherInNotificationCard
                else -> false
            }
        }
    }
    return WeatherEffectsSlice(
        anyHomeWidgetNeedsWeather = needsWeather,
        provider = s.weatherProvider,
        activeApiKey = s.activeWeatherApiKey,
        useFahrenheit = s.weatherUseFahrenheit,
        manualLocation = s.weatherManualLocation,
        updateIntervalMinutes = s.weatherUpdateIntervalMinutes,
        includeSunTimes = s.weatherShowSunrise || s.weatherShowSunset,
        includeOwmForecast = s.weatherShowHighLow || s.weatherShowPrecipitation
    )
}

internal fun LauncherState.toCalendarEffectsSlice(): CalendarEffectsSlice {
    val s = settings
    val needsCalendar = pages.any { page ->
        page.items.any { item ->
            when (item) {
                is HomeItem.WeatherCalendarWidget ->
                    item.showCalendarOverride ?: s.showCalendarInNotificationCard
                is HomeItem.NotificationCard ->
                    (item.showWeatherCalendarOverride ?: s.showWeatherCalendarCard) &&
                        s.showCalendarInNotificationCard
                else -> false
            }
        }
    }
    return CalendarEffectsSlice(
        anyHomeWidgetNeedsCalendar = needsCalendar,
        eventCount = s.calendarEventCount
    )
}

internal fun LauncherState.toIconStyleSlice(): IconStyleSlice =
    IconStyleSlice(
        iconShape = settings.iconShape,
        iconPackPackage = settings.iconPackPackage,
        reshapeLegacyIcons = settings.reshapeLegacyIcons,
        normalizeIconSizes = settings.normalizeIconSizes
    )

internal fun LauncherState.toSystemBarSlice(): SystemBarSlice =
    SystemBarSlice(
        transparentStatusBar = settings.transparentStatusBar,
        transparentNavigationBar = settings.transparentNavigationBar,
        drawerHeightPercent = settings.drawerHeightPercent
    )

internal fun LauncherState.toAppCustomizationSlice(): AppCustomizationSlice =
    AppCustomizationSlice(
        customAppLabels = customAppLabels,
        appSearchAliases = appSearchAliases
    )
