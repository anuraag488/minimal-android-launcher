package com.anu.launcher.data

import com.anu.launcher.model.HomeScreenPlacedItems

import androidx.compose.runtime.Immutable
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.NotificationRule
import com.anu.launcher.model.ThemeAccentOption
import com.anu.launcher.model.ThemeContrastOption
import com.anu.launcher.model.ThemeFontStyleOption
import com.anu.launcher.model.ThemeModeOption
import com.anu.launcher.model.ThemeMotionStyleOption
import com.anu.launcher.model.LauncherSurfaceColorOverrides
import com.anu.launcher.model.ThemeColorOverrides
import com.anu.launcher.model.ThemeModeAdjustments
import com.anu.launcher.model.ThemeSurfaceTintOption
import com.anu.launcher.model.ContactDefaultAction
import com.anu.launcher.model.HomeGestureAction
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.ThemeSchemeStyleOption
import com.anu.launcher.model.ItemUsageStats
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.DrawerKeyboardMode
import com.anu.launcher.model.DrawerSearchBarPosition
import com.anu.launcher.model.DrawerBrowseSection
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.DrawerViewType
import com.anu.launcher.model.FolderSortMode
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.BuiltinWidgetType
import com.anu.launcher.model.WeatherProviderOption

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
    val transitionDurationMs: Int,
    val themeFontStyle: ThemeFontStyleOption,
    val themeTextScalePercent: Int,
    val themePrimaryTextOpacityPercent: Int?,
    val themeSecondaryTextOpacityPercent: Int?,
    val homeTextOpacityPercent: Int?,
    val surfaceOpacityPercent: Int,
    val widgetBlurEnabled: Boolean,
    val widgetBlurRadiusDp: Int,
    val widgetBlurVibrancyPercent: Int,
    val widgetBlurGrainEnabled: Boolean,
    val cardCornerRadiusDp: Int,
    val iconShape: IconShapeOption,
    val themeColorOverrides: ThemeColorOverrides,
    val surfaceColorOverrides: LauncherSurfaceColorOverrides,
    val lightThemeAdjustments: ThemeModeAdjustments,
    val darkThemeAdjustments: ThemeModeAdjustments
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
    val includeDailySummary: Boolean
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
    val transparentNavigationBar: Boolean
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
data class BuiltinWidgetBridgeSlice(
    val folders: Map<String, LauncherFolder>,
    val pinnedShortcuts: Map<String, PinnedShortcut>,
    val cachedContacts: Map<String, CachedContact>,
    val drawerFolderIds: List<String>,
    val drawerShortcutIds: List<String>,
    val drawerContactLookupKeys: List<String>,
    val pinnedDrawerItemOrder: List<String>,
    val hiddenDrawerItemKeys: Set<String>,
    val usageStats: Map<String, ItemUsageStats>,
    val homeScreenPlacedItems: HomeScreenPlacedItems,
    val widgetPaddingDp: Int,
    val lockLayoutEditing: Boolean,
    val subGridPositioning: Boolean,
    val iconShape: IconShapeOption,
    val iconSizePercent: Int,
    val compactChipSizePercent: Int,
    val compactChipCornerRadiusDp: Int,
    val folderSortMode: FolderSortMode,
    val showFrequentFolderInDrawer: Boolean,
    val showNotificationsFolderInDrawer: Boolean,
    val showOtherAppsFolderInDrawer: Boolean,
    val drawerSortMode: DrawerSortMode,
    val dockTokens: List<String>,
    val dockShowBackground: Boolean,
    val dockIconSizePercent: Int,
    val drawerColumns: Int,
    val drawerSearchBarPosition: DrawerSearchBarPosition,
    val drawerViewType: DrawerViewType,
    val showDrawerSections: Boolean,
    val drawerSectionOrder: List<DrawerBrowseSection>,
    val hiddenDrawerSections: List<DrawerBrowseSection>,
    val appLibraryFolderColumns: Int,
    val iconTilePaddingDp: Int,
    val hideAppDrawerWidgetMenuBar: Boolean,
    val reshapeLegacyIcons: Boolean,
    val normalizeIconSizes: Boolean
)

@Immutable
data class AppDrawerSettingsSlice(
    val columns: Int,
    val searchBarPosition: DrawerSearchBarPosition,
    val sortMode: DrawerSortMode,
    val keyboardMode: DrawerKeyboardMode,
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
        transitionDurationMs = s.transitionDurationMs,
        themeFontStyle = s.themeFontStyle,
        themeTextScalePercent = s.themeTextScalePercent,
        themePrimaryTextOpacityPercent = s.themePrimaryTextOpacityPercent,
        themeSecondaryTextOpacityPercent = s.themeSecondaryTextOpacityPercent,
        homeTextOpacityPercent = s.homeTextOpacityPercent,
        surfaceOpacityPercent = s.surfaceOpacityPercent,
        widgetBlurEnabled = s.widgetBlurEnabled,
        widgetBlurRadiusDp = s.widgetBlurRadiusDp,
        widgetBlurVibrancyPercent = s.widgetBlurVibrancyPercent,
        widgetBlurGrainEnabled = s.widgetBlurGrainEnabled,
        cardCornerRadiusDp = s.cardCornerRadiusDp,
        iconShape = s.iconShape,
        themeColorOverrides = s.themeColorOverrides,
        surfaceColorOverrides = s.surfaceColorOverrides,
        lightThemeAdjustments = s.lightThemeAdjustments,
        darkThemeAdjustments = s.darkThemeAdjustments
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
    val needsWeather = s.showWeatherWidget && pages.any { page ->
        page.items.any { it is HomeItem.BuiltinWidget && it.type == BuiltinWidgetType.WEATHER_CALENDAR }
    }
    return WeatherEffectsSlice(
        anyHomeWidgetNeedsWeather = needsWeather,
        provider = s.weatherProvider,
        activeApiKey = s.activeWeatherApiKey,
        useFahrenheit = s.weatherUseFahrenheit,
        manualLocation = s.weatherManualLocation,
        updateIntervalMinutes = s.weatherUpdateIntervalMinutes,
        includeSunTimes = s.weatherShowSunrise || s.weatherShowSunset,
        includeDailySummary = s.weatherShowHighLow || s.weatherShowPrecipitation
    )
}

internal fun LauncherState.toCalendarEffectsSlice(): CalendarEffectsSlice {
    val s = settings
    val needsCalendar = s.showCalendarWidget && pages.any { page ->
        page.items.any { it is HomeItem.BuiltinWidget && it.type == BuiltinWidgetType.WEATHER_CALENDAR }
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
        transparentNavigationBar = settings.transparentNavigationBar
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

internal fun LauncherState.toBuiltinWidgetBridgeSlice(
    precomputedHomePlaced: HomeScreenPlacedItems? = null
): BuiltinWidgetBridgeSlice {
    val s = settings
    val homePlaced = precomputedHomePlaced ?: homeScreenPlacedItems()
    return BuiltinWidgetBridgeSlice(
        folders = folders,
        pinnedShortcuts = pinnedShortcuts,
        cachedContacts = cachedContacts,
        drawerFolderIds = drawerFolderIds,
        drawerShortcutIds = drawerShortcutIds,
        drawerContactLookupKeys = drawerContactLookupKeys,
        pinnedDrawerItemOrder = pinnedDrawerItemOrder,
        hiddenDrawerItemKeys = hiddenDrawerItemKeys,
        usageStats = usageStats,
        homeScreenPlacedItems = homePlaced,
        widgetPaddingDp = s.widgetPaddingDp,
        lockLayoutEditing = s.lockLayoutEditing,
        subGridPositioning = s.subGridPositioning,
        iconShape = s.iconShape,
        iconSizePercent = s.iconSizePercent,
        compactChipSizePercent = s.compactChipSizePercent,
        compactChipCornerRadiusDp = s.compactChipCornerRadiusDp,
        folderSortMode = s.folderSortMode,
        showFrequentFolderInDrawer = s.showFrequentFolderInDrawer,
        showNotificationsFolderInDrawer = s.showNotificationsFolderInDrawer,
        showOtherAppsFolderInDrawer = s.showOtherAppsFolderInDrawer,
        drawerSortMode = s.drawerSortMode,
        dockTokens = s.dockTokens,
        dockShowBackground = s.dockShowBackground,
        dockIconSizePercent = s.dockIconSizePercent,
        drawerColumns = s.drawerColumns,
        drawerSearchBarPosition = s.drawerSearchBarPosition,
        drawerViewType = s.drawerViewType,
        showDrawerSections = s.showDrawerSections,
        drawerSectionOrder = s.drawerSectionOrder,
        hiddenDrawerSections = s.hiddenDrawerSections,
        appLibraryFolderColumns = s.appLibraryFolderColumns,
        iconTilePaddingDp = s.iconTilePaddingDp,
        hideAppDrawerWidgetMenuBar = s.hideAppDrawerWidgetMenuBar,
        reshapeLegacyIcons = s.reshapeLegacyIcons,
        normalizeIconSizes = s.normalizeIconSizes
    )
}

internal fun LauncherState.toAppDrawerSettingsSlice(): AppDrawerSettingsSlice {
    val s = settings
    return AppDrawerSettingsSlice(
        columns = s.drawerColumns,
        searchBarPosition = s.drawerSearchBarPosition,
        sortMode = s.drawerSortMode,
        keyboardMode = s.drawerKeyboardMode,
        azPadDimBackground = s.drawerAzPadDimBackground,
        azPadWidthPercent = s.drawerAzPadWidthPercent
    )
}


