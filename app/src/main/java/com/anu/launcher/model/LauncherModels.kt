package com.anu.launcher.model
import kotlinx.serialization.Serializable
import com.anu.launcher.service.AppLockConfig
import androidx.compose.runtime.Immutable

@Immutable
@Serializable
data class LauncherSettings(
    val showPageIndicator: Boolean = true,
    val autoRemoveEmptyPages: Boolean = false,
    val homeHorizontalMarginDp: Int = LayoutSpacingConfig.DEFAULT_HOME_HORIZONTAL_MARGIN_DP,
    val homeVerticalMarginDp: Int = LayoutSpacingConfig.DEFAULT_HOME_VERTICAL_MARGIN_DP,
    val iconTilePaddingDp: Int = LayoutSpacingConfig.DEFAULT_ICON_TILE_PADDING_DP,
    val widgetPaddingDp: Int = LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP,
    val showFolderSections: Boolean = false,
    val folderColumns: Int = FolderGridConfig.DEFAULT_COLUMNS,
    val folderRows: Int = FolderGridConfig.DEFAULT_ROWS,
    val folderSortMode: FolderSortMode = FolderSortMode.USER_DEFINED,
    val homeColumns: Int = HomeGridConfig.DEFAULT_COLUMNS,
    val homeRows: Int = HomeGridConfig.DEFAULT_ROWS,
    val drawerColumns: Int = HomeGridConfig.DEFAULT_DRAWER_COLUMNS,
    val compactChipSizePercent: Int = CompactChipConfig.DEFAULT_SIZE_PERCENT,
    val compactChipCornerRadiusDp: Int = CompactChipConfig.DEFAULT_CORNER_RADIUS_DP,
    val drawerSearchBarPosition: DrawerSearchBarPosition = DrawerSearchBarPosition.TOP,
    val drawerKeyboardMode: DrawerKeyboardMode = DrawerKeyboardMode.SYSTEM,
    val drawerOneHandedEnabled: Boolean = false,
    val drawerOneHandedHeightPercent: Int = DrawerLayoutConfig.DEFAULT_ONE_HANDED_HEIGHT_PERCENT,
    val drawerOneHandedExpandOnScroll: Boolean = true,
    val drawerAzPadWidthPercent: Int = DrawerLayoutConfig.DEFAULT_AZ_PAD_WIDTH_PERCENT,
    val drawerAzPadDimBackground: Boolean = false,
    val drawerSortMode: DrawerSortMode = DrawerSortMode.SMART,
    val drawerViewType: DrawerViewType = DrawerViewType.GRID,
    val resetDrawerSortOnBack: Boolean = true,
    val showDrawerSections: Boolean = true,
    val drawerSectionOrder: List<DrawerBrowseSection> = DrawerBrowseSection.DEFAULT_ORDER,
    val hiddenDrawerSections: List<DrawerBrowseSection> = emptyList(),
    val subGridPositioning: Boolean = true,
    val allowOverlappingWidgets: Boolean = false,
    val lockLayoutEditing: Boolean = false,
    val showNotificationBadges: Boolean = true,
    val openNotificationDialogOnAppTap: Boolean = false,
    val hideOngoingNotifications: Boolean = false,
    val notificationSwipeLeftAction: NotificationSwipeAction = NotificationSwipeAction.DISMISS,
    val notificationSwipeRightAction: NotificationSwipeAction = NotificationSwipeAction.DISMISS,
    val notificationSnoozeMinutes: Int = NotificationWidgetConfig.DEFAULT_SNOOZE_MINUTES,
    val showNotificationCloseButton: Boolean = true,
    val showNotificationSnoozeButton: Boolean = true,
    val notificationCloseButtonOnLeft: Boolean = false,
    val notificationControlButtonScalePercent: Int = NotificationWidgetConfig.DEFAULT_CONTROL_BUTTON_SCALE_PERCENT,
    val notificationActionButtonScalePercent: Int = NotificationWidgetConfig.DEFAULT_ACTION_BUTTON_SCALE_PERCENT,
    val cardCornerRadiusDp: Int = NotificationWidgetConfig.DEFAULT_CORNER_RADIUS_DP,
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
    val notificationCardPaddingDp: Int = NotificationWidgetConfig.DEFAULT_CARD_PADDING_DP,
    val hideNotificationsBackground: Boolean = false,
    val showNotificationsHeader: Boolean = true,
    val notificationMaxVisibleCount: Int = NotificationWidgetConfig.DEFAULT_MAX_VISIBLE_COUNT,
    val autoCollapseEmptyNotifications: Boolean = false,
    val groupNotificationsByApp: Boolean = false,
    val notificationHistoryEnabled: Boolean = true,
    val notificationHistoryLimit: Int = NotificationWidgetConfig.DEFAULT_HISTORY_LIMIT,
    val dockTokens: List<String> = DockTokens.DEFAULT_TOKENS,
    val dockShowBackground: Boolean = false,
    val dockIconSizePercent: Int = DockAppearanceConfig.DEFAULT_ICON_SIZE_PERCENT,
    val hideAppDrawerWidgetMenuBar: Boolean = false,
    val collapseAutoCollapseWidgetsOnBack: Boolean = true,
    val stickyNotificationGroupHeaders: Boolean = true,
    val notificationIncludePackages: List<String> = emptyList(),
    val notificationExcludePackages: List<String> = emptyList(),
    val showFrequentFolderInDrawer: Boolean = true,
    val showNotificationsFolderInDrawer: Boolean = true,
    val showOtherAppsFolderInDrawer: Boolean = false,
    val notificationsFolderSortMode: FolderSortMode? = null,
    val notificationsFolderGridColumns: Int? = null,
    val notificationsFolderGridRows: Int? = null,
    val otherAppsFolderSortMode: FolderSortMode? = null,
    val otherAppsFolderGridColumns: Int? = null,
    val otherAppsFolderGridRows: Int? = null,
    val folderPreviewStyle: FolderPreviewStyle = FolderPreviewStyle.GRID_2X2,
    val appLibraryFolderColumns: Int = 2,
    val showFrequentFolderSections: Boolean = false,
    val frequentFolderSortMode: FolderSortMode? = null,
    val frequentFolderGridColumns: Int? = null,
    val frequentFolderGridRows: Int? = null,
    val frequentIncludeApps: Boolean = true,
    val frequentIncludeShortcuts: Boolean = true,
    val frequentIncludeContacts: Boolean = true,
    val frequentIncludeFolders: Boolean = false,
    val frequentDrawerLimit: Int = FrequentConfig.DEFAULT_DRAWER_LIMIT,
    val frequentFolderLimit: Int = SmartFolders.SMART_FOLDER_APP_LIMIT,
    val iconSizePercent: Int = IconAppearanceConfig.DEFAULT_SIZE_PERCENT,
    val iconLabelSizeSp: Int = IconAppearanceConfig.DEFAULT_LABEL_SIZE_SP,
    val showIconLabelBackground: Boolean = false,
    val iconShape: IconShapeOption = IconShapeOption.SYSTEM,
    val normalizeIconSizes: Boolean = true,
    val reshapeLegacyIcons: Boolean = true,
    val iconBadgeSizePercent: Int = IconBadgeConfig.DEFAULT_SIZE_PERCENT,
    val iconBadgeOrder: List<IconBadgeType> = IconBadgeType.DEFAULT_ORDER,
    val pinBadgeCorner: BadgeCornerPosition = IconBadgeConfig.DEFAULT_PIN_CORNER,
    val countBadgeCorner: BadgeCornerPosition = IconBadgeConfig.DEFAULT_COUNT_CORNER,
    val linkBadgeCorner: BadgeCornerPosition = IconBadgeConfig.DEFAULT_LINK_CORNER,
    val shortcutBadgeCorner: BadgeCornerPosition = IconBadgeConfig.DEFAULT_SHORTCUT_CORNER,
    val showShortcutOwnerBadge: Boolean = true,
    val transparentStatusBar: Boolean = true,
    val transparentNavigationBar: Boolean = true,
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
    val themePrimaryTextOpacityPercent: Int? = null,
    val themeSecondaryTextOpacityPercent: Int? = null,
    val homeTextOpacityPercent: Int? = null,
    val surfaceOpacityPercent: Int = ThemeAppearanceConfig.DEFAULT_SURFACE_OPACITY_PERCENT,
    val glassBlurRadiusDp: Int = ThemeAppearanceConfig.DEFAULT_GLASS_BLUR_RADIUS_DP,
    val blurBehindFolder: Boolean = true,
    val blurBehindAppDrawer: Boolean = true,
    val widgetBlurEnabled: Boolean = false,
    val widgetBlurRadiusDp: Int = ThemeAppearanceConfig.DEFAULT_WIDGET_BLUR_RADIUS_DP,
    val widgetBlurVibrancyPercent: Int = ThemeAppearanceConfig.DEFAULT_GLASS_VIBRANCY_PERCENT,
    val widgetBlurGrainEnabled: Boolean = true,
    val showWidgetBorders: Boolean = true,
    val themeColorOverrides: ThemeColorOverrides = ThemeColorOverrides(),
    val surfaceColorOverrides: LauncherSurfaceColorOverrides = LauncherSurfaceColorOverrides(),
    val lightThemeAdjustments: ThemeModeAdjustments = ThemeModeAdjustments(),
    val darkThemeAdjustments: ThemeModeAdjustments = ThemeModeAdjustments(),
    val showWeatherWidget: Boolean = true,
    val weatherProvider: WeatherProviderOption = WeatherProviderOption.GOOGLE,
    val weatherApiKey: String = "",
    val openWeatherApiKey: String = "",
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
    val weatherIconStyle: WeatherIconStyle = WeatherIconStyle.COLOR_VECTOR,
    val showCalendarWidget: Boolean = true,
    val calendarEventCount: Int = CalendarWidgetConfig.DEFAULT_EVENT_COUNT,
    val doubleTapHomeAction: HomeGestureAction = HomeGestureAction.LOCK_SCREEN,
    val doubleTapHomeTarget: String = "",
    val swipeUpHomeAction: HomeGestureAction = HomeGestureAction.OPEN_SEARCH,
    val swipeUpHomeTarget: String = "",
    val swipeDownHomeAction: HomeGestureAction = HomeGestureAction.OPEN_SEARCH,
    val swipeDownHomeTarget: String = "",
    val drawerSwipeDownToClose: Boolean = true,
    val directCallContacts: Boolean = false,
    val lockHiddenItemsVault: Boolean = false,
    val appLockTimeoutSeconds: Int = AppLockConfig.DEFAULT_TIMEOUT_SECONDS,
    val redactLockedAppNotifications: Boolean = true,
    val hidePrivateSpaceInDrawer: Boolean = false,
    val enableDebugLogging: Boolean = false
) {
    val activeWeatherApiKey: String
        get() = when (weatherProvider) {
            WeatherProviderOption.GOOGLE -> weatherApiKey
            WeatherProviderOption.OPEN_METEO -> ""
            WeatherProviderOption.OPEN_WEATHER_MAP -> openWeatherApiKey
        }

    val hasAnyWeatherApiKey: Boolean
        get() = weatherApiKey.isNotBlank() || openWeatherApiKey.isNotBlank()

    val subColumns: Int get() = homeColumns * HomeGridConfig.SUBGRID_SCALE
    val subRows: Int get() = homeRows * HomeGridConfig.SUBGRID_SCALE

    fun hasSplitThemeProfiles(): Boolean =
        !lightThemeAdjustments.isEmpty || !darkThemeAdjustments.isEmpty

    fun themeAdjustmentsFor(isDark: Boolean): ThemeModeAdjustments =
        if (isDark) darkThemeAdjustments else lightThemeAdjustments

    fun resolvedThemeColorOverrides(isDark: Boolean): ThemeColorOverrides {
        val mode = themeAdjustmentsFor(isDark).colorOverrides
        return if (!mode.isEmpty || hasSplitThemeProfiles()) mode else themeColorOverrides
    }

    fun resolvedSurfaceColorOverrides(isDark: Boolean): LauncherSurfaceColorOverrides {
        val modeSurface = themeAdjustmentsFor(isDark).surfaceColorOverrides
        val base = if (modeSurface.colorAndOpacityOverrideCount > 0 || hasSplitThemeProfiles()) {
            modeSurface
        } else {
            surfaceColorOverrides.withoutSharedMetrics()
        }
        return base.mergedWithSharedMetrics(surfaceColorOverrides)
    }

    fun resolvedSurfaceOpacityPercent(isDark: Boolean): Int =
        themeAdjustmentsFor(isDark).surfaceOpacityPercent ?: surfaceOpacityPercent

    fun resolvedPrimaryTextOpacityPercent(isDark: Boolean): Int? =
        themeAdjustmentsFor(isDark).primaryTextOpacityPercent
            ?: if (!hasSplitThemeProfiles()) themePrimaryTextOpacityPercent else null

    fun resolvedSecondaryTextOpacityPercent(isDark: Boolean): Int? =
        themeAdjustmentsFor(isDark).secondaryTextOpacityPercent
            ?: if (!hasSplitThemeProfiles()) themeSecondaryTextOpacityPercent else null

    fun resolvedHomeTextOpacityPercent(isDark: Boolean): Int? =
        themeAdjustmentsFor(isDark).homeTextOpacityPercent
            ?: if (!hasSplitThemeProfiles()) homeTextOpacityPercent else null

    fun resolvedHomeTextColorMode(isDark: Boolean): HomeTextColorMode =
        themeAdjustmentsFor(isDark).homeTextColorMode

    fun resolvedHomeTextShadowStrengthPercent(isDark: Boolean): Int? =
        themeAdjustmentsFor(isDark).homeTextShadowStrengthPercent

    val totalCustomThemeAdjustmentsCount: Int
        get() = if (hasSplitThemeProfiles()) {
            lightThemeAdjustments.overrideCount +
                darkThemeAdjustments.overrideCount +
                surfaceColorOverrides.sharedMetricsOverrideCount
        } else {
            themeColorOverrides.overrideCount +
                surfaceColorOverrides.overrideCount +
                (if (themePrimaryTextOpacityPercent != null) 1 else 0) +
                (if (themeSecondaryTextOpacityPercent != null) 1 else 0) +
                (if (homeTextOpacityPercent != null) 1 else 0)
        }

    fun toThemePresetConfig(): ThemePresetConfig = ThemePresetConfig(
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
        iconLabelSizeSp = iconLabelSizeSp,
        surfaceOpacityPercent = surfaceOpacityPercent,
        glassBlurRadiusDp = glassBlurRadiusDp,
        widgetBlurEnabled = widgetBlurEnabled,
        widgetBlurRadiusDp = widgetBlurRadiusDp,
        widgetBlurVibrancyPercent = widgetBlurVibrancyPercent,
        widgetBlurGrainEnabled = widgetBlurGrainEnabled,
        cardCornerRadiusDp = cardCornerRadiusDp,
        showWidgetBorders = showWidgetBorders,
        lightThemeAdjustments = lightThemeAdjustments,
        darkThemeAdjustments = darkThemeAdjustments,
        sharedSurfaceMetrics = surfaceColorOverrides.onlySharedMetrics()
    )

    fun withAppliedThemePreset(config: ThemePresetConfig): LauncherSettings = copy(
        themeMode = config.themeMode,
        transparentSurfaces = config.transparentSurfaces,
        useAmoledInDarkMode = config.useAmoledInDarkMode,
        themeAccent = config.themeAccent,
        themeSchemeStyle = config.themeSchemeStyle,
        customAccentColorArgb = config.customAccentColorArgb or (0xFF shl 24),
        wallpaperSwatchIndex = config.wallpaperSwatchIndex.coerceIn(0, ThemeAppearanceConfig.MAX_WALLPAPER_SWATCH_COUNT - 1),
        themeContrast = config.themeContrast,
        themeSurfaceTint = config.themeSurfaceTint,
        themeMotionStyle = config.themeMotionStyle,
        transitionDurationMs = config.transitionDurationMs.coerceIn(
            ThemeAppearanceConfig.MIN_TRANSITION_DURATION_MS,
            ThemeAppearanceConfig.MAX_TRANSITION_DURATION_MS
        ),
        themeFontStyle = config.themeFontStyle,
        themeTextScalePercent = config.themeTextScalePercent.coerceIn(
            ThemeAppearanceConfig.MIN_TEXT_SCALE_PERCENT,
            ThemeAppearanceConfig.MAX_TEXT_SCALE_PERCENT
        ),
        iconLabelSizeSp = config.iconLabelSizeSp.coerceIn(
            IconAppearanceConfig.MIN_LABEL_SIZE_SP,
            IconAppearanceConfig.MAX_LABEL_SIZE_SP
        ),
        surfaceOpacityPercent = config.surfaceOpacityPercent.coerceIn(
            ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT,
            ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT
        ),
        glassBlurRadiusDp = config.glassBlurRadiusDp.coerceIn(
            ThemeAppearanceConfig.MIN_GLASS_BLUR_RADIUS_DP,
            ThemeAppearanceConfig.MAX_GLASS_BLUR_RADIUS_DP
        ),
        widgetBlurEnabled = config.widgetBlurEnabled,
        widgetBlurRadiusDp = config.widgetBlurRadiusDp.coerceIn(
            ThemeAppearanceConfig.MIN_WIDGET_BLUR_RADIUS_DP,
            ThemeAppearanceConfig.MAX_WIDGET_BLUR_RADIUS_DP
        ),
        widgetBlurVibrancyPercent = config.widgetBlurVibrancyPercent.coerceIn(
            ThemeAppearanceConfig.MIN_GLASS_VIBRANCY_PERCENT,
            ThemeAppearanceConfig.MAX_GLASS_VIBRANCY_PERCENT
        ),
        widgetBlurGrainEnabled = config.widgetBlurGrainEnabled,
        cardCornerRadiusDp = config.cardCornerRadiusDp.coerceIn(
            NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
            NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
        ),
        showWidgetBorders = config.showWidgetBorders,
        themePrimaryTextOpacityPercent = null,
        themeSecondaryTextOpacityPercent = null,
        homeTextOpacityPercent = null,
        themeColorOverrides = ThemeColorOverrides(),
        surfaceColorOverrides = config.sharedSurfaceMetrics.onlySharedMetrics(),
        lightThemeAdjustments = config.lightThemeAdjustments,
        darkThemeAdjustments = config.darkThemeAdjustments
    )
}

@Immutable
@Serializable
data class LauncherState(
    val folders: Map<String, LauncherFolder> = emptyMap(),
    val drawerFolderIds: List<String> = emptyList(),
    val drawerShortcutIds: List<String> = emptyList(),
    val drawerContactLookupKeys: List<String> = emptyList(),
    val pinnedDrawerItemOrder: List<String> = emptyList(),
    val hiddenDrawerItemKeys: Set<String> = emptySet(),
    val lockedAppKeys: Set<String> = emptySet(),
    val pages: List<HomePage> = listOf(
        HomePage(
            id = "page_default",
            items = listOf(
                HomeItem.BuiltinWidget(
                    id = "builtin_default_wc",
                    type = BuiltinWidgetType.WEATHER_CALENDAR,
                    col = 0,
                    row = 0,
                    colSpan = 4 * HomeGridConfig.SUBGRID_SCALE,
                    rowSpan = BuiltinWidgetType.WEATHER_CALENDAR.defaultHomeRowSpan
                ),
                HomeItem.BuiltinWidget(
                    id = "builtin_default_notif",
                    type = BuiltinWidgetType.NOTIFICATIONS,
                    col = 0,
                    row = BuiltinWidgetType.WEATHER_CALENDAR.defaultHomeRowSpan,
                    colSpan = 4 * HomeGridConfig.SUBGRID_SCALE,
                    rowSpan = BuiltinWidgetType.NOTIFICATIONS.defaultHomeRowSpan
                )
            )
        )
    ),
    val primaryPageIndex: Int = 0,
    val settings: LauncherSettings = LauncherSettings(),
    val usageStats: Map<String, ItemUsageStats> = emptyMap(),
    val pinnedShortcuts: Map<String, PinnedShortcut> = emptyMap(),
    val cachedContacts: Map<String, CachedContact> = emptyMap(),
    val contactDefaultActions: Map<String, ContactDefaultAction> = emptyMap(),
    val rememberedAppLabels: Map<String, String> = emptyMap(),
    val notificationRules: List<NotificationRule> = emptyList(),
    val savedThemePresets: List<SavedThemePreset> = emptyList()
) {
    val subColumns: Int get() = settings.subColumns
    val subRows: Int get() = settings.subRows
    val safePrimaryPageIndex: Int get() = primaryPageIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0))

    fun pageMaxSubRows(page: HomePage): Int =
        if (page.verticalScrollEnabled) maxOf(subRows, HomeGridConfig.MAX_SCROLLABLE_SUB_ROWS) else subRows

    fun pageCanvasSubRows(page: HomePage, includeEditBuffer: Boolean = false): Int {
        if (!page.verticalScrollEnabled) return subRows
        val maxItemBottom = page.items
            .asSequence()
            .filter { it.pinMode == HomeItemPinMode.NONE }
            .maxOfOrNull { it.row + it.rowSpan }
            ?: 0
        val extraBuffer = if (includeEditBuffer) 2 * HomeGridConfig.SUBGRID_SCALE else 0
        val desired = maxOf(subRows + extraBuffer, maxItemBottom + extraBuffer)
        val finalRows = if (settings.subGridPositioning) {
            desired
        } else {
            ((desired + HomeGridConfig.SUBGRID_SCALE - 1) / HomeGridConfig.SUBGRID_SCALE) * HomeGridConfig.SUBGRID_SCALE
        }
        return finalRows.coerceIn(subRows, pageMaxSubRows(page))
    }

    fun hasActiveUsage(usageKey: String): Boolean =
        usageStats[usageKey]?.isActiveUsage == true

    fun topFrequentEntries(
        limit: Int,
        availableAppKeys: Set<String>? = null,
        nowMillis: Long = System.currentTimeMillis(),
        includeApps: Boolean = settings.frequentIncludeApps,
        includeShortcuts: Boolean = settings.frequentIncludeShortcuts,
        includeContacts: Boolean = settings.frequentIncludeContacts,
        includeFolders: Boolean = settings.frequentIncludeFolders
    ): List<FrequentEntry> {
        if (!includeApps && !includeShortcuts && !includeContacts && !includeFolders) return emptyList()
        return usageStats.entries
            .asSequence()
            .mapNotNull { (key, stats) ->
                val frecency = stats.frecencyScore(nowMillis)
                if (frecency <= 0.0) return@mapNotNull null
                val entry: FrequentEntry = when {
                    UsageKeys.isShortcutKey(key) -> {
                        if (!includeShortcuts) return@mapNotNull null
                        val sid = UsageKeys.shortcutIdFromKey(key) ?: return@mapNotNull null
                        if (sid !in pinnedShortcuts) return@mapNotNull null
                        FrequentEntry.Shortcut(sid)
                    }
                    UsageKeys.isContactKey(key) -> {
                        if (!includeContacts) return@mapNotNull null
                        val lookup = UsageKeys.contactLookupKeyFromKey(key) ?: return@mapNotNull null
                        val cached = cachedContacts[lookup] ?: return@mapNotNull null
                        FrequentEntry.Contact(cached)
                    }
                    UsageKeys.isFolderKey(key) -> {
                        if (!includeFolders) return@mapNotNull null
                        val fid = UsageKeys.folderIdFromKey(key) ?: return@mapNotNull null
                        if (SmartFolders.isSmartFolder(fid) || fid !in folders) return@mapNotNull null
                        FrequentEntry.Folder(fid)
                    }
                    else -> {
                        if (!includeApps) return@mapNotNull null
                        if (availableAppKeys != null && key !in availableAppKeys) return@mapNotNull null
                        FrequentEntry.App(key)
                    }
                }
                Triple(entry, frecency, stats.lastLaunchMillis)
            }
            .sortedWith(
                compareByDescending<Triple<FrequentEntry, Double, Long>> { it.second }
                    .thenByDescending { it.third }
                    .thenBy { it.first.usageKey }
            )
            .take(limit.coerceAtLeast(0))
            .map { it.first }
            .toList()
    }

    fun resolveFolder(
        folderId: String,
        availableAppKeys: Set<String>? = null,
        nowMillis: Long = System.currentTimeMillis(),
        notifiedAppKeys: List<String> = emptyList()
    ): LauncherFolder? {
        if (folderId == SmartFolders.FREQUENT_ID) {
            val topEntries = topFrequentEntries(settings.frequentFolderLimit, availableAppKeys, nowMillis)
            val appKeys = topEntries.filterIsInstance<FrequentEntry.App>().map { it.appKey }
            val shortcutIds = topEntries.filterIsInstance<FrequentEntry.Shortcut>().map { it.shortcutId }
            val contactKeys = topEntries.filterIsInstance<FrequentEntry.Contact>().map { it.contact.lookupKey }
            val childFolders = topEntries.filterIsInstance<FrequentEntry.Folder>().map { it.folderId }
            return LauncherFolder(
                id = SmartFolders.FREQUENT_ID,
                name = SmartFolders.FREQUENT_NAME,
                appKeys = appKeys,
                widgets = emptyList(),
                shortcutIds = shortcutIds,
                contactLookupKeys = contactKeys,
                childFolderIds = childFolders,
                sortMode = settings.frequentFolderSortMode,
                gridColumns = settings.frequentFolderGridColumns,
                gridRows = settings.frequentFolderGridRows,
                showSections = settings.showFrequentFolderSections
            )
        }
        if (folderId == SmartFolders.NOTIFICATIONS_ID) {
            val filteredKeys = if (availableAppKeys != null) {
                notifiedAppKeys.filter { it in availableAppKeys }
            } else {
                notifiedAppKeys
            }
            return LauncherFolder(
                id = SmartFolders.NOTIFICATIONS_ID,
                name = SmartFolders.NOTIFICATIONS_NAME,
                appKeys = filteredKeys,
                widgets = emptyList(),
                shortcutIds = emptyList(),
                contactLookupKeys = emptyList(),
                sortMode = settings.notificationsFolderSortMode,
                gridColumns = settings.notificationsFolderGridColumns,
                gridRows = settings.notificationsFolderGridRows,
                showSections = false
            )
        }
        if (folderId == SmartFolders.OTHER_APPS_ID) {
            val folderAppKeySet = HashSet<String>()
            folders.values.forEach { folderAppKeySet.addAll(it.appKeys) }
            val rawOtherKeys = availableAppKeys
                ?.filter { key -> key !in folderAppKeySet && !isAppHiddenInDrawer(key) }
                .orEmpty()
            val effectiveOtherSort = settings.otherAppsFolderSortMode ?: settings.folderSortMode
            val otherKeys = if (effectiveOtherSort == FolderSortMode.USAGE && rawOtherKeys.size > 1) {
                rawOtherKeys.sortedByDescending { key -> usageStats[key]?.effectiveScore(nowMillis) ?: 0.0 }
            } else {
                rawOtherKeys
            }
            return LauncherFolder(
                id = SmartFolders.OTHER_APPS_ID,
                name = SmartFolders.OTHER_APPS_NAME,
                appKeys = otherKeys,
                widgets = emptyList(),
                shortcutIds = emptyList(),
                contactLookupKeys = emptyList(),
                sortMode = settings.otherAppsFolderSortMode,
                gridColumns = settings.otherAppsFolderGridColumns,
                gridRows = settings.otherAppsFolderGridRows,
                showSections = false
            )
        }
        return folders[folderId]
    }

    fun isFolderInDrawer(folderId: String): Boolean = when (folderId) {
        SmartFolders.FREQUENT_ID -> settings.showFrequentFolderInDrawer
        SmartFolders.NOTIFICATIONS_ID -> settings.showNotificationsFolderInDrawer
        SmartFolders.OTHER_APPS_ID -> settings.showOtherAppsFolderInDrawer
        else -> folderId in drawerFolderIds
    }

    fun isFolderOnHome(folderId: String): Boolean =
        pages.any { page -> page.items.any { it is HomeItem.FolderRef && it.folderId == folderId } }

    fun isShortcutInDrawer(shortcutId: String): Boolean = shortcutId in drawerShortcutIds

    fun isContactInDrawer(lookupKey: String): Boolean = lookupKey in drawerContactLookupKeys

    val pinnedDrawerContactLookupKeys: List<String>
        get() = pinnedDrawerItemOrder.mapNotNull { DrawerPinnedItemKeys.contactLookupKeyFrom(it) }

    fun isContactPinnedInDrawer(lookupKey: String): Boolean =
        lookupKey in cachedContacts &&
            DrawerPinnedItemKeys.forContact(lookupKey) in pinnedDrawerItemOrder

    val pinnedDrawerShortcutIds: List<String>
        get() = pinnedDrawerItemOrder.mapNotNull { DrawerPinnedItemKeys.shortcutIdFrom(it) }
            .filter { it in pinnedShortcuts }

    fun isAppPinnedInDrawer(appKey: String): Boolean =
        DrawerPinnedItemKeys.forApp(appKey) in pinnedDrawerItemOrder

    fun isShortcutPinnedInDrawer(shortcutId: String): Boolean =
        shortcutId in pinnedShortcuts &&
            DrawerPinnedItemKeys.forShortcut(shortcutId) in pinnedDrawerItemOrder

    fun orderedPinnedDrawerItemTokens(): List<String> =
        pinnedDrawerItemOrder.filter { token ->
            DrawerPinnedItemKeys.appKeyFrom(token) != null ||
                DrawerPinnedItemKeys.shortcutIdFrom(token)?.let { it in pinnedShortcuts } == true ||
                DrawerPinnedItemKeys.contactLookupKeyFrom(token)?.let { it in cachedContacts } == true
        }

    fun isAppHiddenInDrawer(appKey: String): Boolean =
        DrawerHiddenItemKeys.forApp(appKey) in hiddenDrawerItemKeys

    fun isFolderHiddenInDrawer(folderId: String): Boolean =
        DrawerHiddenItemKeys.forFolder(folderId) in hiddenDrawerItemKeys

    fun isShortcutHiddenInDrawer(shortcutId: String): Boolean =
        DrawerHiddenItemKeys.forShortcut(shortcutId) in hiddenDrawerItemKeys

    fun isContactHiddenInDrawer(lookupKey: String): Boolean =
        DrawerHiddenItemKeys.forContact(lookupKey) in hiddenDrawerItemKeys

    fun isFolderLinked(folderId: String): Boolean =
        isFolderInDrawer(folderId) && isFolderOnHome(folderId)

    fun isFolderNestedInAnyParent(folderId: String): Boolean =
        folders.values.any { folderId in it.childFolderIds }

    fun parentFolderIdOf(folderId: String): String? =
        folders.values.firstOrNull { folderId in it.childFolderIds }?.id

    fun isDescendantFolder(ancestorId: String, candidateChildId: String): Boolean {
        if (ancestorId == candidateChildId) return true
        val visited = HashSet<String>()
        val queue = ArrayDeque<String>()
        queue.add(ancestorId)
        visited.add(ancestorId)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            val f = folders[cur] ?: continue
            for (childId in f.childFolderIds) {
                if (childId == candidateChildId) return true
                if (visited.add(childId)) queue.addLast(childId)
            }
        }
        return false
    }

    fun folderUsageScoreRecursive(folderId: String, nowMillis: Long = System.currentTimeMillis()): Double =
        computeFolderUsageScoreRecursive(
            folderId = folderId,
            folders = folders,
            usageStats = usageStats,
            nowMillis = nowMillis
        )

    fun collectAddedShortcuts(): List<PinnedShortcut> {
        val explicitShortcutIds = LinkedHashSet<String>().apply {
            addAll(drawerShortcutIds)
            addAll(pinnedDrawerShortcutIds)
            folders.values.forEach { addAll(it.shortcutIds) }
            pages.forEach { page ->
                page.items.filterIsInstance<HomeItem.PinnedShortcutRef>().forEach { add(it.shortcutId) }
            }
        }
        return explicitShortcutIds
            .mapNotNull { pinnedShortcuts[it] }
            .distinctBy { sc ->
                if (!sc.shortcutId.isNullOrBlank()) "${sc.packageName}/${sc.shortcutId}" else sc.id
            }
    }

    fun collectAddedContacts(): List<CachedContact> {
        val explicitContactKeys = LinkedHashSet<String>().apply {
            addAll(drawerContactLookupKeys)
            addAll(pinnedDrawerContactLookupKeys)
            folders.values.forEach { addAll(it.contactLookupKeys) }
            pages.forEach { page ->
                page.items.filterIsInstance<HomeItem.ContactRef>().forEach { add(it.lookupKey) }
            }
        }
        return explicitContactKeys.mapNotNull { cachedContacts[it] }
    }

    fun homeScreenPlacedItems(): HomeScreenPlacedItems {
        val appKeys = LinkedHashSet<String>()
        val shortcutIds = LinkedHashSet<String>()
        val contactKeys = LinkedHashSet<String>()
        val visitedFolders = HashSet<String>()
        val queue = ArrayDeque<String>()

        pages.forEach { page ->
            page.items.forEach { item ->
                when (item) {
                    is HomeItem.AppShortcut -> appKeys.add(item.appKey)
                    is HomeItem.PinnedShortcutRef -> shortcutIds.add(item.shortcutId)
                    is HomeItem.ContactRef -> contactKeys.add(item.lookupKey)
                    is HomeItem.FolderRef -> {
                        if (!SmartFolders.isSmartFolder(item.folderId) && visitedFolders.add(item.folderId)) {
                            queue.addLast(item.folderId)
                        }
                    }
                    else -> Unit
                }
            }
        }
        while (queue.isNotEmpty()) {
            val curId = queue.removeFirst()
            val f = folders[curId] ?: continue
            appKeys.addAll(f.appKeys)
            shortcutIds.addAll(f.shortcutIds)
            contactKeys.addAll(f.contactLookupKeys)
            for (childId in f.childFolderIds) {
                if (!SmartFolders.isSmartFolder(childId) && visitedFolders.add(childId)) {
                    queue.addLast(childId)
                }
            }
        }
        return HomeScreenPlacedItems(
            appKeys = appKeys,
            shortcutIds = shortcutIds,
            contactLookupKeys = contactKeys
        )
    }


    fun isAppLocked(appKey: String): Boolean = appKey in lockedAppKeys

    fun isPackageLocked(packageName: String): Boolean {
        if (packageName.isBlank() || lockedAppKeys.isEmpty()) return false
        val prefix = "$packageName/"
        return lockedAppKeys.any { it.startsWith(prefix) }
    }

}

@Immutable
data class HomeScreenPlacedItems(
    val appKeys: Set<String> = emptySet(),
    val shortcutIds: Set<String> = emptySet(),
    val contactLookupKeys: Set<String> = emptySet()
) {
    val isEmpty: Boolean
        get() = appKeys.isEmpty() && shortcutIds.isEmpty() && contactLookupKeys.isEmpty()

    fun toItemsWidgetTokens(): Set<String> = buildSet(appKeys.size + shortcutIds.size + contactLookupKeys.size) {
        appKeys.forEach { add("app:$it") }
        shortcutIds.forEach { add("shortcut:$it") }
        contactLookupKeys.forEach { add("contact:$it") }
    }
}



internal fun computeFolderUsageScoreRecursive(
    folderId: String,
    folders: Map<String, LauncherFolder>,
    usageStats: Map<String, ItemUsageStats>,
    nowMillis: Long = System.currentTimeMillis()
): Double {
    var best = 0.0
    val visited = HashSet<String>()
    val queue = ArrayDeque<String>()
    queue.add(folderId)
    visited.add(folderId)
    while (queue.isNotEmpty()) {
        val cur = queue.removeFirst()
        val f = folders[cur] ?: continue
        f.appKeys.forEach { key ->
            val s = usageStats[key]?.effectiveScore(nowMillis) ?: 0.0
            if (s > best) best = s
        }
        f.shortcutIds.forEach { sid ->
            val s = usageStats[UsageKeys.forShortcut(sid)]?.effectiveScore(nowMillis) ?: 0.0
            if (s > best) best = s
        }
        f.contactLookupKeys.forEach { lk ->
            val s = usageStats[UsageKeys.forContact(lk)]?.effectiveScore(nowMillis) ?: 0.0
            if (s > best) best = s
        }
        for (childId in f.childFolderIds) {
            if (visited.add(childId)) queue.addLast(childId)
        }
    }
    return best
}
