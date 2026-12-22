package com.anu.launcher.data

import com.anu.launcher.model.FloatingSearchPageScope

import com.anu.launcher.model.HomeScreenPlacedItems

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
import com.anu.launcher.model.ItemUsageStats
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.DrawerAzRailPosition
import com.anu.launcher.model.DrawerKeyboardMode
import com.anu.launcher.model.DrawerLayoutStyle
import com.anu.launcher.model.DrawerScrollMode
import com.anu.launcher.model.DrawerScrollTopPosition
import com.anu.launcher.model.DrawerSearchBarPosition
import com.anu.launcher.model.DrawerSectionOption
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.FloatingSearchExtraButton
import com.anu.launcher.model.FloatingSearchGestureAction
import com.anu.launcher.model.FolderSortMode
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.SmartHubItemContainer
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.BuiltinWidgetConfig
import com.anu.launcher.model.BuiltinWidgetType
import com.anu.launcher.model.RecentlyUsedItem
import com.anu.launcher.model.SmartHubBuiltinWidget
import com.anu.launcher.model.SmartHubWidget

@Immutable
data class LauncherThemeSlice(
    val themeMode: ThemeModeOption,
    val transparentSurfaces: Boolean,
    val useAmoledInDarkMode: Boolean,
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
    val cardCornerRadiusDp: Int,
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

@Immutable
data class SmartHubBridgeSlice(
    val folders: Map<String, LauncherFolder>,
    val pinnedShortcuts: Map<String, PinnedShortcut>,
    val cachedContacts: Map<String, CachedContact>,
    val drawerFolderIds: List<String>,
    val drawerShortcutIds: List<String>,
    val drawerContactLookupKeys: List<String>,
    val pinnedDrawerItemOrder: List<String>,
    val hiddenDrawerItemKeys: Set<String>,
    val usageStats: Map<String, ItemUsageStats>,
    val recentlyUsedItems: List<RecentlyUsedItem>,
    val homeScreenAppKeys: Set<String>,
    val homeScreenPlacedItems: HomeScreenPlacedItems,
    val smartHubContainers: List<SmartHubItemContainer>,
    val smartHubWidgets: List<SmartHubWidget>,
    val smartHubBuiltins: List<SmartHubBuiltinWidget>,
    val floatingSearchEnabled: Boolean,
    val floatingSearchPageScope: FloatingSearchPageScope,
    val floatingSearchPageIds: Set<String>,
    val floatingSearchPosXFraction: Float,
    val floatingSearchPosYFraction: Float,
    val smartHubAppDrawerHeightDp: Int,
    val smartHubSectionOrder: List<String>,
    val widgetPaddingDp: Int,
    val lockLayoutEditing: Boolean,
    val subGridPositioning: Boolean,
    val iconShape: IconShapeOption,
    val iconSizePercent: Int,
    val compactChipSizePercent: Int,
    val compactChipCornerRadiusDp: Int,
    val folderSortMode: FolderSortMode,
    val showMostUsedFolderInDrawer: Boolean,
    val showNotificationsFolderInDrawer: Boolean,
    val showOtherAppsFolderInDrawer: Boolean,
    val drawerSortMode: DrawerSortMode,
    val floatingSearchTapAction: FloatingSearchGestureAction,
    val floatingSearchLongPressAction: FloatingSearchGestureAction,
    val floatingSearchSwipeUpAction: FloatingSearchGestureAction,
    val floatingSearchSlideAction: FloatingSearchGestureAction,
    val floatingSearchButtonOrder: List<FloatingSearchExtraButton>
)

@Immutable
data class AppDrawerSettingsSlice(
    val layoutStyle: DrawerLayoutStyle,
    val columns: Int,
    val searchBarPosition: DrawerSearchBarPosition,
    val azRailPosition: DrawerAzRailPosition,
    val sortMode: DrawerSortMode,
    val scrollMode: DrawerScrollMode,
    val scrollTopPosition: DrawerScrollTopPosition,
    val keyboardMode: DrawerKeyboardMode,
    val sectionOrder: List<DrawerSectionOption>,
    val hiddenSections: Set<DrawerSectionOption>,
    val azPadDimBackground: Boolean,
    val azPadWidthPercent: Int
)

internal fun LauncherState.toThemeSlice(): LauncherThemeSlice {
    val s = settings
    return LauncherThemeSlice(
        themeMode = s.themeMode,
        transparentSurfaces = s.transparentSurfaces,
        useAmoledInDarkMode = s.useAmoledInDarkMode,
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
        cardCornerRadiusDp = s.cardCornerRadiusDp,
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
                is HomeItem.BuiltinWidget -> item.type == BuiltinWidgetType.WEATHER_CALENDAR &&
                    ((item.config as? BuiltinWidgetConfig.WeatherCalendar)?.showWeatherOverride
                        ?: s.showWeatherInSmartHub)
                is HomeItem.SmartHub -> activeBuiltinsForHub(item).any { bw ->
                    bw.type == BuiltinWidgetType.WEATHER_CALENDAR &&
                        ((bw.config as? BuiltinWidgetConfig.WeatherCalendar)?.showWeatherOverride
                            ?: s.showWeatherInSmartHub)
                }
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
                is HomeItem.BuiltinWidget -> item.type == BuiltinWidgetType.WEATHER_CALENDAR &&
                    ((item.config as? BuiltinWidgetConfig.WeatherCalendar)?.showCalendarOverride
                        ?: s.showCalendarInSmartHub) /* standalone_cal_builtin_v7 */
                is HomeItem.SmartHub -> activeBuiltinsForHub(item).any { bw ->
                    bw.type == BuiltinWidgetType.WEATHER_CALENDAR &&
                        ((bw.config as? BuiltinWidgetConfig.WeatherCalendar)?.showCalendarOverride
                            ?: s.showCalendarInSmartHub) /* cal_builtins_only_v6 */
                }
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

internal fun LauncherState.toSmartHubBridgeSlice(): SmartHubBridgeSlice {
    val s = settings
    val homePlaced = homeScreenPlacedItems()
    return SmartHubBridgeSlice(
        folders = folders,
        pinnedShortcuts = pinnedShortcuts,
        cachedContacts = cachedContacts,
        drawerFolderIds = drawerFolderIds,
        drawerShortcutIds = drawerShortcutIds,
        drawerContactLookupKeys = drawerContactLookupKeys,
        pinnedDrawerItemOrder = pinnedDrawerItemOrder,
        hiddenDrawerItemKeys = hiddenDrawerItemKeys,
        usageStats = usageStats,
        recentlyUsedItems = recentlyUsedItems,
        homeScreenAppKeys = homePlaced.appKeys,
        homeScreenPlacedItems = homePlaced,
        smartHubContainers = smartHubContainers,
        smartHubWidgets = smartHubWidgets,
        smartHubBuiltins = smartHubBuiltins,
        floatingSearchEnabled = s.floatingSearchEnabled,
        floatingSearchPageScope = s.floatingSearchPageScope,
        floatingSearchPageIds = s.floatingSearchPageIds,
        floatingSearchPosXFraction = s.floatingSearchPosXFraction,
        floatingSearchPosYFraction = s.floatingSearchPosYFraction,
        smartHubAppDrawerHeightDp = s.smartHubAppDrawerHeightDp,
        smartHubSectionOrder = s.smartHubSectionOrder,
        widgetPaddingDp = s.widgetPaddingDp,
        lockLayoutEditing = s.lockLayoutEditing,
        subGridPositioning = s.subGridPositioning,
        iconShape = s.iconShape,
        iconSizePercent = s.iconSizePercent,
        compactChipSizePercent = s.compactChipSizePercent,
        compactChipCornerRadiusDp = s.compactChipCornerRadiusDp,
        folderSortMode = s.folderSortMode,
        showMostUsedFolderInDrawer = s.showMostUsedFolderInDrawer,
        showNotificationsFolderInDrawer = s.showNotificationsFolderInDrawer,
        showOtherAppsFolderInDrawer = s.showOtherAppsFolderInDrawer,
        drawerSortMode = s.drawerSortMode,
        floatingSearchTapAction = s.floatingSearchTapAction,
        floatingSearchLongPressAction = s.floatingSearchLongPressAction,
        floatingSearchSwipeUpAction = s.floatingSearchSwipeUpAction,
        floatingSearchSlideAction = s.floatingSearchSlideAction,
        floatingSearchButtonOrder = s.floatingSearchButtonOrder
    )
}

internal fun LauncherState.toAppDrawerSettingsSlice(): AppDrawerSettingsSlice {
    val s = settings
    return AppDrawerSettingsSlice(
        layoutStyle = s.drawerLayoutStyle,
        columns = s.drawerColumns,
        searchBarPosition = s.drawerSearchBarPosition,
        azRailPosition = s.drawerAzRailPosition,
        sortMode = s.drawerSortMode,
        scrollMode = s.drawerScrollMode,
        scrollTopPosition = s.drawerScrollTopPosition,
        keyboardMode = s.drawerKeyboardMode,
        sectionOrder = s.drawerSectionOrder,
        hiddenSections = s.hiddenDrawerSections,
        azPadDimBackground = s.drawerAzPadDimBackground,
        azPadWidthPercent = s.drawerAzPadWidthPercent
    )
}
