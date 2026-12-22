package com.anu.launcher.data

import com.anu.launcher.model.FloatingSearchPageScope

import com.anu.launcher.model.CalendarWidgetConfig
import com.anu.launcher.model.DrawerAzPadPosition
import com.anu.launcher.model.DrawerAzRailPosition
import com.anu.launcher.model.CompactChipConfig
import com.anu.launcher.model.DrawerLayoutConfig
import com.anu.launcher.model.DrawerLayoutStyle
import com.anu.launcher.model.DrawerScrollMode
import com.anu.launcher.model.DrawerScrollTopPosition
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.DrawerKeyboardMode
import com.anu.launcher.model.DrawerControlBarButton
import com.anu.launcher.model.DrawerSearchBarPosition
import com.anu.launcher.model.DrawerSectionOption
import com.anu.launcher.model.FolderGridConfig
import com.anu.launcher.model.FolderSortMode
import com.anu.launcher.model.HideFolderAppsMode
import com.anu.launcher.model.HomeGestureAction
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.IconAppearanceConfig
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.FloatingSearchExtraButton
import com.anu.launcher.model.FloatingSearchGestureAction
import com.anu.launcher.model.SmartHubSearchPosition
import com.anu.launcher.model.NotificationSwipeAction
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.RecentlyUsedConfig
import com.anu.launcher.model.RecentlyUsedStyleOption
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.ThemeAccentOption
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.ThemeContrastOption
import com.anu.launcher.model.ThemeSurfaceTintOption
import com.anu.launcher.model.ThemeMotionStyleOption
import com.anu.launcher.model.ThemeFontStyleOption
import com.anu.launcher.model.ThemeModeOption
import com.anu.launcher.model.WeatherConfig
import com.anu.launcher.model.WeatherProviderOption
import org.json.JSONArray
import org.json.JSONObject
import com.anu.launcher.model.MostUsedConfig
import com.anu.launcher.model.BadgeCornerPosition
import com.anu.launcher.model.IconBadgeConfig
import com.anu.launcher.model.IconBadgeType
import com.anu.launcher.service.AppLockConfig
import com.anu.launcher.model.ThemeSchemeStyleOption
import com.anu.launcher.model.FolderPreviewStyle

internal fun parseLauncherSettingsJson(settingsObj: JSONObject?): LauncherSettings {
    val parsedHiddenDrawerSections = buildSet {
        val arr = settingsObj?.optJSONArray("hiddenDrawerSections")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                DrawerSectionOption.fromStorageKeyOrNull(arr.optString(i))?.let { add(it) }
            }
        }
    }
    val parsedWidgetPaddingDp = (
        settingsObj?.optInt("widgetPaddingDp", LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP)
            ?: LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP
        ).coerceIn(
            LayoutSpacingConfig.MIN_WIDGET_PADDING_DP,
            LayoutSpacingConfig.MAX_WIDGET_PADDING_DP
        )
    return LauncherSettings(
        showPageIndicator = settingsObj?.optBoolean("showPageIndicator", true) ?: true,
        autoRemoveEmptyPages = settingsObj?.optBoolean("autoRemoveEmptyPages", false) ?: false,
        homeHorizontalMarginDp = (
            settingsObj?.optInt("homeHorizontalMarginDp", LayoutSpacingConfig.DEFAULT_HOME_HORIZONTAL_MARGIN_DP)
                ?: LayoutSpacingConfig.DEFAULT_HOME_HORIZONTAL_MARGIN_DP
            ).coerceIn(
                LayoutSpacingConfig.MIN_HOME_HORIZONTAL_MARGIN_DP,
                LayoutSpacingConfig.MAX_HOME_HORIZONTAL_MARGIN_DP
            ),
        homeVerticalMarginDp = (
            settingsObj?.optInt("homeVerticalMarginDp", LayoutSpacingConfig.DEFAULT_HOME_VERTICAL_MARGIN_DP)
                ?: LayoutSpacingConfig.DEFAULT_HOME_VERTICAL_MARGIN_DP
            ).coerceIn(
                LayoutSpacingConfig.MIN_HOME_VERTICAL_MARGIN_DP,
                LayoutSpacingConfig.MAX_HOME_VERTICAL_MARGIN_DP
            ),
        iconTilePaddingDp = (
            settingsObj?.optInt("iconTilePaddingDp", LayoutSpacingConfig.DEFAULT_ICON_TILE_PADDING_DP)
                ?: LayoutSpacingConfig.DEFAULT_ICON_TILE_PADDING_DP
            ).coerceIn(
                LayoutSpacingConfig.MIN_ICON_TILE_PADDING_DP,
                LayoutSpacingConfig.MAX_ICON_TILE_PADDING_DP
            ),
        widgetPaddingDp = parsedWidgetPaddingDp,
        hideFolderAppsMode = HideFolderAppsMode.fromStorageKey(
            settingsObj?.optString("hideFolderAppsMode")
        ),
        hideHomeAppsInDrawer = settingsObj?.optBoolean("hideHomeAppsInDrawer", false) ?: false,
        hideFolderAppsInDrawerHighlights = settingsObj?.optBoolean("hideFolderAppsInDrawerHighlights", true) ?: true,
        showFolderSections = settingsObj?.optBoolean("showFolderSections", false) ?: false,
        folderColumns = FolderGridConfig.sanitizeColumns(
            settingsObj?.optInt("folderColumns", FolderGridConfig.DEFAULT_COLUMNS)
                ?: FolderGridConfig.DEFAULT_COLUMNS
        ),
        folderRows = FolderGridConfig.sanitizeRows(
            settingsObj?.optInt("folderRows", FolderGridConfig.DEFAULT_ROWS)
                ?: FolderGridConfig.DEFAULT_ROWS
        ),
        folderSortMode = FolderSortMode.fromStorageKey(settingsObj?.optString("folderSortMode")),
        homeColumns = (settingsObj?.optInt("homeColumns", HomeGridConfig.DEFAULT_COLUMNS)
            ?: HomeGridConfig.DEFAULT_COLUMNS).coerceIn(HomeGridConfig.MIN_COLUMNS, HomeGridConfig.MAX_COLUMNS),
        homeRows = (settingsObj?.optInt("homeRows", HomeGridConfig.DEFAULT_ROWS)
            ?: HomeGridConfig.DEFAULT_ROWS).coerceIn(HomeGridConfig.MIN_ROWS, HomeGridConfig.MAX_ROWS),
        drawerColumns = (settingsObj?.optInt("drawerColumns", HomeGridConfig.DEFAULT_DRAWER_COLUMNS)
            ?: HomeGridConfig.DEFAULT_DRAWER_COLUMNS)
            .coerceIn(HomeGridConfig.MIN_DRAWER_COLUMNS, HomeGridConfig.MAX_DRAWER_COLUMNS),
        drawerLayoutStyle = DrawerLayoutStyle.fromStorageKey(
            settingsObj?.optString("drawerLayoutStyle")
        ),
        compactChipSizePercent = CompactChipConfig.sanitizeSizePercent(
            settingsObj?.optInt("compactChipSizePercent", CompactChipConfig.DEFAULT_SIZE_PERCENT)
                ?: CompactChipConfig.DEFAULT_SIZE_PERCENT
        ),
        compactChipCornerRadiusDp = CompactChipConfig.sanitizeCornerRadiusDp(
            settingsObj?.optInt("compactChipCornerRadiusDp", CompactChipConfig.DEFAULT_CORNER_RADIUS_DP)
                ?: CompactChipConfig.DEFAULT_CORNER_RADIUS_DP
        ),
        drawerCompactChipColumns = CompactChipConfig.sanitizeColumns(
            settingsObj?.optInt("drawerCompactChipColumns", CompactChipConfig.DEFAULT_COLUMNS)
                ?: CompactChipConfig.DEFAULT_COLUMNS
        ),
        drawerHeightPercent = (
            settingsObj?.optInt("drawerHeightPercent", DrawerLayoutConfig.DEFAULT_HEIGHT_PERCENT)
                ?: DrawerLayoutConfig.DEFAULT_HEIGHT_PERCENT
            ).coerceIn(
                DrawerLayoutConfig.MIN_HEIGHT_PERCENT,
                DrawerLayoutConfig.MAX_HEIGHT_PERCENT
            ),
        drawerScrollToExpandHeight = settingsObj?.optBoolean("drawerScrollToExpandHeight", true) ?: true,
        drawerScrollMode = DrawerScrollMode.fromStorageKey(
            settingsObj?.optString("drawerScrollMode")
        ),
        drawerSearchBarPosition = DrawerSearchBarPosition.fromStorageKey(
            settingsObj?.optString("drawerSearchBarPosition")
        ),
        showDrawerBottomBar = settingsObj?.optBoolean("showDrawerBottomBar", true) ?: true,
        drawerBottomBarOrder = DrawerControlBarButton.sanitizeOrder(
            settingsObj?.optJSONArray("drawerBottomBarOrder")?.let { arr ->
                buildList {
                    for (i in 0 until arr.length()) {
                        DrawerControlBarButton.fromStorageKeyOrNull(arr.optString(i))?.let { add(it) }
                    }
                }
            }
        ),
        hiddenDrawerBottomBarButtons = buildSet {
            val arr = settingsObj?.optJSONArray("hiddenDrawerBottomBarButtons")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    DrawerControlBarButton.fromStorageKeyOrNull(arr.optString(i))?.let { add(it) }
                }
            }
        },
        drawerKeyboardMode = DrawerKeyboardMode.fromStorageKey(
            settingsObj?.optString("drawerKeyboardMode")
        ),
        drawerAzRailPosition = DrawerAzRailPosition.fromStorageKey(
            settingsObj?.optString("drawerAzRailPosition")
        ),
        drawerAzPadPosition = DrawerAzPadPosition.fromStorageKey(
            settingsObj?.optString("drawerAzPadPosition")
        ),
        drawerAzPadWidthPercent = (
            settingsObj?.optInt("drawerAzPadWidthPercent", DrawerLayoutConfig.DEFAULT_AZ_PAD_WIDTH_PERCENT)
                ?: DrawerLayoutConfig.DEFAULT_AZ_PAD_WIDTH_PERCENT
            ).coerceIn(
                DrawerLayoutConfig.MIN_AZ_PAD_WIDTH_PERCENT,
                DrawerLayoutConfig.MAX_AZ_PAD_WIDTH_PERCENT
            ),
        drawerAzPadDimBackground = settingsObj?.optBoolean("drawerAzPadDimBackground", false) ?: false,
        drawerScrollTopPosition = DrawerScrollTopPosition.fromStorageKey(
            settingsObj?.optString("drawerScrollTopPosition")
        ),
        drawerSortMode = DrawerSortMode.fromStorageKey(
            settingsObj?.optString("drawerSortMode")
        ),
        resetDrawerSortOnBack = settingsObj?.optBoolean("resetDrawerSortOnBack", true) ?: true,
        subGridPositioning = settingsObj?.optBoolean("subGridPositioning", true) ?: true,
        lockLayoutEditing = settingsObj?.optBoolean("lockLayoutEditing", false) ?: false,
        smartHubAppDrawerHeightDp = (
            settingsObj?.optInt("smartHubAppDrawerHeightDp", NotificationWidgetConfig.DEFAULT_SMART_HUB_DRAWER_HEIGHT_DP)
                ?: NotificationWidgetConfig.DEFAULT_SMART_HUB_DRAWER_HEIGHT_DP
            ).coerceIn(
            NotificationWidgetConfig.MIN_SMART_HUB_DRAWER_HEIGHT_DP,
            NotificationWidgetConfig.MAX_SMART_HUB_DRAWER_HEIGHT_DP
        ),
        showNotificationBadges = settingsObj?.optBoolean("showNotificationBadges", true) ?: true,
        openNotificationDialogOnAppTap = settingsObj?.optBoolean("openNotificationDialogOnAppTap", false) ?: false,
        hideOngoingNotifications = settingsObj?.optBoolean("hideOngoingNotifications", false) ?: false,
        notificationSwipeLeftAction = NotificationSwipeAction.fromStorageKey(
            settingsObj?.optString("notificationSwipeLeftAction"),
            NotificationSwipeAction.DISMISS
        ),
        notificationSwipeRightAction = NotificationSwipeAction.fromStorageKey(
            settingsObj?.optString("notificationSwipeRightAction"),
            NotificationSwipeAction.DISMISS
        ),
        notificationSnoozeMinutes = (
            settingsObj?.optInt("notificationSnoozeMinutes", NotificationWidgetConfig.DEFAULT_SNOOZE_MINUTES)
                ?: NotificationWidgetConfig.DEFAULT_SNOOZE_MINUTES
            ).coerceIn(NotificationWidgetConfig.MIN_SNOOZE_MINUTES, NotificationWidgetConfig.MAX_SNOOZE_MINUTES),
        showNotificationCloseButton = settingsObj?.optBoolean("showNotificationCloseButton", true) ?: true,
        showNotificationSnoozeButton = settingsObj?.optBoolean("showNotificationSnoozeButton", true) ?: true,
        notificationCloseButtonOnLeft = settingsObj?.optBoolean("notificationCloseButtonOnLeft", false) ?: false,
        notificationControlButtonScalePercent = (
            settingsObj?.optInt("notificationControlButtonScalePercent", NotificationWidgetConfig.DEFAULT_CONTROL_BUTTON_SCALE_PERCENT)
                ?: NotificationWidgetConfig.DEFAULT_CONTROL_BUTTON_SCALE_PERCENT
            ).coerceIn(
                NotificationWidgetConfig.MIN_CONTROL_BUTTON_SCALE_PERCENT,
                NotificationWidgetConfig.MAX_CONTROL_BUTTON_SCALE_PERCENT
            ),
        notificationActionButtonScalePercent = (
            settingsObj?.optInt("notificationActionButtonScalePercent", NotificationWidgetConfig.DEFAULT_ACTION_BUTTON_SCALE_PERCENT)
                ?: NotificationWidgetConfig.DEFAULT_ACTION_BUTTON_SCALE_PERCENT
            ).coerceIn(
                NotificationWidgetConfig.MIN_ACTION_BUTTON_SCALE_PERCENT,
                NotificationWidgetConfig.MAX_ACTION_BUTTON_SCALE_PERCENT
            ),
        cardCornerRadiusDp = (
            settingsObj?.optInt("cardCornerRadiusDp", NotificationWidgetConfig.DEFAULT_CORNER_RADIUS_DP)
                ?: NotificationWidgetConfig.DEFAULT_CORNER_RADIUS_DP
            ).coerceIn(NotificationWidgetConfig.MIN_CORNER_RADIUS_DP, NotificationWidgetConfig.MAX_CORNER_RADIUS_DP),
        notificationTextScalePercent = (
            settingsObj?.optInt("notificationTextScalePercent", NotificationWidgetConfig.DEFAULT_TEXT_SCALE_PERCENT)
                ?: NotificationWidgetConfig.DEFAULT_TEXT_SCALE_PERCENT
            ).coerceIn(NotificationWidgetConfig.MIN_TEXT_SCALE_PERCENT, NotificationWidgetConfig.MAX_TEXT_SCALE_PERCENT),
        notificationHeaderTextScalePercent = (
            settingsObj?.optInt("notificationHeaderTextScalePercent", NotificationWidgetConfig.DEFAULT_ELEMENT_TEXT_SCALE_PERCENT)
                ?: NotificationWidgetConfig.DEFAULT_ELEMENT_TEXT_SCALE_PERCENT
            ).coerceIn(NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT, NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT),
        notificationTitleTextScalePercent = (
            settingsObj?.optInt("notificationTitleTextScalePercent", NotificationWidgetConfig.DEFAULT_ELEMENT_TEXT_SCALE_PERCENT)
                ?: NotificationWidgetConfig.DEFAULT_ELEMENT_TEXT_SCALE_PERCENT
            ).coerceIn(NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT, NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT),
        notificationBodyTextScalePercent = (
            settingsObj?.optInt("notificationBodyTextScalePercent", NotificationWidgetConfig.DEFAULT_ELEMENT_TEXT_SCALE_PERCENT)
                ?: NotificationWidgetConfig.DEFAULT_ELEMENT_TEXT_SCALE_PERCENT
            ).coerceIn(NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT, NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT),
        notificationImageScalePercent = (
            settingsObj?.optInt("notificationImageScalePercent", NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT)
                ?: NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT
            ).coerceIn(NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT, NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT),
        notificationAppIconScalePercent = (
            settingsObj?.optInt("notificationAppIconScalePercent", NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT)
                ?: NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT
            ).coerceIn(NotificationWidgetConfig.MIN_APP_ICON_SCALE_PERCENT, NotificationWidgetConfig.MAX_APP_ICON_SCALE_PERCENT),
        notificationThumbScalePercent = (
            settingsObj?.optInt("notificationThumbScalePercent", NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT)
                ?: NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT
            ).coerceIn(NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT, NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT),
        notificationBigPictureScalePercent = (
            settingsObj?.optInt("notificationBigPictureScalePercent", NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT)
                ?: NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT
            ).coerceIn(NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT, NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT),
        notificationChatPhotoScalePercent = (
            settingsObj?.optInt("notificationChatPhotoScalePercent", NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT)
                ?: NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT
            ).coerceIn(NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT, NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT),
        notificationItemSpacingDp = (
            settingsObj?.optInt("notificationItemSpacingDp", NotificationWidgetConfig.DEFAULT_ITEM_SPACING_DP)
                ?: NotificationWidgetConfig.DEFAULT_ITEM_SPACING_DP
            ).coerceIn(NotificationWidgetConfig.MIN_ITEM_SPACING_DP, NotificationWidgetConfig.MAX_ITEM_SPACING_DP),
        smartHubContainerSpacingDp = (
            settingsObj?.optInt("smartHubContainerSpacingDp", NotificationWidgetConfig.DEFAULT_CONTAINER_SPACING_DP)
                ?: NotificationWidgetConfig.DEFAULT_CONTAINER_SPACING_DP
            ).coerceIn(NotificationWidgetConfig.MIN_CONTAINER_SPACING_DP, NotificationWidgetConfig.MAX_CONTAINER_SPACING_DP),
        smartHubPaddingDp = (
            settingsObj?.optInt("smartHubPaddingDp", NotificationWidgetConfig.DEFAULT_CARD_PADDING_DP)
                ?: NotificationWidgetConfig.DEFAULT_CARD_PADDING_DP
            ).coerceIn(NotificationWidgetConfig.MIN_CARD_PADDING_DP, NotificationWidgetConfig.MAX_CARD_PADDING_DP),
        hideSmartHubBackground = settingsObj?.optBoolean("hideSmartHubBackground", false) ?: false,
        showNotificationsHeader = settingsObj?.optBoolean("showNotificationsHeader", true) ?: true,
        notificationMaxVisibleCount = (
            settingsObj?.optInt("notificationMaxVisibleCount", NotificationWidgetConfig.DEFAULT_MAX_VISIBLE_COUNT)
                ?: NotificationWidgetConfig.DEFAULT_MAX_VISIBLE_COUNT
            ).coerceIn(NotificationWidgetConfig.MIN_MAX_VISIBLE_COUNT, NotificationWidgetConfig.MAX_MAX_VISIBLE_COUNT),
        autoCollapseEmptyNotifications = settingsObj?.optBoolean("autoCollapseEmptyNotifications", false) ?: false,
        groupNotificationsByApp = settingsObj?.optBoolean("groupNotificationsByApp", false) ?: false,
        notificationHistoryEnabled = settingsObj?.optBoolean("notificationHistoryEnabled", true) ?: true,
        notificationHistoryLimit = (
            settingsObj?.optInt("notificationHistoryLimit", NotificationWidgetConfig.DEFAULT_HISTORY_LIMIT)
                ?: NotificationWidgetConfig.DEFAULT_HISTORY_LIMIT
            ).coerceIn(NotificationWidgetConfig.MIN_HISTORY_LIMIT, NotificationWidgetConfig.MAX_HISTORY_LIMIT),
        floatingSearchEnabled = run {
            if (settingsObj != null && settingsObj.has("floatingSearchEnabled")) {
                settingsObj.optBoolean("floatingSearchEnabled", false)
            } else {
                SmartHubSearchPosition.fromStorageKey(settingsObj?.optString("smartHubSearchPosition")) != SmartHubSearchPosition.OFF
            }
        },
        floatingSearchPageScope = FloatingSearchPageScope.fromStorageKey(
            settingsObj?.optString("floatingSearchPageScope")
        ),
        floatingSearchPageIds = settingsObj?.optNonBlankStringList("floatingSearchPageIds")?.toSet().orEmpty(),
        floatingSearchPosXFraction = run {
            if (settingsObj != null && settingsObj.has("floatingSearchPosXFraction")) {
                settingsObj.optDouble("floatingSearchPosXFraction", 0.94).toFloat().coerceIn(0f, 1f)
            } else {
                when (SmartHubSearchPosition.fromStorageKey(settingsObj?.optString("smartHubSearchPosition"))) {
                    SmartHubSearchPosition.BOTTOM_LEFT -> 0.06f
                    SmartHubSearchPosition.BOTTOM_CENTER -> 0.50f
                    else -> 0.94f
                }
            }
        },
        floatingSearchPosYFraction = (
            settingsObj?.optDouble("floatingSearchPosYFraction", 0.95)?.toFloat() ?: 0.95f
            ).coerceIn(0f, 1f),
        floatingSearchTapAction = FloatingSearchGestureAction.fromStorageKey(
            settingsObj?.optString("floatingSearchTapAction"),
            FloatingSearchGestureAction.OPEN_DRAWER
        ),
        floatingSearchLongPressAction = FloatingSearchGestureAction.fromStorageKey(
            settingsObj?.optString("floatingSearchLongPressAction"),
            FloatingSearchGestureAction.OPEN_SEARCH
        ),
        floatingSearchSwipeUpAction = FloatingSearchGestureAction.fromStorageKey(
            settingsObj?.optString("floatingSearchSwipeUpAction"),
            FloatingSearchGestureAction.OPEN_AZ_PAD
        ),
        floatingSearchSlideAction = FloatingSearchGestureAction.fromStorageKey(
            settingsObj?.optString("floatingSearchSlideAction"),
            FloatingSearchGestureAction.EXPAND_ACTIONS
        ),
        floatingSearchButtonOrder = FloatingSearchExtraButton.sanitizeOrder(
            buildList {
                val arr = settingsObj?.optJSONArray("floatingSearchButtonOrder")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        FloatingSearchExtraButton.fromStorageKey(arr.optString(i))?.let { add(it) }
                    }
                }
            }
        ),
        smartHubSectionOrder = settingsObj?.optNonBlankStringList("smartHubSectionOrder").orEmpty(),
        collapseAutoCollapseContainersOnBack = settingsObj?.optBoolean("collapseAutoCollapseContainersOnBack", true) ?: true,
        smartHubStickyContainerHeaders = settingsObj?.optBoolean("smartHubStickyContainerHeaders", true) ?: true,
        smartHubPinCollapsedScrolledHeaders = settingsObj?.optBoolean("smartHubPinCollapsedScrolledHeaders", false) ?: false,
        notificationIncludePackages = settingsObj?.optNonBlankStringList("notificationIncludePackages").orEmpty(),
        notificationExcludePackages = settingsObj?.optNonBlankStringList("notificationExcludePackages").orEmpty(),
        showMostUsedFolderInDrawer = settingsObj?.optBoolean("showMostUsedFolderInDrawer", true) ?: true,
        showNotificationsFolderInDrawer = settingsObj?.optBoolean("showNotificationsFolderInDrawer", true) ?: true,
        showOtherAppsFolderInDrawer = settingsObj?.optBoolean("showOtherAppsFolderInDrawer", false) ?: false,
        notificationsFolderSortMode = settingsObj?.optStringOrNull("notificationsFolderSortMode")
            ?.let { FolderSortMode.fromStorageKeyOrNull(it) }
            ?.takeIf { it == FolderSortMode.NAME || it == FolderSortMode.USAGE },
        notificationsFolderGridColumns = settingsObj?.optIntOrNull("notificationsFolderGridColumns")
            ?.let { FolderGridConfig.sanitizeColumns(it) },
        notificationsFolderGridRows = settingsObj?.optIntOrNull("notificationsFolderGridRows")
            ?.let { FolderGridConfig.sanitizeRows(it) },
        otherAppsFolderSortMode = settingsObj?.optStringOrNull("otherAppsFolderSortMode")
            ?.let { FolderSortMode.fromStorageKeyOrNull(it) }
            ?.takeIf { it == FolderSortMode.NAME || it == FolderSortMode.USAGE },
        otherAppsFolderGridColumns = settingsObj?.optIntOrNull("otherAppsFolderGridColumns")
            ?.let { FolderGridConfig.sanitizeColumns(it) },
        otherAppsFolderGridRows = settingsObj?.optIntOrNull("otherAppsFolderGridRows")
            ?.let { FolderGridConfig.sanitizeRows(it) },
        folderPreviewStyle = FolderPreviewStyle.fromStorageKey(settingsObj?.optString("folderPreviewStyle")),
        appLibraryFolderColumns = (settingsObj?.optInt("appLibraryFolderColumns", 2) ?: 2).coerceIn(2, 3),
        showDrawerSections = settingsObj?.optBoolean("showDrawerSections", false) ?: false,
        drawerSectionOrder = DrawerSectionOption.sanitizeOrder(
            settingsObj?.optJSONArray("drawerSectionOrder")?.let { arr ->
                buildList {
                    for (i in 0 until arr.length()) {
                        DrawerSectionOption.fromStorageKeyOrNull(arr.optString(i))?.let { add(it) }
                    }
                }
            }
        ),
        hiddenDrawerSections = parsedHiddenDrawerSections,
        showMostUsedFolderSections = settingsObj?.optBoolean("showMostUsedFolderSections", false) ?: false,
        mostUsedFolderSortMode = settingsObj?.optStringOrNull("mostUsedFolderSortMode")
            ?.let { FolderSortMode.fromStorageKeyOrNull(it) }
            ?.takeIf { it == FolderSortMode.NAME || it == FolderSortMode.USAGE },
        mostUsedFolderGridColumns = settingsObj?.optIntOrNull("mostUsedFolderGridColumns")
            ?.let { FolderGridConfig.sanitizeColumns(it) },
        mostUsedFolderGridRows = settingsObj?.optIntOrNull("mostUsedFolderGridRows")
            ?.let { FolderGridConfig.sanitizeRows(it) },
        mostUsedIncludeApps = settingsObj?.optBoolean("mostUsedIncludeApps", true) ?: true,
        mostUsedIncludeShortcuts = settingsObj?.optBoolean("mostUsedIncludeShortcuts", true) ?: true,
        mostUsedIncludeContacts = settingsObj?.optBoolean("mostUsedIncludeContacts", true) ?: true,
        mostUsedDrawerLimit = MostUsedConfig.sanitizeDrawerLimit(
            settingsObj?.optInt("mostUsedDrawerLimit", MostUsedConfig.DEFAULT_DRAWER_LIMIT)
                ?: MostUsedConfig.DEFAULT_DRAWER_LIMIT
        ),
        mostUsedFolderLimit = (
            settingsObj?.optInt("mostUsedFolderLimit", SmartFolders.SMART_FOLDER_APP_LIMIT)
                ?: SmartFolders.SMART_FOLDER_APP_LIMIT
            ).coerceIn(SmartFolders.MIN_FOLDER_LIMIT, SmartFolders.MAX_FOLDER_LIMIT),
        recentlyUsedIncludeApps = settingsObj?.optBoolean("recentlyUsedIncludeApps", true) ?: true,
        recentlyUsedIncludeShortcuts = settingsObj?.optBoolean("recentlyUsedIncludeShortcuts", true) ?: true,
        recentlyUsedIncludeContacts = settingsObj?.optBoolean("recentlyUsedIncludeContacts", true) ?: true,
        recentlyUsedIncludeFolders = settingsObj?.optBoolean("recentlyUsedIncludeFolders", true) ?: true,
        recentlyUsedLimit = (
            settingsObj?.optInt("recentlyUsedLimit", RecentlyUsedConfig.DEFAULT_LIMIT)
                ?: RecentlyUsedConfig.DEFAULT_LIMIT
            ).coerceIn(RecentlyUsedConfig.MIN_LIMIT, RecentlyUsedConfig.MAX_LIMIT),
        recentlyUsedStyle = RecentlyUsedStyleOption.fromStorageKey(settingsObj?.optString("recentlyUsedStyle")),
        iconSizePercent = (
            settingsObj?.optInt("iconSizePercent", IconAppearanceConfig.DEFAULT_SIZE_PERCENT)
                ?: IconAppearanceConfig.DEFAULT_SIZE_PERCENT
            ).coerceIn(IconAppearanceConfig.MIN_SIZE_PERCENT, IconAppearanceConfig.MAX_SIZE_PERCENT),
        iconLabelSizeSp = (
            settingsObj?.optInt("iconLabelSizeSp", IconAppearanceConfig.DEFAULT_LABEL_SIZE_SP)
                ?: IconAppearanceConfig.DEFAULT_LABEL_SIZE_SP
            ).coerceIn(IconAppearanceConfig.MIN_LABEL_SIZE_SP, IconAppearanceConfig.MAX_LABEL_SIZE_SP),
        showIconLabelBackground = settingsObj?.optBoolean("showIconLabelBackground", false) ?: false,
        iconShape = IconShapeOption.fromStorageKey(settingsObj?.optString("iconShape")),
        normalizeIconSizes = settingsObj?.optBoolean("normalizeIconSizes", true) ?: true,
        reshapeLegacyIcons = settingsObj?.optBoolean("reshapeLegacyIcons", true) ?: true,
        iconBadgeSizePercent = IconBadgeConfig.sanitizeSizePercent(
            settingsObj?.optInt("iconBadgeSizePercent", IconBadgeConfig.DEFAULT_SIZE_PERCENT)
                ?: IconBadgeConfig.DEFAULT_SIZE_PERCENT
        ),
        iconBadgeOrder = IconBadgeType.sanitizeOrder(
            settingsObj?.optJSONArray("iconBadgeOrder")?.let { arr ->
                buildList {
                    for (i in 0 until arr.length()) {
                        IconBadgeType.fromStorageKeyOrNull(arr.optString(i))?.let { add(it) }
                    }
                }
            }
        ),
        pinBadgeCorner = BadgeCornerPosition.fromStorageKey(
            settingsObj?.optString("pinBadgeCorner"),
            IconBadgeConfig.DEFAULT_PIN_CORNER
        ),
        countBadgeCorner = BadgeCornerPosition.fromStorageKey(
            settingsObj?.optString("countBadgeCorner"),
            IconBadgeConfig.DEFAULT_COUNT_CORNER
        ),
        linkBadgeCorner = BadgeCornerPosition.fromStorageKey(
            settingsObj?.optString("linkBadgeCorner"),
            IconBadgeConfig.DEFAULT_LINK_CORNER
        ),
        shortcutBadgeCorner = BadgeCornerPosition.fromStorageKey(
            settingsObj?.optString("shortcutBadgeCorner"),
            IconBadgeConfig.DEFAULT_SHORTCUT_CORNER
        ),
        showShortcutOwnerBadge = settingsObj?.optBoolean("showShortcutOwnerBadge", true) ?: true,
        transparentStatusBar = settingsObj?.optBoolean("transparentStatusBar", true) ?: true,
        transparentNavigationBar = settingsObj?.optBoolean("transparentNavigationBar", true) ?: true,
        themeMode = ThemeModeOption.fromStorageKey(settingsObj?.optString("themeMode")),
        transparentSurfaces = settingsObj?.optBoolean("transparentSurfaces", false) ?: false,
        useAmoledInDarkMode = settingsObj?.optBoolean("useAmoledInDarkMode", false) ?: false,
        themeAccent = ThemeAccentOption.fromStorageKey(settingsObj?.optString("themeAccent")),
        themeSchemeStyle = ThemeSchemeStyleOption.fromStorageKey(settingsObj?.optString("themeSchemeStyle")),
        customAccentColorArgb = (
            settingsObj?.optInt(
                "customAccentColorArgb",
                ThemeAppearanceConfig.DEFAULT_CUSTOM_ACCENT_COLOR_ARGB
            ) ?: ThemeAppearanceConfig.DEFAULT_CUSTOM_ACCENT_COLOR_ARGB
            ) or (0xFF shl 24),
        wallpaperSwatchIndex = (
            settingsObj?.optInt("wallpaperSwatchIndex", 0) ?: 0
            ).coerceIn(0, ThemeAppearanceConfig.MAX_WALLPAPER_SWATCH_COUNT - 1),
        themeContrast = ThemeContrastOption.fromStorageKey(settingsObj?.optString("themeContrast")),
        themeSurfaceTint = ThemeSurfaceTintOption.fromStorageKey(settingsObj?.optString("themeSurfaceTint")),
        themeMotionStyle = ThemeMotionStyleOption.fromStorageKey(settingsObj?.optString("themeMotionStyle")),
        themeFontStyle = ThemeFontStyleOption.fromStorageKey(settingsObj?.optString("themeFontStyle")),
        surfaceOpacityPercent = (
            settingsObj?.optInt("surfaceOpacityPercent", ThemeAppearanceConfig.DEFAULT_SURFACE_OPACITY_PERCENT)
                ?: ThemeAppearanceConfig.DEFAULT_SURFACE_OPACITY_PERCENT
            ).coerceIn(
                ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT,
                ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT
            ),
        glassBlurRadiusDp = (
            settingsObj?.optInt("glassBlurRadiusDp", ThemeAppearanceConfig.DEFAULT_GLASS_BLUR_RADIUS_DP)
                ?: ThemeAppearanceConfig.DEFAULT_GLASS_BLUR_RADIUS_DP
            ).coerceIn(
                ThemeAppearanceConfig.MIN_GLASS_BLUR_RADIUS_DP,
                ThemeAppearanceConfig.MAX_GLASS_BLUR_RADIUS_DP
            ),
        blurBehindFolder = settingsObj?.optBoolean("blurBehindFolder", true) ?: true,
        blurBehindAppDrawer = settingsObj?.optBoolean("blurBehindAppDrawer", true) ?: true,
        blurSmartHubBackground = settingsObj?.optBoolean("blurSmartHubBackground", true) ?: true,
        widgetBlurEnabled = settingsObj?.optBoolean("widgetBlurEnabled", false) ?: false,
        widgetBlurRadiusDp = (
            settingsObj?.optInt("widgetBlurRadiusDp", ThemeAppearanceConfig.DEFAULT_WIDGET_BLUR_RADIUS_DP)
                ?: ThemeAppearanceConfig.DEFAULT_WIDGET_BLUR_RADIUS_DP
            ).coerceIn(
                ThemeAppearanceConfig.MIN_WIDGET_BLUR_RADIUS_DP,
                ThemeAppearanceConfig.MAX_WIDGET_BLUR_RADIUS_DP
            ),
        widgetBlurVibrancyPercent = (
            settingsObj?.optInt("widgetBlurVibrancyPercent", ThemeAppearanceConfig.DEFAULT_GLASS_VIBRANCY_PERCENT)
                ?: ThemeAppearanceConfig.DEFAULT_GLASS_VIBRANCY_PERCENT
            ).coerceIn(
                ThemeAppearanceConfig.MIN_GLASS_VIBRANCY_PERCENT,
                ThemeAppearanceConfig.MAX_GLASS_VIBRANCY_PERCENT
            ),
        widgetBlurGrainEnabled = settingsObj?.optBoolean("widgetBlurGrainEnabled", true) ?: true,
        showWidgetBorders = settingsObj?.optBoolean("showWidgetBorders", true) ?: true,
        showWeatherInSmartHub = settingsObj?.optBoolean("showWeatherInSmartHub", true) ?: true,
        weatherProvider = WeatherProviderOption.fromStorageKey(settingsObj?.optString("weatherProvider")),
        weatherApiKey = settingsObj?.optString("weatherApiKey", "") ?: "",
        openWeatherApiKey = settingsObj?.optString("openWeatherApiKey", "") ?: "",
        weatherUseFahrenheit = settingsObj?.optBoolean("weatherUseFahrenheit", false) ?: false,
        weatherManualLocation = settingsObj?.optString("weatherManualLocation", "") ?: "",
        weatherUpdateIntervalMinutes = (
            settingsObj?.optInt("weatherUpdateIntervalMinutes", WeatherConfig.DEFAULT_UPDATE_INTERVAL_MINUTES)
                ?: WeatherConfig.DEFAULT_UPDATE_INTERVAL_MINUTES
            ).coerceIn(WeatherConfig.MIN_UPDATE_INTERVAL_MINUTES, WeatherConfig.MAX_UPDATE_INTERVAL_MINUTES),
        weatherShowFeelsLike = settingsObj?.optBoolean("weatherShowFeelsLike", true) ?: true,
        weatherShowHighLow = settingsObj?.optBoolean("weatherShowHighLow", true) ?: true,
        weatherShowHumidity = settingsObj?.optBoolean("weatherShowHumidity", false) ?: false,
        weatherShowPrecipitation = settingsObj?.optBoolean("weatherShowPrecipitation", false) ?: false,
        weatherShowWind = settingsObj?.optBoolean("weatherShowWind", false) ?: false,
        weatherShowSunrise = settingsObj?.optBoolean("weatherShowSunrise", false) ?: false,
        weatherShowSunset = settingsObj?.optBoolean("weatherShowSunset", false) ?: false,
        showCalendarInSmartHub = settingsObj?.optBoolean("showCalendarInSmartHub", true) ?: true,
        calendarEventCount = (
            settingsObj?.optInt("calendarEventCount", CalendarWidgetConfig.DEFAULT_EVENT_COUNT)
                ?: CalendarWidgetConfig.DEFAULT_EVENT_COUNT
            ).coerceIn(CalendarWidgetConfig.MIN_EVENT_COUNT, CalendarWidgetConfig.MAX_EVENT_COUNT),
        doubleTapHomeAction = HomeGestureAction.fromStorageKey(
            settingsObj?.optString("doubleTapHomeAction"),
            HomeGestureAction.LOCK_SCREEN
        ),
        doubleTapHomeTarget = settingsObj?.optString("doubleTapHomeTarget", "")?.trim().orEmpty(),
        swipeUpHomeAction = HomeGestureAction.fromStorageKey(
            settingsObj?.optString("swipeUpHomeAction"),
            HomeGestureAction.OPEN_DRAWER
        ),
        swipeUpHomeTarget = settingsObj?.optString("swipeUpHomeTarget", "")?.trim().orEmpty(),
        swipeDownHomeAction = HomeGestureAction.fromStorageKey(
            settingsObj?.optString("swipeDownHomeAction"),
            HomeGestureAction.OPEN_SEARCH
        ),
        swipeDownHomeTarget = settingsObj?.optString("swipeDownHomeTarget", "")?.trim().orEmpty(),
        drawerSwipeDownToClose = settingsObj?.optBoolean("drawerSwipeDownToClose", true) ?: true,
        directCallContacts = settingsObj?.optBoolean("directCallContacts", false) ?: false,
        lockHiddenItemsVault = settingsObj?.optBoolean("lockHiddenItemsVault", false) ?: false,
        appLockTimeoutSeconds = AppLockConfig.sanitizeTimeoutSeconds(
            settingsObj?.optInt("appLockTimeoutSeconds", AppLockConfig.DEFAULT_TIMEOUT_SECONDS)
                ?: AppLockConfig.DEFAULT_TIMEOUT_SECONDS
        ),
        redactLockedAppNotifications = settingsObj?.optBoolean("redactLockedAppNotifications", true) ?: true,
        hidePrivateSpaceInDrawer = settingsObj?.optBoolean("hidePrivateSpaceInDrawer", false) ?: false,
        enableDebugLogging = settingsObj?.optBoolean("enableDebugLogging", false) ?: false
    )
}

internal fun launcherSettingsToJson(settings: LauncherSettings): JSONObject {
    return JSONObject().apply {
        put("showPageIndicator", settings.showPageIndicator)
        put("autoRemoveEmptyPages", settings.autoRemoveEmptyPages)
        put("homeHorizontalMarginDp", settings.homeHorizontalMarginDp)
        put("homeVerticalMarginDp", settings.homeVerticalMarginDp)
        put("iconTilePaddingDp", settings.iconTilePaddingDp)
        put("widgetPaddingDp", settings.widgetPaddingDp)
        put("hideFolderAppsMode", settings.hideFolderAppsMode.storageKey)
        put("hideHomeAppsInDrawer", settings.hideHomeAppsInDrawer)
        put("hideFolderAppsInDrawerHighlights", settings.hideFolderAppsInDrawerHighlights)
        put("showFolderSections", settings.showFolderSections)
        put("folderColumns", settings.folderColumns)
        put("folderRows", settings.folderRows)
        put("folderSortMode", settings.folderSortMode.storageKey)
        put("homeColumns", settings.homeColumns)
        put("homeRows", settings.homeRows)
        put("drawerColumns", settings.drawerColumns)
        put("drawerLayoutStyle", settings.drawerLayoutStyle.storageKey)
        put("compactChipSizePercent", settings.compactChipSizePercent)
        put("compactChipCornerRadiusDp", settings.compactChipCornerRadiusDp)
        put("drawerCompactChipColumns", settings.drawerCompactChipColumns)
        put("drawerHeightPercent", settings.drawerHeightPercent)
        put("drawerScrollToExpandHeight", settings.drawerScrollToExpandHeight)
        put("drawerScrollMode", settings.drawerScrollMode.storageKey)
        put("drawerSearchBarPosition", settings.drawerSearchBarPosition.storageKey)
        put("showDrawerBottomBar", settings.showDrawerBottomBar)
        put(
            "drawerBottomBarOrder",
            JSONArray(DrawerControlBarButton.sanitizeOrder(settings.drawerBottomBarOrder).map { it.storageKey })
        )
        put(
            "hiddenDrawerBottomBarButtons",
            JSONArray(settings.hiddenDrawerBottomBarButtons.map { it.storageKey })
        )
        put("drawerKeyboardMode", settings.drawerKeyboardMode.storageKey)
        put("drawerAzRailPosition", settings.drawerAzRailPosition.storageKey)
        put("drawerAzPadPosition", settings.drawerAzPadPosition.storageKey)
        put("drawerAzPadWidthPercent", settings.drawerAzPadWidthPercent)
        put("drawerAzPadDimBackground", settings.drawerAzPadDimBackground)
        put("drawerScrollTopPosition", settings.drawerScrollTopPosition.storageKey)
        put("drawerSortMode", settings.drawerSortMode.storageKey)
        put("resetDrawerSortOnBack", settings.resetDrawerSortOnBack)
        put("subGridPositioning", settings.subGridPositioning)
        put("lockLayoutEditing", settings.lockLayoutEditing)
        put("smartHubAppDrawerHeightDp", settings.smartHubAppDrawerHeightDp)
        put("showNotificationBadges", settings.showNotificationBadges)
        put("openNotificationDialogOnAppTap", settings.openNotificationDialogOnAppTap)
        put("hideOngoingNotifications", settings.hideOngoingNotifications)
        put("notificationSwipeLeftAction", settings.notificationSwipeLeftAction.storageKey)
        put("notificationSwipeRightAction", settings.notificationSwipeRightAction.storageKey)
        put("notificationSnoozeMinutes", settings.notificationSnoozeMinutes)
        put("showNotificationCloseButton", settings.showNotificationCloseButton)
        put("showNotificationSnoozeButton", settings.showNotificationSnoozeButton)
        put("notificationCloseButtonOnLeft", settings.notificationCloseButtonOnLeft)
        put("notificationControlButtonScalePercent", settings.notificationControlButtonScalePercent)
        put("notificationActionButtonScalePercent", settings.notificationActionButtonScalePercent)
        put("cardCornerRadiusDp", settings.cardCornerRadiusDp)
        put("notificationTextScalePercent", settings.notificationTextScalePercent)
        put("notificationHeaderTextScalePercent", settings.notificationHeaderTextScalePercent)
        put("notificationTitleTextScalePercent", settings.notificationTitleTextScalePercent)
        put("notificationBodyTextScalePercent", settings.notificationBodyTextScalePercent)
        put("notificationImageScalePercent", settings.notificationImageScalePercent)
        put("notificationAppIconScalePercent", settings.notificationAppIconScalePercent)
        put("notificationThumbScalePercent", settings.notificationThumbScalePercent)
        put("notificationBigPictureScalePercent", settings.notificationBigPictureScalePercent)
        put("notificationChatPhotoScalePercent", settings.notificationChatPhotoScalePercent)
        put("notificationItemSpacingDp", settings.notificationItemSpacingDp)
        put("smartHubContainerSpacingDp", settings.smartHubContainerSpacingDp)
        put("smartHubPaddingDp", settings.smartHubPaddingDp)
        put("hideSmartHubBackground", settings.hideSmartHubBackground)
        put("showNotificationsHeader", settings.showNotificationsHeader)
        put("notificationMaxVisibleCount", settings.notificationMaxVisibleCount)
        put("autoCollapseEmptyNotifications", settings.autoCollapseEmptyNotifications)
        put("groupNotificationsByApp", settings.groupNotificationsByApp)
        put("notificationHistoryEnabled", settings.notificationHistoryEnabled)
        put("notificationHistoryLimit", settings.notificationHistoryLimit)
        put("floatingSearchEnabled", settings.floatingSearchEnabled)
        put("floatingSearchPageScope", settings.floatingSearchPageScope.storageKey)
        if (settings.floatingSearchPageIds.isNotEmpty()) {
            put("floatingSearchPageIds", JSONArray(settings.floatingSearchPageIds.toList()))
        }
        put("floatingSearchPosXFraction", settings.floatingSearchPosXFraction.coerceIn(0f, 1f).toDouble())
        put("floatingSearchPosYFraction", settings.floatingSearchPosYFraction.coerceIn(0f, 1f).toDouble())
        put("floatingSearchTapAction", settings.floatingSearchTapAction.storageKey)
        put("floatingSearchLongPressAction", settings.floatingSearchLongPressAction.storageKey)
        put("floatingSearchSwipeUpAction", settings.floatingSearchSwipeUpAction.storageKey)
        put("floatingSearchSlideAction", settings.floatingSearchSlideAction.storageKey)
        put(
            "floatingSearchButtonOrder",
            JSONArray(FloatingSearchExtraButton.sanitizeOrder(settings.floatingSearchButtonOrder).map { it.storageKey })
        )
        if (settings.smartHubSectionOrder.isNotEmpty()) {
            put("smartHubSectionOrder", JSONArray(settings.smartHubSectionOrder.distinct()))
        }
        put("collapseAutoCollapseContainersOnBack", settings.collapseAutoCollapseContainersOnBack)
        put("smartHubStickyContainerHeaders", settings.smartHubStickyContainerHeaders)
        put("smartHubPinCollapsedScrolledHeaders", settings.smartHubPinCollapsedScrolledHeaders)
        if (settings.notificationIncludePackages.isNotEmpty()) {
            put("notificationIncludePackages", JSONArray(settings.notificationIncludePackages.distinct()))
        }
        if (settings.notificationExcludePackages.isNotEmpty()) {
            put("notificationExcludePackages", JSONArray(settings.notificationExcludePackages.distinct()))
        }
        put("showMostUsedFolderInDrawer", settings.showMostUsedFolderInDrawer)
        put("showNotificationsFolderInDrawer", settings.showNotificationsFolderInDrawer)
        put("showOtherAppsFolderInDrawer", settings.showOtherAppsFolderInDrawer)
        if (settings.notificationsFolderSortMode != null) {
            put("notificationsFolderSortMode", settings.notificationsFolderSortMode.storageKey)
        }
        if (settings.notificationsFolderGridColumns != null) {
            put("notificationsFolderGridColumns", settings.notificationsFolderGridColumns)
        }
        if (settings.notificationsFolderGridRows != null) {
            put("notificationsFolderGridRows", settings.notificationsFolderGridRows)
        }
        if (settings.otherAppsFolderSortMode != null) {
            put("otherAppsFolderSortMode", settings.otherAppsFolderSortMode.storageKey)
        }
        if (settings.otherAppsFolderGridColumns != null) {
            put("otherAppsFolderGridColumns", settings.otherAppsFolderGridColumns)
        }
        if (settings.otherAppsFolderGridRows != null) {
            put("otherAppsFolderGridRows", settings.otherAppsFolderGridRows)
        }
        put("folderPreviewStyle", settings.folderPreviewStyle.storageKey)
        put("appLibraryFolderColumns", settings.appLibraryFolderColumns.coerceIn(2, 3))
        put("showDrawerSections", settings.showDrawerSections)
        put(
            "drawerSectionOrder",
            JSONArray(DrawerSectionOption.sanitizeOrder(settings.drawerSectionOrder).map { it.storageKey })
        )
        put(
            "hiddenDrawerSections",
            JSONArray(settings.hiddenDrawerSections.map { it.storageKey })
        )
        put("showMostUsedFolderSections", settings.showMostUsedFolderSections)
        if (settings.mostUsedFolderSortMode != null) {
            put("mostUsedFolderSortMode", settings.mostUsedFolderSortMode.storageKey)
        }
        if (settings.mostUsedFolderGridColumns != null) {
            put("mostUsedFolderGridColumns", settings.mostUsedFolderGridColumns)
        }
        if (settings.mostUsedFolderGridRows != null) {
            put("mostUsedFolderGridRows", settings.mostUsedFolderGridRows)
        }
        put("mostUsedIncludeApps", settings.mostUsedIncludeApps)
        put("mostUsedIncludeShortcuts", settings.mostUsedIncludeShortcuts)
        put("mostUsedIncludeContacts", settings.mostUsedIncludeContacts)
        put("mostUsedDrawerLimit", settings.mostUsedDrawerLimit)
        put("mostUsedFolderLimit", settings.mostUsedFolderLimit)
        put("recentlyUsedIncludeApps", settings.recentlyUsedIncludeApps)
        put("recentlyUsedIncludeShortcuts", settings.recentlyUsedIncludeShortcuts)
        put("recentlyUsedIncludeContacts", settings.recentlyUsedIncludeContacts)
        put("recentlyUsedIncludeFolders", settings.recentlyUsedIncludeFolders)
        put("recentlyUsedLimit", settings.recentlyUsedLimit)
        put("recentlyUsedStyle", settings.recentlyUsedStyle.storageKey)
        put("iconSizePercent", settings.iconSizePercent)
        put("iconLabelSizeSp", settings.iconLabelSizeSp)
        put("showIconLabelBackground", settings.showIconLabelBackground)
        put("iconShape", settings.iconShape.storageKey)
        put("normalizeIconSizes", settings.normalizeIconSizes)
        put("reshapeLegacyIcons", settings.reshapeLegacyIcons)
        put("enableDebugLogging", settings.enableDebugLogging)
        put("iconBadgeSizePercent", settings.iconBadgeSizePercent)
        put(
            "iconBadgeOrder",
            JSONArray(IconBadgeType.sanitizeOrder(settings.iconBadgeOrder).map { it.storageKey })
        )
        put("pinBadgeCorner", settings.pinBadgeCorner.storageKey)
        put("countBadgeCorner", settings.countBadgeCorner.storageKey)
        put("linkBadgeCorner", settings.linkBadgeCorner.storageKey)
        put("shortcutBadgeCorner", settings.shortcutBadgeCorner.storageKey)
        put("showShortcutOwnerBadge", settings.showShortcutOwnerBadge)
        put("transparentStatusBar", settings.transparentStatusBar)
        put("transparentNavigationBar", settings.transparentNavigationBar)
        put("themeMode", settings.themeMode.storageKey)
        put("transparentSurfaces", settings.transparentSurfaces)
        put("useAmoledInDarkMode", settings.useAmoledInDarkMode)
        put("themeAccent", settings.themeAccent.storageKey)
        put("themeSchemeStyle", settings.themeSchemeStyle.storageKey)
        put("customAccentColorArgb", settings.customAccentColorArgb or (0xFF shl 24))
        put(
            "wallpaperSwatchIndex",
            settings.wallpaperSwatchIndex.coerceIn(0, ThemeAppearanceConfig.MAX_WALLPAPER_SWATCH_COUNT - 1)
        )
        put("themeContrast", settings.themeContrast.storageKey)
        put("themeSurfaceTint", settings.themeSurfaceTint.storageKey)
        put("themeMotionStyle", settings.themeMotionStyle.storageKey)
        put("themeFontStyle", settings.themeFontStyle.storageKey)
        put("surfaceOpacityPercent", settings.surfaceOpacityPercent)
        put("glassBlurRadiusDp", settings.glassBlurRadiusDp)
        put("blurBehindFolder", settings.blurBehindFolder)
        put("blurBehindAppDrawer", settings.blurBehindAppDrawer)
        put("blurSmartHubBackground", settings.blurSmartHubBackground)
        put("widgetBlurEnabled", settings.widgetBlurEnabled)
        put("widgetBlurRadiusDp", settings.widgetBlurRadiusDp)
        put("widgetBlurVibrancyPercent", settings.widgetBlurVibrancyPercent)
        put("widgetBlurGrainEnabled", settings.widgetBlurGrainEnabled)
        put("showWidgetBorders", settings.showWidgetBorders)
        put("showWeatherInSmartHub", settings.showWeatherInSmartHub)
        put("weatherProvider", settings.weatherProvider.storageKey)
        put("weatherApiKey", settings.weatherApiKey)
        put("openWeatherApiKey", settings.openWeatherApiKey)
        put("weatherUseFahrenheit", settings.weatherUseFahrenheit)
        put("weatherManualLocation", settings.weatherManualLocation)
        put("weatherUpdateIntervalMinutes", settings.weatherUpdateIntervalMinutes)
        put("weatherShowFeelsLike", settings.weatherShowFeelsLike)
        put("weatherShowHighLow", settings.weatherShowHighLow)
        put("weatherShowHumidity", settings.weatherShowHumidity)
        put("weatherShowPrecipitation", settings.weatherShowPrecipitation)
        put("weatherShowWind", settings.weatherShowWind)
        put("weatherShowSunrise", settings.weatherShowSunrise)
        put("weatherShowSunset", settings.weatherShowSunset)
        put("showCalendarInSmartHub", settings.showCalendarInSmartHub)
        put("calendarEventCount", settings.calendarEventCount)
        put("doubleTapHomeAction", settings.doubleTapHomeAction.storageKey)
        put("doubleTapHomeTarget", settings.doubleTapHomeTarget)
        put("swipeUpHomeAction", settings.swipeUpHomeAction.storageKey)
        put("swipeUpHomeTarget", settings.swipeUpHomeTarget)
        put("swipeDownHomeAction", settings.swipeDownHomeAction.storageKey)
        put("swipeDownHomeTarget", settings.swipeDownHomeTarget)
        put("drawerSwipeDownToClose", settings.drawerSwipeDownToClose)
        put("directCallContacts", settings.directCallContacts)
        put("lockHiddenItemsVault", settings.lockHiddenItemsVault)
        put("appLockTimeoutSeconds", AppLockConfig.sanitizeTimeoutSeconds(settings.appLockTimeoutSeconds))
        put("redactLockedAppNotifications", settings.redactLockedAppNotifications)
        put("hidePrivateSpaceInDrawer", settings.hidePrivateSpaceInDrawer)
    }
}
