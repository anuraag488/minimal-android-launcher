package com.anu.launcher.model
import com.anu.launcher.service.AppLockConfig
import androidx.compose.runtime.Immutable

@Immutable
data class LauncherSettings(
    val showPageIndicator: Boolean = true,
    val autoRemoveEmptyPages: Boolean = false,
    val homeHorizontalMarginDp: Int = LayoutSpacingConfig.DEFAULT_HOME_HORIZONTAL_MARGIN_DP,
    val homeVerticalMarginDp: Int = LayoutSpacingConfig.DEFAULT_HOME_VERTICAL_MARGIN_DP,
    val iconTilePaddingDp: Int = LayoutSpacingConfig.DEFAULT_ICON_TILE_PADDING_DP,
    val widgetPaddingDp: Int = LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP,
    val hideFolderAppsMode: HideFolderAppsMode = HideFolderAppsMode.DRAWER_FOLDERS,
    val hideHomeAppsInDrawer: Boolean = false,
    val hideFolderAppsInDrawerHighlights: Boolean = true,
    val showFolderSections: Boolean = false,
    val folderColumns: Int = FolderGridConfig.DEFAULT_COLUMNS,
    val folderRows: Int = FolderGridConfig.DEFAULT_ROWS,
    val folderSortMode: FolderSortMode = FolderSortMode.USER_DEFINED,
    val homeColumns: Int = HomeGridConfig.DEFAULT_COLUMNS,
    val homeRows: Int = HomeGridConfig.DEFAULT_ROWS,
    val drawerColumns: Int = HomeGridConfig.DEFAULT_DRAWER_COLUMNS,
    val drawerLayoutStyle: DrawerLayoutStyle = DrawerLayoutStyle.ICON_GRID,
    val compactChipSizePercent: Int = CompactChipConfig.DEFAULT_SIZE_PERCENT,
    val compactChipCornerRadiusDp: Int = CompactChipConfig.DEFAULT_CORNER_RADIUS_DP,
    val drawerCompactChipColumns: Int = CompactChipConfig.DEFAULT_COLUMNS,
    val drawerHeightPercent: Int = DrawerLayoutConfig.DEFAULT_HEIGHT_PERCENT,
    val drawerScrollToExpandHeight: Boolean = true,
    val drawerScrollMode: DrawerScrollMode = DrawerScrollMode.CONTINUOUS,
    val drawerSearchBarPosition: DrawerSearchBarPosition = DrawerSearchBarPosition.TOP,
    val showDrawerBottomBar: Boolean = true,
    val drawerBottomBarOrder: List<DrawerControlBarButton> = DrawerControlBarButton.DEFAULT_ORDER,
    val hiddenDrawerBottomBarButtons: Set<DrawerControlBarButton> = emptySet(),
    val drawerKeyboardMode: DrawerKeyboardMode = DrawerKeyboardMode.SYSTEM,
    val drawerAzRailPosition: DrawerAzRailPosition = DrawerAzRailPosition.OFF,
    val drawerAzPadPosition: DrawerAzPadPosition = DrawerAzPadPosition.BOTTOM_CENTER,
    val drawerAzPadWidthPercent: Int = DrawerLayoutConfig.DEFAULT_AZ_PAD_WIDTH_PERCENT,
    val drawerAzPadDimBackground: Boolean = false,
    val drawerScrollTopPosition: DrawerScrollTopPosition = DrawerScrollTopPosition.RIGHT,
    val drawerSortMode: DrawerSortMode = DrawerSortMode.SMART,
    val resetDrawerSortOnBack: Boolean = true,
    val subGridPositioning: Boolean = true,
    val lockLayoutEditing: Boolean = false,
    val smartHubAppDrawerHeightDp: Int = NotificationWidgetConfig.DEFAULT_SMART_HUB_DRAWER_HEIGHT_DP,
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
    val smartHubContainerSpacingDp: Int = NotificationWidgetConfig.DEFAULT_CONTAINER_SPACING_DP,
    val smartHubPaddingDp: Int = NotificationWidgetConfig.DEFAULT_CARD_PADDING_DP,
    val hideSmartHubBackground: Boolean = false,
    val showNotificationsHeader: Boolean = true,
    val notificationMaxVisibleCount: Int = NotificationWidgetConfig.DEFAULT_MAX_VISIBLE_COUNT,
    val autoCollapseEmptyNotifications: Boolean = false,
    val groupNotificationsByApp: Boolean = false,
    val notificationHistoryEnabled: Boolean = true,
    val notificationHistoryLimit: Int = NotificationWidgetConfig.DEFAULT_HISTORY_LIMIT,
    val floatingSearchEnabled: Boolean = false,
    val floatingSearchPageScope: FloatingSearchPageScope = FloatingSearchPageScope.ALL_PAGES,
    val floatingSearchPageIds: Set<String> = emptySet(),
    val floatingSearchPosXFraction: Float = 0.94f,
    val floatingSearchPosYFraction: Float = 0.95f,
    val floatingSearchTapAction: FloatingSearchGestureAction = FloatingSearchGestureAction.OPEN_DRAWER,
    val floatingSearchLongPressAction: FloatingSearchGestureAction = FloatingSearchGestureAction.OPEN_SEARCH,
    val floatingSearchSwipeUpAction: FloatingSearchGestureAction = FloatingSearchGestureAction.OPEN_AZ_PAD,
    val floatingSearchSlideAction: FloatingSearchGestureAction = FloatingSearchGestureAction.EXPAND_ACTIONS,
    val floatingSearchButtonOrder: List<FloatingSearchExtraButton> = FloatingSearchExtraButton.DEFAULT_ORDER,
    val smartHubSectionOrder: List<String> = emptyList(),
    val collapseAutoCollapseContainersOnBack: Boolean = true,
    val smartHubStickyContainerHeaders: Boolean = true,
    val smartHubPinCollapsedScrolledHeaders: Boolean = false,
    val notificationIncludePackages: List<String> = emptyList(),
    val notificationExcludePackages: List<String> = emptyList(),
    val showMostUsedFolderInDrawer: Boolean = true,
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
    val showDrawerSections: Boolean = false,
    val drawerSectionOrder: List<DrawerSectionOption> = DrawerSectionOption.DEFAULT_ORDER,
    val hiddenDrawerSections: Set<DrawerSectionOption> = emptySet(),
    val showMostUsedFolderSections: Boolean = false,
    val mostUsedFolderSortMode: FolderSortMode? = null,
    val mostUsedFolderGridColumns: Int? = null,
    val mostUsedFolderGridRows: Int? = null,
    val mostUsedIncludeApps: Boolean = true,
    val mostUsedIncludeShortcuts: Boolean = true,
    val mostUsedIncludeContacts: Boolean = true,
    val mostUsedDrawerLimit: Int = MostUsedConfig.DEFAULT_DRAWER_LIMIT,
    val mostUsedFolderLimit: Int = SmartFolders.SMART_FOLDER_APP_LIMIT,
    val recentlyUsedIncludeApps: Boolean = true,
    val recentlyUsedIncludeShortcuts: Boolean = true,
    val recentlyUsedIncludeContacts: Boolean = true,
    val recentlyUsedIncludeFolders: Boolean = true,
    val recentlyUsedLimit: Int = RecentlyUsedConfig.DEFAULT_LIMIT,
    val recentlyUsedStyle: RecentlyUsedStyleOption = RecentlyUsedStyleOption.ICON_GRID,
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
    val themeFontStyle: ThemeFontStyleOption = ThemeFontStyleOption.SYSTEM,
    val surfaceOpacityPercent: Int = ThemeAppearanceConfig.DEFAULT_SURFACE_OPACITY_PERCENT,
    val glassBlurRadiusDp: Int = ThemeAppearanceConfig.DEFAULT_GLASS_BLUR_RADIUS_DP,
    val blurBehindFolder: Boolean = true,
    val blurBehindAppDrawer: Boolean = true,
    val blurSmartHubBackground: Boolean = true,
    val widgetBlurEnabled: Boolean = false,
    val widgetBlurRadiusDp: Int = ThemeAppearanceConfig.DEFAULT_WIDGET_BLUR_RADIUS_DP,
    val widgetBlurVibrancyPercent: Int = ThemeAppearanceConfig.DEFAULT_GLASS_VIBRANCY_PERCENT,
    val widgetBlurGrainEnabled: Boolean = true,
    val showWidgetBorders: Boolean = true,
    val showWeatherInSmartHub: Boolean = true,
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
    val showCalendarInSmartHub: Boolean = true,
    val calendarEventCount: Int = CalendarWidgetConfig.DEFAULT_EVENT_COUNT,
    val doubleTapHomeAction: HomeGestureAction = HomeGestureAction.LOCK_SCREEN,
    val doubleTapHomeTarget: String = "",
    val swipeUpHomeAction: HomeGestureAction = HomeGestureAction.OPEN_DRAWER,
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
            WeatherProviderOption.OPEN_WEATHER_MAP -> openWeatherApiKey
        }

    val subColumns: Int get() = homeColumns * HomeGridConfig.SUBGRID_SCALE
    val subRows: Int get() = homeRows * HomeGridConfig.SUBGRID_SCALE

    fun isDrawerSectionVisible(section: DrawerSectionOption): Boolean =
        section !in hiddenDrawerSections

    fun isDrawerBottomBarButtonVisible(button: DrawerControlBarButton): Boolean =
        button !in hiddenDrawerBottomBarButtons
}

@Immutable
data class LauncherState(
    val folders: Map<String, LauncherFolder> = emptyMap(),
    val drawerFolderIds: List<String> = emptyList(),
    val drawerShortcutIds: List<String> = emptyList(),
    val drawerContactLookupKeys: List<String> = emptyList(),
    val pinnedDrawerItemOrder: List<String> = emptyList(),
    val hiddenDrawerItemKeys: Set<String> = emptySet(),
    val lockedAppKeys: Set<String> = emptySet(),
    val pages: List<HomePage> = listOf(HomePage(id = "page_default")),
    val primaryPageIndex: Int = 0,
    val settings: LauncherSettings = LauncherSettings(),
    val usageStats: Map<String, ItemUsageStats> = emptyMap(),
    val pinnedShortcuts: Map<String, PinnedShortcut> = emptyMap(),
    val cachedContacts: Map<String, CachedContact> = emptyMap(),
    val contactDefaultActions: Map<String, ContactDefaultAction> = emptyMap(),
    val rememberedAppLabels: Map<String, String> = emptyMap(),
    val recentlyUsedItems: List<RecentlyUsedItem> = emptyList(),
    val notificationRules: List<NotificationRule> = emptyList(),
    val smartHubContainers: List<SmartHubItemContainer> = emptyList(),
    val smartHubWidgets: List<SmartHubWidget> = emptyList(),
    val smartHubBuiltins: List<SmartHubBuiltinWidget> = SmartHubBuiltinDefaults.defaultSmartHubBuiltins()
) {
    val subColumns: Int get() = settings.subColumns

    fun activeBuiltinsForHub(hub: HomeItem.SmartHub): List<SmartHubBuiltinWidget> {
        val overrideIds = hub.enabledBuiltinIdsOverride
        val base = if (overrideIds != null) {
            val idSet = overrideIds.toSet()
            smartHubBuiltins.filter { it.id in idSet }
        } else {
            smartHubBuiltins.filter { it.enabled }
        }
        return if (hub.disabledSectionTokens.isEmpty()) {
            base
        } else {
            base.filterNot { SmartHubSectionKeys.forBuiltin(it.id) in hub.disabledSectionTokens }
        }
    }
    val subRows: Int get() = settings.subRows
    val safePrimaryPageIndex: Int get() = primaryPageIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0))

    fun isFloatingSearchVisibleOnPage(pageIndex: Int): Boolean {
        if (!settings.floatingSearchEnabled) return false
        val page = pages.getOrNull(pageIndex) ?: return false
        return when (settings.floatingSearchPageScope) {
            FloatingSearchPageScope.ALL_PAGES -> true
            FloatingSearchPageScope.PRIMARY_PAGE -> pageIndex == safePrimaryPageIndex
            FloatingSearchPageScope.SELECTED_PAGES -> page.id in settings.floatingSearchPageIds
        }
    }

    fun pageMaxSubRows(page: HomePage): Int =
        if (page.verticalScrollEnabled) maxOf(subRows, HomeGridConfig.MAX_SCROLLABLE_SUB_ROWS) else subRows

    fun pageCanvasSubRows(page: HomePage, includeEditBuffer: Boolean = false): Int {
        if (!page.verticalScrollEnabled) return subRows
        val maxItemBottom = page.items.maxOfOrNull { it.row + it.rowSpan } ?: 0
        val extraBuffer = if (includeEditBuffer) 2 * HomeGridConfig.SUBGRID_SCALE else 0
        val desired = maxOf(subRows + extraBuffer, maxItemBottom + extraBuffer)
        val aligned = ((desired + HomeGridConfig.SUBGRID_SCALE - 1) / HomeGridConfig.SUBGRID_SCALE) * HomeGridConfig.SUBGRID_SCALE
        return aligned.coerceIn(subRows, pageMaxSubRows(page))
    }

    fun hasActiveUsage(usageKey: String): Boolean =
        usageStats[usageKey]?.isActiveMostUsed == true

    fun topMostUsedEntries(
        limit: Int,
        availableAppKeys: Set<String>? = null,
        nowMillis: Long = System.currentTimeMillis(),
        includeApps: Boolean = settings.mostUsedIncludeApps,
        includeShortcuts: Boolean = settings.mostUsedIncludeShortcuts,
        includeContacts: Boolean = settings.mostUsedIncludeContacts
    ): List<MostUsedEntry> {
        if (!includeApps && !includeShortcuts && !includeContacts) return emptyList()
        return usageStats.entries
            .asSequence()
            .mapNotNull { (key, stats) ->
                val decayed = stats.effectiveScore(nowMillis)
                if (decayed < MostUsedConfig.MIN_EFFECTIVE_SCORE) return@mapNotNull null
                val entry: MostUsedEntry = when {
                    MostUsedKeys.isShortcutKey(key) -> {
                        if (!includeShortcuts) return@mapNotNull null
                        val sid = MostUsedKeys.shortcutIdFromKey(key) ?: return@mapNotNull null
                        if (sid !in pinnedShortcuts) return@mapNotNull null
                        MostUsedEntry.Shortcut(sid)
                    }
                    MostUsedKeys.isContactKey(key) -> {
                        if (!includeContacts) return@mapNotNull null
                        val lookup = MostUsedKeys.contactLookupKeyFromKey(key) ?: return@mapNotNull null
                        val cached = cachedContacts[lookup] ?: return@mapNotNull null
                        MostUsedEntry.Contact(cached)
                    }
                    else -> {
                        if (!includeApps) return@mapNotNull null
                        if (availableAppKeys != null && key !in availableAppKeys) return@mapNotNull null
                        MostUsedEntry.App(key)
                    }
                }
                Triple(entry, decayed, stats.lastLaunchMillis)
            }
            .sortedWith(
                compareByDescending<Triple<MostUsedEntry, Double, Long>> { it.second }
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
        if (folderId == SmartFolders.MOST_USED_ID) {
            val topEntries = topMostUsedEntries(settings.mostUsedFolderLimit, availableAppKeys, nowMillis)
            val appKeys = topEntries.filterIsInstance<MostUsedEntry.App>().map { it.appKey }
            val shortcutIds = topEntries.filterIsInstance<MostUsedEntry.Shortcut>().map { it.shortcutId }
            val contactKeys = topEntries.filterIsInstance<MostUsedEntry.Contact>().map { it.contact.lookupKey }
            return LauncherFolder(
                id = SmartFolders.MOST_USED_ID,
                name = SmartFolders.MOST_USED_NAME,
                appKeys = appKeys,
                widgets = emptyList(),
                shortcutIds = shortcutIds,
                contactLookupKeys = contactKeys,
                sortMode = settings.mostUsedFolderSortMode,
                gridColumns = settings.mostUsedFolderGridColumns,
                gridRows = settings.mostUsedFolderGridRows,
                showSections = settings.showMostUsedFolderSections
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
        SmartFolders.MOST_USED_ID -> settings.showMostUsedFolderInDrawer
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

    fun collectFolderAppKeysRecursive(folderId: String): Set<String> {
        val result = LinkedHashSet<String>()
        val visited = HashSet<String>()
        val queue = ArrayDeque<String>()
        queue.add(folderId)
        visited.add(folderId)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            val f = folders[cur] ?: continue
            result.addAll(f.appKeys)
            for (childId in f.childFolderIds) {
                if (visited.add(childId)) queue.addLast(childId)
            }
        }
        return result
    }

    fun folderUsageScoreRecursive(folderId: String, nowMillis: Long = System.currentTimeMillis()): Double {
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
                val s = usageStats[MostUsedKeys.forShortcut(sid)]?.effectiveScore(nowMillis) ?: 0.0
                if (s > best) best = s
            }
            f.contactLookupKeys.forEach { lk ->
                val s = usageStats[MostUsedKeys.forContact(lk)]?.effectiveScore(nowMillis) ?: 0.0
                if (s > best) best = s
            }
            for (childId in f.childFolderIds) {
                if (visited.add(childId)) queue.addLast(childId)
            }
        }
        return best
    }

    fun countCreatedFolders(): Int =
        folders.values.count { !SmartFolders.isSmartFolder(it.id) }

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

    fun countAddedShortcutsAndContacts(): Int =
        collectAddedShortcuts().size + collectAddedContacts().size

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

    fun homeScreenAppKeys(): Set<String> = homeScreenPlacedItems().appKeys

    fun isAppLocked(appKey: String): Boolean = appKey in lockedAppKeys

    fun isPackageLocked(packageName: String): Boolean {
        if (packageName.isBlank() || lockedAppKeys.isEmpty()) return false
        val prefix = "$packageName/"
        return lockedAppKeys.any { it.startsWith(prefix) }
    }

    fun folderItemsHiddenInDrawer(): HiddenFolderItemsInDrawer {
        if (settings.hideFolderAppsMode == HideFolderAppsMode.OFF) {
            return HiddenFolderItemsInDrawer()
        }
        val appKeys = LinkedHashSet<String>()
        val shortcutIds = LinkedHashSet<String>()
        val contactKeys = LinkedHashSet<String>()
        val nestedFolderIds = LinkedHashSet<String>()

        when (settings.hideFolderAppsMode) {
            HideFolderAppsMode.OFF -> Unit
            HideFolderAppsMode.DRAWER_FOLDERS -> {
                val visited = HashSet<String>()
                val queue = ArrayDeque<String>()
                drawerFolderIds.forEach { rootId ->
                    if (visited.add(rootId)) queue.addLast(rootId)
                }
                while (queue.isNotEmpty()) {
                    val curId = queue.removeFirst()
                    val f = folders[curId] ?: continue
                    appKeys.addAll(f.appKeys)
                    shortcutIds.addAll(f.shortcutIds)
                    contactKeys.addAll(f.contactLookupKeys)
                    for (childId in f.childFolderIds) {
                        nestedFolderIds.add(childId)
                        if (visited.add(childId)) queue.addLast(childId)
                    }
                }
            }
            HideFolderAppsMode.ALL_FOLDERS -> {
                folders.values.forEach { f ->
                    appKeys.addAll(f.appKeys)
                    shortcutIds.addAll(f.shortcutIds)
                    contactKeys.addAll(f.contactLookupKeys)
                    nestedFolderIds.addAll(f.childFolderIds)
                }
            }
        }
        return HiddenFolderItemsInDrawer(
            appKeys = appKeys,
            shortcutIds = shortcutIds,
            contactLookupKeys = contactKeys,
            nestedFolderIds = nestedFolderIds
        )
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

    fun toSmartHubTokens(): Set<String> = buildSet(appKeys.size + shortcutIds.size + contactLookupKeys.size) {
        appKeys.forEach { add("app:$it") }
        shortcutIds.forEach { add("shortcut:$it") }
        contactLookupKeys.forEach { add("contact:$it") }
    }
}
