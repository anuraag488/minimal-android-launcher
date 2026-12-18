package com.anu.launcher.data

import com.anu.launcher.model.BadgeCornerPosition
import com.anu.launcher.model.CalendarWidgetConfig
import com.anu.launcher.model.CompactChipConfig
import com.anu.launcher.model.DrawerAzPadPosition
import com.anu.launcher.model.DrawerAzRailPosition
import com.anu.launcher.model.DrawerControlBarButton
import com.anu.launcher.model.DrawerKeyboardMode
import com.anu.launcher.model.DrawerLayoutConfig
import com.anu.launcher.model.DrawerLayoutStyle
import com.anu.launcher.model.DrawerScrollMode
import com.anu.launcher.model.DrawerScrollTopPosition
import com.anu.launcher.model.DrawerSearchBarPosition
import com.anu.launcher.model.DrawerSectionOption
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.FloatingSearchExtraButton
import com.anu.launcher.model.FloatingSearchGestureAction
import com.anu.launcher.model.FolderGridConfig
import com.anu.launcher.model.FolderSortMode
import com.anu.launcher.model.HideFolderAppsMode
import com.anu.launcher.model.HomeGestureAction
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.IconAppearanceConfig
import com.anu.launcher.model.IconBadgeConfig
import com.anu.launcher.model.IconBadgeType
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.model.MostUsedConfig
import com.anu.launcher.model.NotificationCardSearchPosition
import com.anu.launcher.model.NotificationSwipeAction
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.RecentSearchConfig
import com.anu.launcher.model.RecentSearchStyleOption
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.ThemeAccentOption
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.ThemeContrastOption
import com.anu.launcher.model.ThemeFontStyleOption
import com.anu.launcher.model.ThemeModeOption
import com.anu.launcher.model.ThemeMotionStyleOption
import com.anu.launcher.model.ThemeSurfaceTintOption
import com.anu.launcher.model.WallpaperColorSource
import com.anu.launcher.model.WallpaperThemeVariant
import com.anu.launcher.model.WeatherConfig
import com.anu.launcher.model.WeatherProviderOption
import kotlinx.serialization.Serializable

@Serializable
internal data class LauncherSettingsDto(
    val showPageIndicator: Boolean = true,
    val autoRemoveEmptyPages: Boolean = false,
    val homeHorizontalMarginDp: Int = LayoutSpacingConfig.DEFAULT_HOME_HORIZONTAL_MARGIN_DP,
    val homeVerticalMarginDp: Int = LayoutSpacingConfig.DEFAULT_HOME_VERTICAL_MARGIN_DP,
    val iconTilePaddingDp: Int = LayoutSpacingConfig.DEFAULT_ICON_TILE_PADDING_DP,
    val widgetPaddingDp: Int = LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP,
    val hideFolderAppsMode: String? = null,
    val hideHomeAppsInDrawer: Boolean = false,
    val hideFolderAppsInDrawerHighlights: Boolean = true,
    val showFolderSections: Boolean = false,
    val folderColumns: Int = FolderGridConfig.DEFAULT_COLUMNS,
    val folderRows: Int = FolderGridConfig.DEFAULT_ROWS,
    val folderSortMode: String? = null,
    val homeColumns: Int = HomeGridConfig.DEFAULT_COLUMNS,
    val homeRows: Int = HomeGridConfig.DEFAULT_ROWS,
    val drawerColumns: Int = HomeGridConfig.DEFAULT_DRAWER_COLUMNS,
    val drawerLayoutStyle: String? = null,
    val compactChipSizePercent: Int = CompactChipConfig.DEFAULT_SIZE_PERCENT,
    val compactChipCornerRadiusDp: Int = CompactChipConfig.DEFAULT_CORNER_RADIUS_DP,
    val drawerCompactChipColumns: Int = CompactChipConfig.DEFAULT_COLUMNS,
    val drawerHeightPercent: Int = DrawerLayoutConfig.DEFAULT_HEIGHT_PERCENT,
    val drawerScrollToExpandHeight: Boolean = true,
    val drawerScrollMode: String? = null,
    val drawerSearchBarPosition: String? = null,
    val showDrawerBottomBar: Boolean = true,
    val drawerBottomBarOrder: List<String>? = null,
    val hiddenDrawerBottomBarButtons: List<String> = emptyList(),
    val drawerKeyboardMode: String? = null,
    val drawerAzRailPosition: String? = null,
    val drawerAzPadPosition: String? = null,
    val drawerAzPadWidthPercent: Int = DrawerLayoutConfig.DEFAULT_AZ_PAD_WIDTH_PERCENT,
    val drawerAzPadDimBackground: Boolean = false,
    val drawerScrollTopPosition: String? = null,
    val drawerSortMode: String? = null,
    val resetDrawerSortOnBack: Boolean = true,
    val subGridPositioning: Boolean = true,
    val lockLayoutEditing: Boolean = false,
    val showNotificationsInNotificationCard: Boolean = true,
    val showWeatherCalendarCard: Boolean = true,
    val showAppDrawerInSmartHub: Boolean = false,
    val smartHubAppDrawerHeightDp: Int = NotificationWidgetConfig.DEFAULT_SMART_HUB_DRAWER_HEIGHT_DP,
    val pinWeatherCalendarInNotificationCard: Boolean = false,
    val showNotificationBadges: Boolean = true,
    val openNotificationDialogOnAppTap: Boolean = false,
    val hideOngoingNotifications: Boolean = false,
    val notificationSwipeLeftAction: String? = null,
    val notificationSwipeRightAction: String? = null,
    val notificationSnoozeMinutes: Int = NotificationWidgetConfig.DEFAULT_SNOOZE_MINUTES,
    val showNotificationCloseButton: Boolean = true,
    val showNotificationSnoozeButton: Boolean = true,
    val notificationCloseButtonOnLeft: Boolean = false,
    val notificationControlButtonScalePercent: Int = NotificationWidgetConfig.DEFAULT_CONTROL_BUTTON_SCALE_PERCENT,
    val notificationActionButtonScalePercent: Int = NotificationWidgetConfig.DEFAULT_ACTION_BUTTON_SCALE_PERCENT,
    val notificationCornerRadiusDp: Int = NotificationWidgetConfig.DEFAULT_CORNER_RADIUS_DP,
    val notificationTextScalePercent: Int = NotificationWidgetConfig.DEFAULT_TEXT_SCALE_PERCENT,
    val notificationHeaderTextScalePercent: Int = NotificationWidgetConfig.DEFAULT_ELEMENT_TEXT_SCALE_PERCENT,
    val notificationTitleTextScalePercent: Int = NotificationWidgetConfig.DEFAULT_ELEMENT_TEXT_SCALE_PERCENT,
    val notificationBodyTextScalePercent: Int = NotificationWidgetConfig.DEFAULT_ELEMENT_TEXT_SCALE_PERCENT,
    val notificationImageScalePercent: Int = NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT,
    val notificationAppIconScalePercent: Int = NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT,
    val notificationThumbScalePercent: Int = NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT,
    val notificationBigPictureScalePercent: Int = NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT,
    val notificationChatPhotoScalePercent: Int = NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT,
    val notificationItemSpacingDp: Int = NotificationWidgetConfig.DEFAULT_ITEM_SPACING_DP,
    val smartHubContainerSpacingDp: Int = NotificationWidgetConfig.DEFAULT_CONTAINER_SPACING_DP,
    val notificationCardPaddingDp: Int = NotificationWidgetConfig.DEFAULT_CARD_PADDING_DP,
    val hideNotificationCardBackground: Boolean = false,
    val showNotificationCardHeader: Boolean = true,
    val notificationMaxVisibleCount: Int = NotificationWidgetConfig.DEFAULT_MAX_VISIBLE_COUNT,
    val autoCollapseEmptyNotifications: Boolean = false,
    val groupNotificationsByApp: Boolean = false,
    val notificationHistoryEnabled: Boolean = true,
    val notificationHistoryLimit: Int = NotificationWidgetConfig.DEFAULT_HISTORY_LIMIT,
    val notificationCardSearchPosition: String? = null,
    val floatingSearchTapAction: String? = null,
    val floatingSearchLongPressAction: String? = null,
    val floatingSearchSwipeUpAction: String? = null,
    val floatingSearchSlideAction: String? = null,
    val floatingSearchButtonOrder: List<String> = emptyList(),
    val smartHubSectionOrder: List<String> = emptyList(),
    val collapseAutoCollapseContainersOnBack: Boolean = true,
    val smartHubStickyContainerHeaders: Boolean = true,
    val smartHubPinCollapsedScrolledHeaders: Boolean = false,
    val pinNotificationsInSmartHub: Boolean = false,
    val notificationIncludePackages: List<String> = emptyList(),
    val notificationExcludePackages: List<String> = emptyList(),
    val showMostUsedFolderInDrawer: Boolean = true,
    val showNotificationsFolderInDrawer: Boolean = true,
    val notificationsFolderSortMode: String? = null,
    val notificationsFolderGridColumns: Int? = null,
    val notificationsFolderGridRows: Int? = null,
    val showDrawerSections: Boolean = false,
    val drawerSectionOrder: List<String>? = null,
    val hiddenDrawerSections: List<String> = emptyList(),
    val showMostUsedFolderSections: Boolean = false,
    val mostUsedFolderSortMode: String? = null,
    val mostUsedFolderGridColumns: Int? = null,
    val mostUsedFolderGridRows: Int? = null,
    val mostUsedIncludeApps: Boolean = true,
    val mostUsedIncludeShortcuts: Boolean = true,
    val mostUsedIncludeContacts: Boolean = true,
    val mostUsedDrawerLimit: Int = MostUsedConfig.DEFAULT_DRAWER_LIMIT,
    val mostUsedFolderLimit: Int = SmartFolders.SMART_FOLDER_APP_LIMIT,
    val recentSearchIncludeApps: Boolean = true,
    val recentSearchIncludeShortcuts: Boolean = true,
    val recentSearchIncludeContacts: Boolean = true,
    val recentSearchIncludeFolders: Boolean = true,
    val recentSearchLimit: Int = RecentSearchConfig.DEFAULT_LIMIT,
    val recentSearchStyle: String? = null,
    val iconSizePercent: Int = IconAppearanceConfig.DEFAULT_SIZE_PERCENT,
    val iconLabelSizeSp: Int = IconAppearanceConfig.DEFAULT_LABEL_SIZE_SP,
    val showIconLabelBackground: Boolean = false,
    val iconShape: String? = null,
    val normalizeIconSizes: Boolean = true,
    val reshapeLegacyIcons: Boolean = true,
    val enableDebugLogging: Boolean = false,
    val iconBadgeSizePercent: Int = IconBadgeConfig.DEFAULT_SIZE_PERCENT,
    val iconBadgeOrder: List<String>? = null,
    val pinBadgeCorner: String? = null,
    val countBadgeCorner: String? = null,
    val linkBadgeCorner: String? = null,
    val shortcutBadgeCorner: String? = null,
    val showShortcutOwnerBadge: Boolean = true,
    val transparentStatusBar: Boolean = true,
    val transparentNavigationBar: Boolean = true,
    val themeMode: String? = null,
    val wallpaperThemeVariant: String? = null,
    val useAmoledInSystemDark: Boolean = false,
    val wallpaperColorSource: String? = null,
    val themeAccent: String? = null,
    val themeContrast: String? = null,
    val themeSurfaceTint: String? = null,
    val themeMotionStyle: String? = null,
    val themeFontStyle: String? = null,
    val surfaceOpacityPercent: Int = ThemeAppearanceConfig.DEFAULT_SURFACE_OPACITY_PERCENT,
    val glassBlurRadiusDp: Int = ThemeAppearanceConfig.DEFAULT_GLASS_BLUR_RADIUS_DP,
    val widgetBlurEnabled: Boolean = false,
    val widgetBlurRadiusDp: Int = ThemeAppearanceConfig.DEFAULT_WIDGET_BLUR_RADIUS_DP,
    val widgetBlurVibrancyPercent: Int = ThemeAppearanceConfig.DEFAULT_GLASS_VIBRANCY_PERCENT,
    val widgetBlurGrainEnabled: Boolean = true,
    val showWidgetBorders: Boolean = true,
    val showWeatherInNotificationCard: Boolean = true,
    val weatherProvider: String? = null,
    val weatherApiKey: String? = null,
    val openWeatherApiKey: String? = null,
    val weatherUseFahrenheit: Boolean = false,
    val weatherManualLocation: String = "",
    val weatherUpdateIntervalMinutes: Int = WeatherConfig.DEFAULT_UPDATE_INTERVAL_MINUTES,
    val weatherShowFeelsLike: Boolean = true,
    val weatherShowHighLow: Boolean = true,
    val weatherShowHumidity: Boolean = false,
    val weatherShowPrecipitation: Boolean = false,
    val weatherShowWind: Boolean = false,
    val weatherShowSunrise: Boolean = false,
    val weatherShowSunset: Boolean = false,
    val showCalendarInNotificationCard: Boolean = true,
    val calendarEventCount: Int = CalendarWidgetConfig.DEFAULT_EVENT_COUNT,
    val doubleTapHomeAction: String? = null,
    val doubleTapHomeTarget: String = "",
    val swipeUpHomeAction: String? = null,
    val swipeUpHomeTarget: String = "",
    val swipeDownHomeAction: String? = null,
    val swipeDownHomeTarget: String = "",
    val drawerSwipeDownToClose: Boolean = true
)

internal fun LauncherSettingsDto?.toDomain(): LauncherSettings {
    val d = this ?: return LauncherSettings()
    return LauncherSettings(
        showPageIndicator = d.showPageIndicator,
        autoRemoveEmptyPages = d.autoRemoveEmptyPages,
        homeHorizontalMarginDp = d.homeHorizontalMarginDp.coerceIn(
            LayoutSpacingConfig.MIN_HOME_HORIZONTAL_MARGIN_DP,
            LayoutSpacingConfig.MAX_HOME_HORIZONTAL_MARGIN_DP
        ),
        homeVerticalMarginDp = d.homeVerticalMarginDp.coerceIn(
            LayoutSpacingConfig.MIN_HOME_VERTICAL_MARGIN_DP,
            LayoutSpacingConfig.MAX_HOME_VERTICAL_MARGIN_DP
        ),
        iconTilePaddingDp = d.iconTilePaddingDp.coerceIn(
            LayoutSpacingConfig.MIN_ICON_TILE_PADDING_DP,
            LayoutSpacingConfig.MAX_ICON_TILE_PADDING_DP
        ),
        widgetPaddingDp = d.widgetPaddingDp.coerceIn(
            LayoutSpacingConfig.MIN_WIDGET_PADDING_DP,
            LayoutSpacingConfig.MAX_WIDGET_PADDING_DP
        ),
        hideFolderAppsMode = HideFolderAppsMode.fromStorageKey(d.hideFolderAppsMode),
        hideHomeAppsInDrawer = d.hideHomeAppsInDrawer,
        hideFolderAppsInDrawerHighlights = d.hideFolderAppsInDrawerHighlights,
        showFolderSections = d.showFolderSections,
        folderColumns = FolderGridConfig.sanitizeColumns(d.folderColumns),
        folderRows = FolderGridConfig.sanitizeRows(d.folderRows),
        folderSortMode = FolderSortMode.fromStorageKey(d.folderSortMode),
        homeColumns = d.homeColumns.coerceIn(HomeGridConfig.MIN_COLUMNS, HomeGridConfig.MAX_COLUMNS),
        homeRows = d.homeRows.coerceIn(HomeGridConfig.MIN_ROWS, HomeGridConfig.MAX_ROWS),
        drawerColumns = d.drawerColumns.coerceIn(HomeGridConfig.MIN_DRAWER_COLUMNS, HomeGridConfig.MAX_DRAWER_COLUMNS),
        drawerLayoutStyle = DrawerLayoutStyle.fromStorageKey(d.drawerLayoutStyle),
        compactChipSizePercent = CompactChipConfig.sanitizeSizePercent(d.compactChipSizePercent),
        compactChipCornerRadiusDp = CompactChipConfig.sanitizeCornerRadiusDp(d.compactChipCornerRadiusDp),
        drawerCompactChipColumns = CompactChipConfig.sanitizeColumns(d.drawerCompactChipColumns),
        drawerHeightPercent = d.drawerHeightPercent.coerceIn(
            DrawerLayoutConfig.MIN_HEIGHT_PERCENT,
            DrawerLayoutConfig.MAX_HEIGHT_PERCENT
        ),
        drawerScrollToExpandHeight = d.drawerScrollToExpandHeight,
        drawerScrollMode = DrawerScrollMode.fromStorageKey(d.drawerScrollMode),
        drawerSearchBarPosition = DrawerSearchBarPosition.fromStorageKey(d.drawerSearchBarPosition),
        showDrawerBottomBar = d.showDrawerBottomBar,
        drawerBottomBarOrder = DrawerControlBarButton.sanitizeOrder(
            d.drawerBottomBarOrder?.mapNotNull { DrawerControlBarButton.fromStorageKeyOrNull(it) }
        ),
        hiddenDrawerBottomBarButtons = d.hiddenDrawerBottomBarButtons
            .mapNotNullTo(linkedSetOf()) { DrawerControlBarButton.fromStorageKeyOrNull(it) },
        drawerKeyboardMode = DrawerKeyboardMode.fromStorageKey(d.drawerKeyboardMode),
        drawerAzRailPosition = DrawerAzRailPosition.fromStorageKey(d.drawerAzRailPosition),
        drawerAzPadPosition = DrawerAzPadPosition.fromStorageKey(d.drawerAzPadPosition),
        drawerAzPadWidthPercent = d.drawerAzPadWidthPercent.coerceIn(
            DrawerLayoutConfig.MIN_AZ_PAD_WIDTH_PERCENT,
            DrawerLayoutConfig.MAX_AZ_PAD_WIDTH_PERCENT
        ),
        drawerAzPadDimBackground = d.drawerAzPadDimBackground,
        drawerScrollTopPosition = DrawerScrollTopPosition.fromStorageKey(d.drawerScrollTopPosition),
        drawerSortMode = DrawerSortMode.fromStorageKey(d.drawerSortMode),
        resetDrawerSortOnBack = d.resetDrawerSortOnBack,
        subGridPositioning = d.subGridPositioning,
        lockLayoutEditing = d.lockLayoutEditing,
        showNotificationsInNotificationCard = d.showNotificationsInNotificationCard,
        showWeatherCalendarCard = d.showWeatherCalendarCard,
        showAppDrawerInSmartHub = d.showAppDrawerInSmartHub,
        smartHubAppDrawerHeightDp = d.smartHubAppDrawerHeightDp.coerceIn(
            NotificationWidgetConfig.MIN_SMART_HUB_DRAWER_HEIGHT_DP,
            NotificationWidgetConfig.MAX_SMART_HUB_DRAWER_HEIGHT_DP
        ),
        pinWeatherCalendarInNotificationCard = d.pinWeatherCalendarInNotificationCard,
        showNotificationBadges = d.showNotificationBadges,
        openNotificationDialogOnAppTap = d.openNotificationDialogOnAppTap,
        hideOngoingNotifications = d.hideOngoingNotifications,
        notificationSwipeLeftAction = NotificationSwipeAction.fromStorageKey(
            d.notificationSwipeLeftAction,
            NotificationSwipeAction.DISMISS
        ),
        notificationSwipeRightAction = NotificationSwipeAction.fromStorageKey(
            d.notificationSwipeRightAction,
            NotificationSwipeAction.DISMISS
        ),
        notificationSnoozeMinutes = d.notificationSnoozeMinutes.coerceIn(
            NotificationWidgetConfig.MIN_SNOOZE_MINUTES,
            NotificationWidgetConfig.MAX_SNOOZE_MINUTES
        ),
        showNotificationCloseButton = d.showNotificationCloseButton,
        showNotificationSnoozeButton = d.showNotificationSnoozeButton,
        notificationCloseButtonOnLeft = d.notificationCloseButtonOnLeft,
        notificationControlButtonScalePercent = d.notificationControlButtonScalePercent.coerceIn(
            NotificationWidgetConfig.MIN_CONTROL_BUTTON_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_CONTROL_BUTTON_SCALE_PERCENT
        ),
        notificationActionButtonScalePercent = d.notificationActionButtonScalePercent.coerceIn(
            NotificationWidgetConfig.MIN_ACTION_BUTTON_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_ACTION_BUTTON_SCALE_PERCENT
        ),
        notificationCornerRadiusDp = d.notificationCornerRadiusDp.coerceIn(
            NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
            NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
        ),
        notificationTextScalePercent = d.notificationTextScalePercent.coerceIn(
            NotificationWidgetConfig.MIN_TEXT_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_TEXT_SCALE_PERCENT
        ),
        notificationHeaderTextScalePercent = d.notificationHeaderTextScalePercent.coerceIn(
            NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT
        ),
        notificationTitleTextScalePercent = d.notificationTitleTextScalePercent.coerceIn(
            NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT
        ),
        notificationBodyTextScalePercent = d.notificationBodyTextScalePercent.coerceIn(
            NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT
        ),
        notificationImageScalePercent = d.notificationImageScalePercent.coerceIn(
            NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT
        ),
        notificationAppIconScalePercent = d.notificationAppIconScalePercent.coerceIn(
            NotificationWidgetConfig.MIN_APP_ICON_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_APP_ICON_SCALE_PERCENT
        ),
        notificationThumbScalePercent = d.notificationThumbScalePercent.coerceIn(
            NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT
        ),
        notificationBigPictureScalePercent = d.notificationBigPictureScalePercent.coerceIn(
            NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT
        ),
        notificationChatPhotoScalePercent = d.notificationChatPhotoScalePercent.coerceIn(
            NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT,
            NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT
        ),
        notificationItemSpacingDp = d.notificationItemSpacingDp.coerceIn(
            NotificationWidgetConfig.MIN_ITEM_SPACING_DP,
            NotificationWidgetConfig.MAX_ITEM_SPACING_DP
        ),
        smartHubContainerSpacingDp = d.smartHubContainerSpacingDp.coerceIn(
            NotificationWidgetConfig.MIN_CONTAINER_SPACING_DP,
            NotificationWidgetConfig.MAX_CONTAINER_SPACING_DP
        ),
        notificationCardPaddingDp = d.notificationCardPaddingDp.coerceIn(
            NotificationWidgetConfig.MIN_CARD_PADDING_DP,
            NotificationWidgetConfig.MAX_CARD_PADDING_DP
        ),
        hideNotificationCardBackground = d.hideNotificationCardBackground,
        showNotificationCardHeader = d.showNotificationCardHeader,
        notificationMaxVisibleCount = d.notificationMaxVisibleCount.coerceIn(
            NotificationWidgetConfig.MIN_MAX_VISIBLE_COUNT,
            NotificationWidgetConfig.MAX_MAX_VISIBLE_COUNT
        ),
        autoCollapseEmptyNotifications = d.autoCollapseEmptyNotifications,
        groupNotificationsByApp = d.groupNotificationsByApp,
        notificationHistoryEnabled = d.notificationHistoryEnabled,
        notificationHistoryLimit = d.notificationHistoryLimit.coerceIn(
            NotificationWidgetConfig.MIN_HISTORY_LIMIT,
            NotificationWidgetConfig.MAX_HISTORY_LIMIT
        ),
        notificationCardSearchPosition = NotificationCardSearchPosition.fromStorageKey(d.notificationCardSearchPosition),
        floatingSearchTapAction = FloatingSearchGestureAction.fromStorageKey(
            d.floatingSearchTapAction,
            FloatingSearchGestureAction.OPEN_DRAWER
        ),
        floatingSearchLongPressAction = FloatingSearchGestureAction.fromStorageKey(
            d.floatingSearchLongPressAction,
            FloatingSearchGestureAction.OPEN_SEARCH
        ),
        floatingSearchSwipeUpAction = FloatingSearchGestureAction.fromStorageKey(
            d.floatingSearchSwipeUpAction,
            FloatingSearchGestureAction.OPEN_AZ_PAD
        ),
        floatingSearchSlideAction = FloatingSearchGestureAction.fromStorageKey(
            d.floatingSearchSlideAction,
            FloatingSearchGestureAction.EXPAND_ACTIONS
        ),
        floatingSearchButtonOrder = FloatingSearchExtraButton.sanitizeOrder(
            d.floatingSearchButtonOrder.mapNotNull { FloatingSearchExtraButton.fromStorageKey(it) }
        ),
        smartHubSectionOrder = d.smartHubSectionOrder.filter { it.isNotBlank() }.distinct(),
        collapseAutoCollapseContainersOnBack = d.collapseAutoCollapseContainersOnBack,
        smartHubStickyContainerHeaders = d.smartHubStickyContainerHeaders,
        smartHubPinCollapsedScrolledHeaders = d.smartHubPinCollapsedScrolledHeaders,
        pinNotificationsInSmartHub = d.pinNotificationsInSmartHub,
        notificationIncludePackages = d.notificationIncludePackages.filter { it.isNotBlank() }.distinct(),
        notificationExcludePackages = d.notificationExcludePackages.filter { it.isNotBlank() }.distinct(),
        showMostUsedFolderInDrawer = d.showMostUsedFolderInDrawer,
        showNotificationsFolderInDrawer = d.showNotificationsFolderInDrawer,
        notificationsFolderSortMode = d.notificationsFolderSortMode
            ?.let { FolderSortMode.fromStorageKeyOrNull(it) }
            ?.takeIf { it == FolderSortMode.NAME || it == FolderSortMode.USAGE },
        notificationsFolderGridColumns = d.notificationsFolderGridColumns?.let { FolderGridConfig.sanitizeColumns(it) },
        notificationsFolderGridRows = d.notificationsFolderGridRows?.let { FolderGridConfig.sanitizeRows(it) },
        showDrawerSections = d.showDrawerSections,
        drawerSectionOrder = DrawerSectionOption.sanitizeOrder(
            d.drawerSectionOrder?.mapNotNull { DrawerSectionOption.fromStorageKeyOrNull(it) }
        ),
        hiddenDrawerSections = d.hiddenDrawerSections
            .mapNotNullTo(linkedSetOf()) { DrawerSectionOption.fromStorageKeyOrNull(it) },
        showMostUsedFolderSections = d.showMostUsedFolderSections,
        mostUsedFolderSortMode = d.mostUsedFolderSortMode
            ?.let { FolderSortMode.fromStorageKeyOrNull(it) }
            ?.takeIf { it == FolderSortMode.NAME || it == FolderSortMode.USAGE },
        mostUsedFolderGridColumns = d.mostUsedFolderGridColumns?.let { FolderGridConfig.sanitizeColumns(it) },
        mostUsedFolderGridRows = d.mostUsedFolderGridRows?.let { FolderGridConfig.sanitizeRows(it) },
        mostUsedIncludeApps = d.mostUsedIncludeApps,
        mostUsedIncludeShortcuts = d.mostUsedIncludeShortcuts,
        mostUsedIncludeContacts = d.mostUsedIncludeContacts,
        mostUsedDrawerLimit = MostUsedConfig.sanitizeDrawerLimit(d.mostUsedDrawerLimit),
        mostUsedFolderLimit = d.mostUsedFolderLimit.coerceIn(
            SmartFolders.MIN_FOLDER_LIMIT,
            SmartFolders.MAX_FOLDER_LIMIT
        ),
        recentSearchIncludeApps = d.recentSearchIncludeApps,
        recentSearchIncludeShortcuts = d.recentSearchIncludeShortcuts,
        recentSearchIncludeContacts = d.recentSearchIncludeContacts,
        recentSearchIncludeFolders = d.recentSearchIncludeFolders,
        recentSearchLimit = d.recentSearchLimit.coerceIn(
            RecentSearchConfig.MIN_LIMIT,
            RecentSearchConfig.MAX_LIMIT
        ),
        recentSearchStyle = RecentSearchStyleOption.fromStorageKey(d.recentSearchStyle),
        iconSizePercent = d.iconSizePercent.coerceIn(
            IconAppearanceConfig.MIN_SIZE_PERCENT,
            IconAppearanceConfig.MAX_SIZE_PERCENT
        ),
        iconLabelSizeSp = d.iconLabelSizeSp.coerceIn(
            IconAppearanceConfig.MIN_LABEL_SIZE_SP,
            IconAppearanceConfig.MAX_LABEL_SIZE_SP
        ),
        showIconLabelBackground = d.showIconLabelBackground,
        iconShape = IconShapeOption.fromStorageKey(d.iconShape),
        normalizeIconSizes = d.normalizeIconSizes,
        reshapeLegacyIcons = d.reshapeLegacyIcons,
        iconBadgeSizePercent = IconBadgeConfig.sanitizeSizePercent(d.iconBadgeSizePercent),
        iconBadgeOrder = IconBadgeType.sanitizeOrder(
            d.iconBadgeOrder?.mapNotNull { IconBadgeType.fromStorageKeyOrNull(it) }
        ),
        pinBadgeCorner = BadgeCornerPosition.fromStorageKey(d.pinBadgeCorner, IconBadgeConfig.DEFAULT_PIN_CORNER),
        countBadgeCorner = BadgeCornerPosition.fromStorageKey(d.countBadgeCorner, IconBadgeConfig.DEFAULT_COUNT_CORNER),
        linkBadgeCorner = BadgeCornerPosition.fromStorageKey(d.linkBadgeCorner, IconBadgeConfig.DEFAULT_LINK_CORNER),
        shortcutBadgeCorner = BadgeCornerPosition.fromStorageKey(d.shortcutBadgeCorner, IconBadgeConfig.DEFAULT_SHORTCUT_CORNER),
        showShortcutOwnerBadge = d.showShortcutOwnerBadge,
        transparentStatusBar = d.transparentStatusBar,
        transparentNavigationBar = d.transparentNavigationBar,
        themeMode = ThemeModeOption.fromStorageKey(d.themeMode),
        wallpaperThemeVariant = WallpaperThemeVariant.fromStorageKey(d.wallpaperThemeVariant),
        useAmoledInSystemDark = d.useAmoledInSystemDark,
        wallpaperColorSource = WallpaperColorSource.fromStorageKey(d.wallpaperColorSource),
        themeAccent = ThemeAccentOption.fromStorageKey(d.themeAccent),
        themeContrast = ThemeContrastOption.fromStorageKey(d.themeContrast),
        themeSurfaceTint = ThemeSurfaceTintOption.fromStorageKey(d.themeSurfaceTint),
        themeMotionStyle = ThemeMotionStyleOption.fromStorageKey(d.themeMotionStyle),
        themeFontStyle = ThemeFontStyleOption.fromStorageKey(d.themeFontStyle),
        surfaceOpacityPercent = d.surfaceOpacityPercent.coerceIn(
            ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT,
            ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT
        ),
        glassBlurRadiusDp = d.glassBlurRadiusDp.coerceIn(
            ThemeAppearanceConfig.MIN_GLASS_BLUR_RADIUS_DP,
            ThemeAppearanceConfig.MAX_GLASS_BLUR_RADIUS_DP
        ),
        widgetBlurEnabled = d.widgetBlurEnabled,
        widgetBlurRadiusDp = d.widgetBlurRadiusDp.coerceIn(
            ThemeAppearanceConfig.MIN_WIDGET_BLUR_RADIUS_DP,
            ThemeAppearanceConfig.MAX_WIDGET_BLUR_RADIUS_DP
        ),
        widgetBlurVibrancyPercent = d.widgetBlurVibrancyPercent.coerceIn(
            ThemeAppearanceConfig.MIN_GLASS_VIBRANCY_PERCENT,
            ThemeAppearanceConfig.MAX_GLASS_VIBRANCY_PERCENT
        ),
        widgetBlurGrainEnabled = d.widgetBlurGrainEnabled,
        showWidgetBorders = d.showWidgetBorders,
        showWeatherInNotificationCard = d.showWeatherInNotificationCard,
        weatherProvider = WeatherProviderOption.fromStorageKey(d.weatherProvider),
        weatherApiKey = d.weatherApiKey.orEmpty(),
        openWeatherApiKey = d.openWeatherApiKey.orEmpty(),
        weatherUseFahrenheit = d.weatherUseFahrenheit,
        weatherManualLocation = d.weatherManualLocation,
        weatherUpdateIntervalMinutes = d.weatherUpdateIntervalMinutes.coerceIn(
            WeatherConfig.MIN_UPDATE_INTERVAL_MINUTES,
            WeatherConfig.MAX_UPDATE_INTERVAL_MINUTES
        ),
        weatherShowFeelsLike = d.weatherShowFeelsLike,
        weatherShowHighLow = d.weatherShowHighLow,
        weatherShowHumidity = d.weatherShowHumidity,
        weatherShowPrecipitation = d.weatherShowPrecipitation,
        weatherShowWind = d.weatherShowWind,
        weatherShowSunrise = d.weatherShowSunrise,
        weatherShowSunset = d.weatherShowSunset,
        showCalendarInNotificationCard = d.showCalendarInNotificationCard,
        calendarEventCount = d.calendarEventCount.coerceIn(
            CalendarWidgetConfig.MIN_EVENT_COUNT,
            CalendarWidgetConfig.MAX_EVENT_COUNT
        ),
        doubleTapHomeAction = HomeGestureAction.fromStorageKey(d.doubleTapHomeAction, HomeGestureAction.LOCK_SCREEN),
        doubleTapHomeTarget = d.doubleTapHomeTarget.trim(),
        swipeUpHomeAction = HomeGestureAction.fromStorageKey(d.swipeUpHomeAction, HomeGestureAction.OPEN_DRAWER),
        swipeUpHomeTarget = d.swipeUpHomeTarget.trim(),
        swipeDownHomeAction = HomeGestureAction.fromStorageKey(d.swipeDownHomeAction, HomeGestureAction.OPEN_SEARCH),
        swipeDownHomeTarget = d.swipeDownHomeTarget.trim(),
        drawerSwipeDownToClose = d.drawerSwipeDownToClose,
        enableDebugLogging = d.enableDebugLogging
    )
}

internal fun LauncherSettings.toDto(includeApiKeys: Boolean = true): LauncherSettingsDto = LauncherSettingsDto(
    showPageIndicator = showPageIndicator,
    autoRemoveEmptyPages = autoRemoveEmptyPages,
    homeHorizontalMarginDp = homeHorizontalMarginDp,
    homeVerticalMarginDp = homeVerticalMarginDp,
    iconTilePaddingDp = iconTilePaddingDp,
    widgetPaddingDp = widgetPaddingDp,
    hideFolderAppsMode = hideFolderAppsMode.storageKey,
    hideHomeAppsInDrawer = hideHomeAppsInDrawer,
    hideFolderAppsInDrawerHighlights = hideFolderAppsInDrawerHighlights,
    showFolderSections = showFolderSections,
    folderColumns = folderColumns,
    folderRows = folderRows,
    folderSortMode = folderSortMode.storageKey,
    homeColumns = homeColumns,
    homeRows = homeRows,
    drawerColumns = drawerColumns,
    drawerLayoutStyle = drawerLayoutStyle.storageKey,
    compactChipSizePercent = compactChipSizePercent,
    compactChipCornerRadiusDp = compactChipCornerRadiusDp,
    drawerCompactChipColumns = drawerCompactChipColumns,
    drawerHeightPercent = drawerHeightPercent,
    drawerScrollToExpandHeight = drawerScrollToExpandHeight,
    drawerScrollMode = drawerScrollMode.storageKey,
    drawerSearchBarPosition = drawerSearchBarPosition.storageKey,
    showDrawerBottomBar = showDrawerBottomBar,
    drawerBottomBarOrder = DrawerControlBarButton.sanitizeOrder(drawerBottomBarOrder).map { it.storageKey },
    hiddenDrawerBottomBarButtons = hiddenDrawerBottomBarButtons.map { it.storageKey },
    drawerKeyboardMode = drawerKeyboardMode.storageKey,
    drawerAzRailPosition = drawerAzRailPosition.storageKey,
    drawerAzPadPosition = drawerAzPadPosition.storageKey,
    drawerAzPadWidthPercent = drawerAzPadWidthPercent,
    drawerAzPadDimBackground = drawerAzPadDimBackground,
    drawerScrollTopPosition = drawerScrollTopPosition.storageKey,
    drawerSortMode = drawerSortMode.storageKey,
    resetDrawerSortOnBack = resetDrawerSortOnBack,
    subGridPositioning = subGridPositioning,
    lockLayoutEditing = lockLayoutEditing,
    showNotificationsInNotificationCard = showNotificationsInNotificationCard,
    showWeatherCalendarCard = showWeatherCalendarCard,
    showAppDrawerInSmartHub = showAppDrawerInSmartHub,
    smartHubAppDrawerHeightDp = smartHubAppDrawerHeightDp,
    pinWeatherCalendarInNotificationCard = pinWeatherCalendarInNotificationCard,
    showNotificationBadges = showNotificationBadges,
    openNotificationDialogOnAppTap = openNotificationDialogOnAppTap,
    hideOngoingNotifications = hideOngoingNotifications,
    notificationSwipeLeftAction = notificationSwipeLeftAction.storageKey,
    notificationSwipeRightAction = notificationSwipeRightAction.storageKey,
    notificationSnoozeMinutes = notificationSnoozeMinutes,
    showNotificationCloseButton = showNotificationCloseButton,
    showNotificationSnoozeButton = showNotificationSnoozeButton,
    notificationCloseButtonOnLeft = notificationCloseButtonOnLeft,
    notificationControlButtonScalePercent = notificationControlButtonScalePercent,
    notificationActionButtonScalePercent = notificationActionButtonScalePercent,
    notificationCornerRadiusDp = notificationCornerRadiusDp,
    notificationTextScalePercent = notificationTextScalePercent,
    notificationHeaderTextScalePercent = notificationHeaderTextScalePercent,
    notificationTitleTextScalePercent = notificationTitleTextScalePercent,
    notificationBodyTextScalePercent = notificationBodyTextScalePercent,
    notificationImageScalePercent = notificationImageScalePercent,
    notificationAppIconScalePercent = notificationAppIconScalePercent,
    notificationThumbScalePercent = notificationThumbScalePercent,
    notificationBigPictureScalePercent = notificationBigPictureScalePercent,
    notificationChatPhotoScalePercent = notificationChatPhotoScalePercent,
    notificationItemSpacingDp = notificationItemSpacingDp,
    smartHubContainerSpacingDp = smartHubContainerSpacingDp,
    notificationCardPaddingDp = notificationCardPaddingDp,
    hideNotificationCardBackground = hideNotificationCardBackground,
    showNotificationCardHeader = showNotificationCardHeader,
    notificationMaxVisibleCount = notificationMaxVisibleCount,
    autoCollapseEmptyNotifications = autoCollapseEmptyNotifications,
    groupNotificationsByApp = groupNotificationsByApp,
    notificationHistoryEnabled = notificationHistoryEnabled,
    notificationHistoryLimit = notificationHistoryLimit,
    notificationCardSearchPosition = notificationCardSearchPosition.storageKey,
    floatingSearchTapAction = floatingSearchTapAction.storageKey,
    floatingSearchLongPressAction = floatingSearchLongPressAction.storageKey,
    floatingSearchSwipeUpAction = floatingSearchSwipeUpAction.storageKey,
    floatingSearchSlideAction = floatingSearchSlideAction.storageKey,
    floatingSearchButtonOrder = FloatingSearchExtraButton.sanitizeOrder(floatingSearchButtonOrder).map { it.storageKey },
    smartHubSectionOrder = smartHubSectionOrder.distinct(),
    collapseAutoCollapseContainersOnBack = collapseAutoCollapseContainersOnBack,
    smartHubStickyContainerHeaders = smartHubStickyContainerHeaders,
    smartHubPinCollapsedScrolledHeaders = smartHubPinCollapsedScrolledHeaders,
    pinNotificationsInSmartHub = pinNotificationsInSmartHub,
    notificationIncludePackages = notificationIncludePackages.distinct(),
    notificationExcludePackages = notificationExcludePackages.distinct(),
    showMostUsedFolderInDrawer = showMostUsedFolderInDrawer,
    showNotificationsFolderInDrawer = showNotificationsFolderInDrawer,
    notificationsFolderSortMode = notificationsFolderSortMode?.storageKey,
    notificationsFolderGridColumns = notificationsFolderGridColumns,
    notificationsFolderGridRows = notificationsFolderGridRows,
    showDrawerSections = showDrawerSections,
    drawerSectionOrder = DrawerSectionOption.sanitizeOrder(drawerSectionOrder).map { it.storageKey },
    hiddenDrawerSections = hiddenDrawerSections.map { it.storageKey },
    showMostUsedFolderSections = showMostUsedFolderSections,
    mostUsedFolderSortMode = mostUsedFolderSortMode?.storageKey,
    mostUsedFolderGridColumns = mostUsedFolderGridColumns,
    mostUsedFolderGridRows = mostUsedFolderGridRows,
    mostUsedIncludeApps = mostUsedIncludeApps,
    mostUsedIncludeShortcuts = mostUsedIncludeShortcuts,
    mostUsedIncludeContacts = mostUsedIncludeContacts,
    mostUsedDrawerLimit = mostUsedDrawerLimit,
    mostUsedFolderLimit = mostUsedFolderLimit,
    recentSearchIncludeApps = recentSearchIncludeApps,
    recentSearchIncludeShortcuts = recentSearchIncludeShortcuts,
    recentSearchIncludeContacts = recentSearchIncludeContacts,
    recentSearchIncludeFolders = recentSearchIncludeFolders,
    recentSearchLimit = recentSearchLimit,
    recentSearchStyle = recentSearchStyle.storageKey,
    iconSizePercent = iconSizePercent,
    iconLabelSizeSp = iconLabelSizeSp,
    showIconLabelBackground = showIconLabelBackground,
    iconShape = iconShape.storageKey,
    normalizeIconSizes = normalizeIconSizes,
    reshapeLegacyIcons = reshapeLegacyIcons,
    enableDebugLogging = enableDebugLogging,
    iconBadgeSizePercent = iconBadgeSizePercent,
    iconBadgeOrder = IconBadgeType.sanitizeOrder(iconBadgeOrder).map { it.storageKey },
    pinBadgeCorner = pinBadgeCorner.storageKey,
    countBadgeCorner = countBadgeCorner.storageKey,
    linkBadgeCorner = linkBadgeCorner.storageKey,
    shortcutBadgeCorner = shortcutBadgeCorner.storageKey,
    showShortcutOwnerBadge = showShortcutOwnerBadge,
    transparentStatusBar = transparentStatusBar,
    transparentNavigationBar = transparentNavigationBar,
    themeMode = themeMode.storageKey,
    wallpaperThemeVariant = wallpaperThemeVariant.storageKey,
    useAmoledInSystemDark = useAmoledInSystemDark,
    wallpaperColorSource = wallpaperColorSource.storageKey,
    themeAccent = themeAccent.storageKey,
    themeContrast = themeContrast.storageKey,
    themeSurfaceTint = themeSurfaceTint.storageKey,
    themeMotionStyle = themeMotionStyle.storageKey,
    themeFontStyle = themeFontStyle.storageKey,
    surfaceOpacityPercent = surfaceOpacityPercent,
    glassBlurRadiusDp = glassBlurRadiusDp,
    widgetBlurEnabled = widgetBlurEnabled,
    widgetBlurRadiusDp = widgetBlurRadiusDp,
    widgetBlurVibrancyPercent = widgetBlurVibrancyPercent,
    widgetBlurGrainEnabled = widgetBlurGrainEnabled,
    showWidgetBorders = showWidgetBorders,
    showWeatherInNotificationCard = showWeatherInNotificationCard,
    weatherProvider = weatherProvider.storageKey,
    weatherApiKey = if (includeApiKeys) weatherApiKey else null,
    openWeatherApiKey = if (includeApiKeys) openWeatherApiKey else null,
    weatherUseFahrenheit = weatherUseFahrenheit,
    weatherManualLocation = weatherManualLocation,
    weatherUpdateIntervalMinutes = weatherUpdateIntervalMinutes,
    weatherShowFeelsLike = weatherShowFeelsLike,
    weatherShowHighLow = weatherShowHighLow,
    weatherShowHumidity = weatherShowHumidity,
    weatherShowPrecipitation = weatherShowPrecipitation,
    weatherShowWind = weatherShowWind,
    weatherShowSunrise = weatherShowSunrise,
    weatherShowSunset = weatherShowSunset,
    showCalendarInNotificationCard = showCalendarInNotificationCard,
    calendarEventCount = calendarEventCount,
    doubleTapHomeAction = doubleTapHomeAction.storageKey,
    doubleTapHomeTarget = doubleTapHomeTarget,
    swipeUpHomeAction = swipeUpHomeAction.storageKey,
    swipeUpHomeTarget = swipeUpHomeTarget,
    swipeDownHomeAction = swipeDownHomeAction.storageKey,
    swipeDownHomeTarget = swipeDownHomeTarget,
    drawerSwipeDownToClose = drawerSwipeDownToClose
)
