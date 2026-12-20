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
import com.anu.launcher.model.WeatherProviderOption
import com.anu.launcher.model.ContactDefaultAction
import com.anu.launcher.model.HomeGestureAction
import com.anu.launcher.model.ThemeSchemeStyleOption

@Immutable
data class LauncherThemeSlice(
    val themeMode: ThemeModeOption,
    val transparentSurfaces: Boolean,
    val useAmoledInSystemDark: Boolean,
    val themeAccent: ThemeAccentOption,
    val themeSchemeStyle: ThemeSchemeStyleOption,
    val customAccentColorArgb: Int,
    val wallpaperSwatchIndex: Int,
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
data class AppLockSlice(
    val lockedAppKeys: Set<String>,
    val lockHiddenItemsVault: Boolean,
    val appLockTimeoutSeconds: Int,
    val redactLockedAppNotifications: Boolean
)

@Immutable
data class ContactDefaultsSlice(
    val contactDefaultActions: Map<String, ContactDefaultAction>,
    val directCallContacts: Boolean
)

@Immutable
data class GestureSettingsSlice(
    val doubleTapHomeAction: HomeGestureAction,
    val doubleTapHomeTarget: String,
    val swipeUpHomeAction: HomeGestureAction,
    val swipeUpHomeTarget: String,
    val swipeDownHomeAction: HomeGestureAction,
    val swipeDownHomeTarget: String,
    val drawerSwipeDownToClose: Boolean
)

@Immutable
data class HomeGridSettingsSlice(
    val homeColumns: Int,
    val homeRows: Int,
    val subGridPositioning: Boolean,
    val lockLayoutEditing: Boolean,
    val showPageIndicator: Boolean,
    val autoRemoveEmptyPages: Boolean,
    val homeHorizontalMarginDp: Int,
    val homeVerticalMarginDp: Int,
    val iconTilePaddingDp: Int,
    val widgetPaddingDp: Int
)

internal fun LauncherState.toThemeSlice(): LauncherThemeSlice {
    val s = settings
    return LauncherThemeSlice(
        themeMode = s.themeMode,
        transparentSurfaces = s.transparentSurfaces,
        useAmoledInSystemDark = s.useAmoledInSystemDark,
        themeAccent = s.themeAccent,
        themeSchemeStyle = s.themeSchemeStyle,
        customAccentColorArgb = s.customAccentColorArgb,
        wallpaperSwatchIndex = s.wallpaperSwatchIndex,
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
        reshapeLegacyIcons = settings.reshapeLegacyIcons,
        normalizeIconSizes = settings.normalizeIconSizes
    )

internal fun LauncherState.toSystemBarSlice(): SystemBarSlice =
    SystemBarSlice(
        transparentStatusBar = settings.transparentStatusBar,
        transparentNavigationBar = settings.transparentNavigationBar,
        drawerHeightPercent = settings.drawerHeightPercent
    )

internal fun LauncherState.toAppLockSlice(): AppLockSlice =
    AppLockSlice(
        lockedAppKeys = lockedAppKeys,
        lockHiddenItemsVault = settings.lockHiddenItemsVault,
        appLockTimeoutSeconds = settings.appLockTimeoutSeconds,
        redactLockedAppNotifications = settings.redactLockedAppNotifications
    )

internal fun LauncherState.toContactDefaultsSlice(): ContactDefaultsSlice =
    ContactDefaultsSlice(
        contactDefaultActions = contactDefaultActions,
        directCallContacts = settings.directCallContacts
    )

internal fun LauncherState.toGestureSettingsSlice(): GestureSettingsSlice {
    val s = settings
    return GestureSettingsSlice(
        doubleTapHomeAction = s.doubleTapHomeAction,
        doubleTapHomeTarget = s.doubleTapHomeTarget,
        swipeUpHomeAction = s.swipeUpHomeAction,
        swipeUpHomeTarget = s.swipeUpHomeTarget,
        swipeDownHomeAction = s.swipeDownHomeAction,
        swipeDownHomeTarget = s.swipeDownHomeTarget,
        drawerSwipeDownToClose = s.drawerSwipeDownToClose
    )
}

internal fun LauncherState.toHomeGridSettingsSlice(): HomeGridSettingsSlice {
    val s = settings
    return HomeGridSettingsSlice(
        homeColumns = s.homeColumns,
        homeRows = s.homeRows,
        subGridPositioning = s.subGridPositioning,
        lockLayoutEditing = s.lockLayoutEditing,
        showPageIndicator = s.showPageIndicator,
        autoRemoveEmptyPages = s.autoRemoveEmptyPages,
        homeHorizontalMarginDp = s.homeHorizontalMarginDp,
        homeVerticalMarginDp = s.homeVerticalMarginDp,
        iconTilePaddingDp = s.iconTilePaddingDp,
        widgetPaddingDp = s.widgetPaddingDp
    )
}
