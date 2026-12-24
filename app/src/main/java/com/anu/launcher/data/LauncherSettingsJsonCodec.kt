package com.anu.launcher.data

import com.anu.launcher.model.BadgeCornerPosition
import com.anu.launcher.model.CalendarWidgetConfig
import com.anu.launcher.model.CompactChipConfig
import com.anu.launcher.model.DrawerBrowseSection
import com.anu.launcher.model.DrawerKeyboardMode
import com.anu.launcher.model.DrawerLayoutConfig
import com.anu.launcher.model.DrawerSearchBarPosition
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.DrawerViewType
import com.anu.launcher.model.FolderGridConfig
import com.anu.launcher.model.FolderPreviewStyle
import com.anu.launcher.model.FolderSortMode
import com.anu.launcher.model.HomeGestureAction
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.IconAppearanceConfig
import com.anu.launcher.model.IconBadgeConfig
import com.anu.launcher.model.IconBadgeType
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.model.FrequentConfig
import com.anu.launcher.model.NotificationSwipeAction
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.DockAppearanceConfig
import com.anu.launcher.model.DockTokens
import com.anu.launcher.model.ThemeAccentOption
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.ThemeContrastOption
import com.anu.launcher.model.ThemeFontStyleOption
import com.anu.launcher.model.ThemeModeOption
import com.anu.launcher.model.ThemeMotionStyleOption
import com.anu.launcher.model.ThemeSchemeStyleOption
import com.anu.launcher.model.ThemeSurfaceTintOption
import com.anu.launcher.model.WeatherConfig
import com.anu.launcher.service.AppLockConfig
import org.json.JSONArray
import org.json.JSONObject

private fun parseSmartFolderSort(key: String?): FolderSortMode? =
    FolderSortMode.fromStorageKeyOrNull(key)
        ?.takeIf { it == FolderSortMode.NAME || it == FolderSortMode.USAGE }

private val LauncherSettingsCodec: JsonObjectCodec<LauncherSettings> = jsonObjectCodec(::LauncherSettings) {
    // Home layout & spacing
    bool("showPageIndicator", { it.showPageIndicator }, { copy(showPageIndicator = it) })
    bool("autoRemoveEmptyPages", { it.autoRemoveEmptyPages }, { copy(autoRemoveEmptyPages = it) })
    int("homeHorizontalMarginDp", { it.homeHorizontalMarginDp }, { copy(homeHorizontalMarginDp = it) }, LayoutSpacingConfig.MIN_HOME_HORIZONTAL_MARGIN_DP, LayoutSpacingConfig.MAX_HOME_HORIZONTAL_MARGIN_DP)
    int("homeVerticalMarginDp", { it.homeVerticalMarginDp }, { copy(homeVerticalMarginDp = it) }, LayoutSpacingConfig.MIN_HOME_VERTICAL_MARGIN_DP, LayoutSpacingConfig.MAX_HOME_VERTICAL_MARGIN_DP)
    int("iconTilePaddingDp", { it.iconTilePaddingDp }, { copy(iconTilePaddingDp = it) }, LayoutSpacingConfig.MIN_ICON_TILE_PADDING_DP, LayoutSpacingConfig.MAX_ICON_TILE_PADDING_DP)
    int("widgetPaddingDp", { it.widgetPaddingDp }, { copy(widgetPaddingDp = it) }, LayoutSpacingConfig.MIN_WIDGET_PADDING_DP, LayoutSpacingConfig.MAX_WIDGET_PADDING_DP)
    int("homeColumns", { it.homeColumns }, { copy(homeColumns = it) }, HomeGridConfig.MIN_COLUMNS, HomeGridConfig.MAX_COLUMNS)
    int("homeRows", { it.homeRows }, { copy(homeRows = it) }, HomeGridConfig.MIN_ROWS, HomeGridConfig.MAX_ROWS)
    bool("subGridPositioning", { it.subGridPositioning }, { copy(subGridPositioning = it) })
    bool("allowOverlappingWidgets", { it.allowOverlappingWidgets }, { copy(allowOverlappingWidgets = it) })
    bool("lockLayoutEditing", { it.lockLayoutEditing }, { copy(lockLayoutEditing = it) })

    // Folders & smart lists
    bool("showFolderSections", { it.showFolderSections }, { copy(showFolderSections = it) })
    int("folderColumns", { it.folderColumns }, { copy(folderColumns = it) }, sanitize = FolderGridConfig::sanitizeColumns)
    int("folderRows", { it.folderRows }, { copy(folderRows = it) }, sanitize = FolderGridConfig::sanitizeRows)
    enumField("folderSortMode", { it.folderSortMode }, { copy(folderSortMode = it) }, FolderSortMode::fromStorageKey)
    enumField("folderPreviewStyle", { it.folderPreviewStyle }, { copy(folderPreviewStyle = it) }, FolderPreviewStyle::fromStorageKey)
    int("appLibraryFolderColumns", { it.appLibraryFolderColumns }, { copy(appLibraryFolderColumns = it) }, 2, 3, sanitizeOnWrite = true)
    custom(
        read = { s, acc ->
            val showFolder = when {
                s.has("showFrequentFolderInDrawer") -> s.optBoolean("showFrequentFolderInDrawer", acc.showFrequentFolderInDrawer)
                s.has("showMostUsedFolderInDrawer") -> s.optBoolean("showMostUsedFolderInDrawer", acc.showFrequentFolderInDrawer)
                else -> acc.showFrequentFolderInDrawer
            }
            val showSections = when {
                s.has("showFrequentFolderSections") -> s.optBoolean("showFrequentFolderSections", acc.showFrequentFolderSections)
                s.has("showMostUsedFolderSections") -> s.optBoolean("showMostUsedFolderSections", acc.showFrequentFolderSections)
                else -> acc.showFrequentFolderSections
            }
            val folderSort = s.optStringOrNull("frequentFolderSortMode")?.let(::parseSmartFolderSort)
                ?: s.optStringOrNull("mostUsedFolderSortMode")?.let(::parseSmartFolderSort)
                ?: acc.frequentFolderSortMode
            val folderCols = (s.optIntOrNull("frequentFolderGridColumns") ?: s.optIntOrNull("mostUsedFolderGridColumns"))
                ?.let(FolderGridConfig::sanitizeColumns)
                ?: acc.frequentFolderGridColumns
            val folderRows = (s.optIntOrNull("frequentFolderGridRows") ?: s.optIntOrNull("mostUsedFolderGridRows"))
                ?.let(FolderGridConfig::sanitizeRows)
                ?: acc.frequentFolderGridRows
            val incApps = when {
                s.has("frequentIncludeApps") -> s.optBoolean("frequentIncludeApps", acc.frequentIncludeApps)
                s.has("mostUsedIncludeApps") -> s.optBoolean("mostUsedIncludeApps", acc.frequentIncludeApps)
                else -> acc.frequentIncludeApps
            }
            val incShortcuts = when {
                s.has("frequentIncludeShortcuts") -> s.optBoolean("frequentIncludeShortcuts", acc.frequentIncludeShortcuts)
                s.has("mostUsedIncludeShortcuts") -> s.optBoolean("mostUsedIncludeShortcuts", acc.frequentIncludeShortcuts)
                else -> acc.frequentIncludeShortcuts
            }
            val incContacts = when {
                s.has("frequentIncludeContacts") -> s.optBoolean("frequentIncludeContacts", acc.frequentIncludeContacts)
                s.has("mostUsedIncludeContacts") -> s.optBoolean("mostUsedIncludeContacts", acc.frequentIncludeContacts)
                else -> acc.frequentIncludeContacts
            }
            val incFolders = when {
                s.has("frequentIncludeFolders") -> s.optBoolean("frequentIncludeFolders", acc.frequentIncludeFolders)
                s.has("recentlyUsedIncludeFolders") -> s.optBoolean("recentlyUsedIncludeFolders", acc.frequentIncludeFolders)
                else -> acc.frequentIncludeFolders
            }
            val drawerLimit = when {
                s.has("frequentDrawerLimit") -> FrequentConfig.sanitizeDrawerLimit(s.optInt("frequentDrawerLimit", acc.frequentDrawerLimit))
                s.has("mostUsedDrawerLimit") -> FrequentConfig.sanitizeDrawerLimit(s.optInt("mostUsedDrawerLimit", acc.frequentDrawerLimit))
                else -> acc.frequentDrawerLimit
            }
            val folderLimit = when {
                s.has("frequentFolderLimit") -> s.optInt("frequentFolderLimit", acc.frequentFolderLimit).coerceIn(SmartFolders.MIN_FOLDER_LIMIT, SmartFolders.MAX_FOLDER_LIMIT)
                s.has("mostUsedFolderLimit") -> s.optInt("mostUsedFolderLimit", acc.frequentFolderLimit).coerceIn(SmartFolders.MIN_FOLDER_LIMIT, SmartFolders.MAX_FOLDER_LIMIT)
                else -> acc.frequentFolderLimit
            }
            acc.copy(
                showFrequentFolderInDrawer = showFolder,
                showFrequentFolderSections = showSections,
                frequentFolderSortMode = folderSort,
                frequentFolderGridColumns = folderCols,
                frequentFolderGridRows = folderRows,
                frequentIncludeApps = incApps,
                frequentIncludeShortcuts = incShortcuts,
                frequentIncludeContacts = incContacts,
                frequentIncludeFolders = incFolders,
                frequentDrawerLimit = drawerLimit,
                frequentFolderLimit = folderLimit
            )
        },
        write = { out, v ->
            out.put("showFrequentFolderInDrawer", v.showFrequentFolderInDrawer)
            out.put("showFrequentFolderSections", v.showFrequentFolderSections)
            v.frequentFolderSortMode?.let { out.put("frequentFolderSortMode", it.storageKey) }
            v.frequentFolderGridColumns?.let { out.put("frequentFolderGridColumns", it) }
            v.frequentFolderGridRows?.let { out.put("frequentFolderGridRows", it) }
            out.put("frequentIncludeApps", v.frequentIncludeApps)
            out.put("frequentIncludeShortcuts", v.frequentIncludeShortcuts)
            out.put("frequentIncludeContacts", v.frequentIncludeContacts)
            out.put("frequentIncludeFolders", v.frequentIncludeFolders)
            out.put("frequentDrawerLimit", v.frequentDrawerLimit)
            out.put("frequentFolderLimit", v.frequentFolderLimit)
        }
    )
    bool("showNotificationsFolderInDrawer", { it.showNotificationsFolderInDrawer }, { copy(showNotificationsFolderInDrawer = it) })
    bool("showOtherAppsFolderInDrawer", { it.showOtherAppsFolderInDrawer }, { copy(showOtherAppsFolderInDrawer = it) })
    nullableEnumField("notificationsFolderSortMode", { it.notificationsFolderSortMode }, { copy(notificationsFolderSortMode = it) }, ::parseSmartFolderSort)
    nullableInt("notificationsFolderGridColumns", { it.notificationsFolderGridColumns }, { copy(notificationsFolderGridColumns = it) }, FolderGridConfig::sanitizeColumns)
    nullableInt("notificationsFolderGridRows", { it.notificationsFolderGridRows }, { copy(notificationsFolderGridRows = it) }, FolderGridConfig::sanitizeRows)
    nullableEnumField("otherAppsFolderSortMode", { it.otherAppsFolderSortMode }, { copy(otherAppsFolderSortMode = it) }, ::parseSmartFolderSort)
    nullableInt("otherAppsFolderGridColumns", { it.otherAppsFolderGridColumns }, { copy(otherAppsFolderGridColumns = it) }, FolderGridConfig::sanitizeColumns)
    nullableInt("otherAppsFolderGridRows", { it.otherAppsFolderGridRows }, { copy(otherAppsFolderGridRows = it) }, FolderGridConfig::sanitizeRows)

    // App Drawer & chips
    int("drawerColumns", { it.drawerColumns }, { copy(drawerColumns = it) }, HomeGridConfig.MIN_DRAWER_COLUMNS, HomeGridConfig.MAX_DRAWER_COLUMNS)
    int("compactChipSizePercent", { it.compactChipSizePercent }, { copy(compactChipSizePercent = it) }, sanitize = CompactChipConfig::sanitizeSizePercent)
    int("compactChipCornerRadiusDp", { it.compactChipCornerRadiusDp }, { copy(compactChipCornerRadiusDp = it) }, sanitize = CompactChipConfig::sanitizeCornerRadiusDp)
    enumField("drawerSearchBarPosition", { it.drawerSearchBarPosition }, { copy(drawerSearchBarPosition = it) }, DrawerSearchBarPosition::fromStorageKey)
    enumField("drawerKeyboardMode", { it.drawerKeyboardMode }, { copy(drawerKeyboardMode = it) }, DrawerKeyboardMode::fromStorageKey)
    int("drawerAzPadWidthPercent", { it.drawerAzPadWidthPercent }, { copy(drawerAzPadWidthPercent = it) }, DrawerLayoutConfig.MIN_AZ_PAD_WIDTH_PERCENT, DrawerLayoutConfig.MAX_AZ_PAD_WIDTH_PERCENT)
    bool("drawerAzPadDimBackground", { it.drawerAzPadDimBackground }, { copy(drawerAzPadDimBackground = it) })
    enumField("drawerSortMode", { it.drawerSortMode }, { copy(drawerSortMode = it) }, DrawerSortMode::fromStorageKey)
    enumField("drawerViewType", { it.drawerViewType }, { copy(drawerViewType = it) }, DrawerViewType::fromStorageKey)
    bool("resetDrawerSortOnBack", { it.resetDrawerSortOnBack }, { copy(resetDrawerSortOnBack = it) })
    bool("showDrawerSections", { it.showDrawerSections }, { copy(showDrawerSections = it) })
    custom(
        read = { s, acc ->
            val order = DrawerBrowseSection.sanitizeOrder(
                s.optEnumList("drawerSectionOrder", DrawerBrowseSection::fromStorageKeyOrNull)
                    .takeIf { s.has("drawerSectionOrder") }
            )
            acc.copy(drawerSectionOrder = order)
        },
        write = { out, v ->
            out.put("drawerSectionOrder", JSONArray(DrawerBrowseSection.sanitizeOrder(v.drawerSectionOrder).map { it.storageKey }))
        }
    )
    custom(
        read = { s, acc ->
            val hidden = if (s.has("hiddenDrawerSections")) {
                s.optEnumList("hiddenDrawerSections", DrawerBrowseSection::fromStorageKeyOrNull).distinct()
            } else {
                acc.hiddenDrawerSections
            }
            acc.copy(hiddenDrawerSections = hidden)
        },
        write = { out, v ->
            if (v.hiddenDrawerSections.isNotEmpty()) {
                out.put("hiddenDrawerSections", JSONArray(v.hiddenDrawerSections.distinct().map { it.storageKey }))
            }
        }
    )

    // Notifications & built-in widgets
    bool("showNotificationBadges", { it.showNotificationBadges }, { copy(showNotificationBadges = it) })
    bool("openNotificationDialogOnAppTap", { it.openNotificationDialogOnAppTap }, { copy(openNotificationDialogOnAppTap = it) })
    bool("hideOngoingNotifications", { it.hideOngoingNotifications }, { copy(hideOngoingNotifications = it) })
    enumField("notificationSwipeLeftAction", { it.notificationSwipeLeftAction }, { copy(notificationSwipeLeftAction = it) }, { NotificationSwipeAction.fromStorageKey(it, NotificationSwipeAction.DISMISS) })
    enumField("notificationSwipeRightAction", { it.notificationSwipeRightAction }, { copy(notificationSwipeRightAction = it) }, { NotificationSwipeAction.fromStorageKey(it, NotificationSwipeAction.DISMISS) })
    int("notificationSnoozeMinutes", { it.notificationSnoozeMinutes }, { copy(notificationSnoozeMinutes = it) }, NotificationWidgetConfig.MIN_SNOOZE_MINUTES, NotificationWidgetConfig.MAX_SNOOZE_MINUTES)
    bool("showNotificationCloseButton", { it.showNotificationCloseButton }, { copy(showNotificationCloseButton = it) })
    bool("showNotificationSnoozeButton", { it.showNotificationSnoozeButton }, { copy(showNotificationSnoozeButton = it) })
    bool("notificationCloseButtonOnLeft", { it.notificationCloseButtonOnLeft }, { copy(notificationCloseButtonOnLeft = it) })
    int("notificationControlButtonScalePercent", { it.notificationControlButtonScalePercent }, { copy(notificationControlButtonScalePercent = it) }, NotificationWidgetConfig.MIN_CONTROL_BUTTON_SCALE_PERCENT, NotificationWidgetConfig.MAX_CONTROL_BUTTON_SCALE_PERCENT)
    int("notificationActionButtonScalePercent", { it.notificationActionButtonScalePercent }, { copy(notificationActionButtonScalePercent = it) }, NotificationWidgetConfig.MIN_ACTION_BUTTON_SCALE_PERCENT, NotificationWidgetConfig.MAX_ACTION_BUTTON_SCALE_PERCENT)
    int("cardCornerRadiusDp", { it.cardCornerRadiusDp }, { copy(cardCornerRadiusDp = it) }, NotificationWidgetConfig.MIN_CORNER_RADIUS_DP, NotificationWidgetConfig.MAX_CORNER_RADIUS_DP)
    int("notificationTextScalePercent", { it.notificationTextScalePercent }, { copy(notificationTextScalePercent = it) }, NotificationWidgetConfig.MIN_TEXT_SCALE_PERCENT, NotificationWidgetConfig.MAX_TEXT_SCALE_PERCENT)
    int("notificationHeaderTextScalePercent", { it.notificationHeaderTextScalePercent }, { copy(notificationHeaderTextScalePercent = it) }, NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT, NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT)
    int("notificationTitleTextScalePercent", { it.notificationTitleTextScalePercent }, { copy(notificationTitleTextScalePercent = it) }, NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT, NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT)
    int("notificationBodyTextScalePercent", { it.notificationBodyTextScalePercent }, { copy(notificationBodyTextScalePercent = it) }, NotificationWidgetConfig.MIN_ELEMENT_TEXT_SCALE_PERCENT, NotificationWidgetConfig.MAX_ELEMENT_TEXT_SCALE_PERCENT)
    int("notificationImageScalePercent", { it.notificationImageScalePercent }, { copy(notificationImageScalePercent = it) }, NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT, NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT)
    int("notificationAppIconScalePercent", { it.notificationAppIconScalePercent }, { copy(notificationAppIconScalePercent = it) }, NotificationWidgetConfig.MIN_APP_ICON_SCALE_PERCENT, NotificationWidgetConfig.MAX_APP_ICON_SCALE_PERCENT)
    int("notificationThumbScalePercent", { it.notificationThumbScalePercent }, { copy(notificationThumbScalePercent = it) }, NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT, NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT)
    int("notificationBigPictureScalePercent", { it.notificationBigPictureScalePercent }, { copy(notificationBigPictureScalePercent = it) }, NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT, NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT)
    int("notificationChatPhotoScalePercent", { it.notificationChatPhotoScalePercent }, { copy(notificationChatPhotoScalePercent = it) }, NotificationWidgetConfig.MIN_IMAGE_SCALE_PERCENT, NotificationWidgetConfig.MAX_IMAGE_SCALE_PERCENT)
    int("notificationItemSpacingDp", { it.notificationItemSpacingDp }, { copy(notificationItemSpacingDp = it) }, NotificationWidgetConfig.MIN_ITEM_SPACING_DP, NotificationWidgetConfig.MAX_ITEM_SPACING_DP)
    custom(
        read = { s, acc ->
            val pad = when {
                s.has("notificationCardPaddingDp") -> s.optInt("notificationCardPaddingDp", acc.notificationCardPaddingDp)
                s.has("smartHubPaddingDp") -> s.optInt("smartHubPaddingDp", acc.notificationCardPaddingDp)
                else -> acc.notificationCardPaddingDp
            }.coerceIn(NotificationWidgetConfig.MIN_CARD_PADDING_DP, NotificationWidgetConfig.MAX_CARD_PADDING_DP)
            val hideBg = when {
                s.has("hideNotificationsBackground") -> s.optBoolean("hideNotificationsBackground", acc.hideNotificationsBackground)
                s.has("hideSmartHubBackground") -> s.optBoolean("hideSmartHubBackground", acc.hideNotificationsBackground)
                else -> acc.hideNotificationsBackground
            }
            acc.copy(notificationCardPaddingDp = pad, hideNotificationsBackground = hideBg)
        },
        write = { out, v ->
            out.put("notificationCardPaddingDp", v.notificationCardPaddingDp)
            out.put("hideNotificationsBackground", v.hideNotificationsBackground)
        }
    )
    bool("showNotificationsHeader", { it.showNotificationsHeader }, { copy(showNotificationsHeader = it) })
    int("notificationMaxVisibleCount", { it.notificationMaxVisibleCount }, { copy(notificationMaxVisibleCount = it) }, NotificationWidgetConfig.MIN_MAX_VISIBLE_COUNT, NotificationWidgetConfig.MAX_MAX_VISIBLE_COUNT)
    bool("autoCollapseEmptyNotifications", { it.autoCollapseEmptyNotifications }, { copy(autoCollapseEmptyNotifications = it) })
    bool("groupNotificationsByApp", { it.groupNotificationsByApp }, { copy(groupNotificationsByApp = it) })
    bool("notificationHistoryEnabled", { it.notificationHistoryEnabled }, { copy(notificationHistoryEnabled = it) })
    int("notificationHistoryLimit", { it.notificationHistoryLimit }, { copy(notificationHistoryLimit = it) }, NotificationWidgetConfig.MIN_HISTORY_LIMIT, NotificationWidgetConfig.MAX_HISTORY_LIMIT)
    custom(
        read = { s, acc ->
            val rawTokens = when {
                s.has("dockTokens") -> s.optNonBlankStringList("dockTokens")
                s.has("smartHubDockTokens") -> s.optNonBlankStringList("smartHubDockTokens")
                else -> null
            }
            val collapseBack = when {
                s.has("collapseAutoCollapseWidgetsOnBack") -> s.optBoolean("collapseAutoCollapseWidgetsOnBack", acc.collapseAutoCollapseWidgetsOnBack)
                s.has("collapseAutoCollapseContainersOnBack") -> s.optBoolean("collapseAutoCollapseContainersOnBack", acc.collapseAutoCollapseWidgetsOnBack)
                else -> acc.collapseAutoCollapseWidgetsOnBack
            }
            val stickyGroups = when {
                s.has("stickyNotificationGroupHeaders") -> s.optBoolean("stickyNotificationGroupHeaders", acc.stickyNotificationGroupHeaders)
                s.has("smartHubStickyContainerHeaders") -> s.optBoolean("smartHubStickyContainerHeaders", acc.stickyNotificationGroupHeaders)
                else -> acc.stickyNotificationGroupHeaders
            }
            acc.copy(
                dockTokens = if (rawTokens != null) DockTokens.sanitize(rawTokens) else acc.dockTokens,
                collapseAutoCollapseWidgetsOnBack = collapseBack,
                stickyNotificationGroupHeaders = stickyGroups
            )
        },
        write = { out, v ->
            out.put("dockTokens", JSONArray(DockTokens.sanitize(v.dockTokens)))
            out.put("collapseAutoCollapseWidgetsOnBack", v.collapseAutoCollapseWidgetsOnBack)
            out.put("stickyNotificationGroupHeaders", v.stickyNotificationGroupHeaders)
        }
    )
    bool("dockShowBackground", { it.dockShowBackground }, { copy(dockShowBackground = it) })
    int("dockIconSizePercent", { it.dockIconSizePercent }, { copy(dockIconSizePercent = it) }, sanitize = DockAppearanceConfig::sanitizeIconSizePercent, sanitizeOnWrite = true)
    bool("hideAppDrawerWidgetMenuBar", { it.hideAppDrawerWidgetMenuBar }, { copy(hideAppDrawerWidgetMenuBar = it) })
    stringList("notificationIncludePackages", { it.notificationIncludePackages }, { copy(notificationIncludePackages = it) })
    stringList("notificationExcludePackages", { it.notificationExcludePackages }, { copy(notificationExcludePackages = it) })

    // Icons & badges
    int("iconSizePercent", { it.iconSizePercent }, { copy(iconSizePercent = it) }, IconAppearanceConfig.MIN_SIZE_PERCENT, IconAppearanceConfig.MAX_SIZE_PERCENT)
    int("iconLabelSizeSp", { it.iconLabelSizeSp }, { copy(iconLabelSizeSp = it) }, IconAppearanceConfig.MIN_LABEL_SIZE_SP, IconAppearanceConfig.MAX_LABEL_SIZE_SP)
    bool("showIconLabelBackground", { it.showIconLabelBackground }, { copy(showIconLabelBackground = it) })
    enumField("iconShape", { it.iconShape }, { copy(iconShape = it) }, IconShapeOption::fromStorageKey)
    bool("normalizeIconSizes", { it.normalizeIconSizes }, { copy(normalizeIconSizes = it) })
    bool("reshapeLegacyIcons", { it.reshapeLegacyIcons }, { copy(reshapeLegacyIcons = it) })
    int("iconBadgeSizePercent", { it.iconBadgeSizePercent }, { copy(iconBadgeSizePercent = it) }, sanitize = IconBadgeConfig::sanitizeSizePercent)
    custom(
        read = { s, acc ->
            val order = IconBadgeType.sanitizeOrder(
                s.optEnumList("iconBadgeOrder", IconBadgeType::fromStorageKeyOrNull).takeIf { s.has("iconBadgeOrder") }
            )
            acc.copy(iconBadgeOrder = order)
        },
        write = { out, v ->
            out.put("iconBadgeOrder", JSONArray(IconBadgeType.sanitizeOrder(v.iconBadgeOrder).map { it.storageKey }))
        }
    )
    enumField("pinBadgeCorner", { it.pinBadgeCorner }, { copy(pinBadgeCorner = it) }, { BadgeCornerPosition.fromStorageKey(it, IconBadgeConfig.DEFAULT_PIN_CORNER) })
    enumField("countBadgeCorner", { it.countBadgeCorner }, { copy(countBadgeCorner = it) }, { BadgeCornerPosition.fromStorageKey(it, IconBadgeConfig.DEFAULT_COUNT_CORNER) })
    enumField("linkBadgeCorner", { it.linkBadgeCorner }, { copy(linkBadgeCorner = it) }, { BadgeCornerPosition.fromStorageKey(it, IconBadgeConfig.DEFAULT_LINK_CORNER) })
    enumField("shortcutBadgeCorner", { it.shortcutBadgeCorner }, { copy(shortcutBadgeCorner = it) }, { BadgeCornerPosition.fromStorageKey(it, IconBadgeConfig.DEFAULT_SHORTCUT_CORNER) })
    bool("showShortcutOwnerBadge", { it.showShortcutOwnerBadge }, { copy(showShortcutOwnerBadge = it) })

    // Theme, blur & system bars
    bool("transparentStatusBar", { it.transparentStatusBar }, { copy(transparentStatusBar = it) })
    bool("transparentNavigationBar", { it.transparentNavigationBar }, { copy(transparentNavigationBar = it) })
    enumField("themeMode", { it.themeMode }, { copy(themeMode = it) }, ThemeModeOption::fromStorageKey)
    bool("transparentSurfaces", { it.transparentSurfaces }, { copy(transparentSurfaces = it) })
    bool("useAmoledInDarkMode", { it.useAmoledInDarkMode }, { copy(useAmoledInDarkMode = it) })
    enumField("themeAccent", { it.themeAccent }, { copy(themeAccent = it) }, ThemeAccentOption::fromStorageKey)
    enumField("themeSchemeStyle", { it.themeSchemeStyle }, { copy(themeSchemeStyle = it) }, ThemeSchemeStyleOption::fromStorageKey)
    int("customAccentColorArgb", { it.customAccentColorArgb }, { copy(customAccentColorArgb = it) }, sanitize = { it or (0xFF shl 24) }, sanitizeOnWrite = true)
    int("wallpaperSwatchIndex", { it.wallpaperSwatchIndex }, { copy(wallpaperSwatchIndex = it) }, 0, ThemeAppearanceConfig.MAX_WALLPAPER_SWATCH_COUNT - 1, sanitizeOnWrite = true)
    enumField("themeContrast", { it.themeContrast }, { copy(themeContrast = it) }, ThemeContrastOption::fromStorageKey)
    enumField("themeSurfaceTint", { it.themeSurfaceTint }, { copy(themeSurfaceTint = it) }, ThemeSurfaceTintOption::fromStorageKey)
    enumField("themeMotionStyle", { it.themeMotionStyle }, { copy(themeMotionStyle = it) }, ThemeMotionStyleOption::fromStorageKey)
    int("transitionDurationMs", { it.transitionDurationMs }, { copy(transitionDurationMs = it) }, ThemeAppearanceConfig.MIN_TRANSITION_DURATION_MS, ThemeAppearanceConfig.MAX_TRANSITION_DURATION_MS)
    enumField("themeFontStyle", { it.themeFontStyle }, { copy(themeFontStyle = it) }, ThemeFontStyleOption::fromStorageKey)
    int("surfaceOpacityPercent", { it.surfaceOpacityPercent }, { copy(surfaceOpacityPercent = it) }, ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT, ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT)
    int("glassBlurRadiusDp", { it.glassBlurRadiusDp }, { copy(glassBlurRadiusDp = it) }, ThemeAppearanceConfig.MIN_GLASS_BLUR_RADIUS_DP, ThemeAppearanceConfig.MAX_GLASS_BLUR_RADIUS_DP)
    bool("blurBehindFolder", { it.blurBehindFolder }, { copy(blurBehindFolder = it) })
    bool("blurBehindAppDrawer", { it.blurBehindAppDrawer }, { copy(blurBehindAppDrawer = it) })
    bool("widgetBlurEnabled", { it.widgetBlurEnabled }, { copy(widgetBlurEnabled = it) })
    int("widgetBlurRadiusDp", { it.widgetBlurRadiusDp }, { copy(widgetBlurRadiusDp = it) }, ThemeAppearanceConfig.MIN_WIDGET_BLUR_RADIUS_DP, ThemeAppearanceConfig.MAX_WIDGET_BLUR_RADIUS_DP)
    int("widgetBlurVibrancyPercent", { it.widgetBlurVibrancyPercent }, { copy(widgetBlurVibrancyPercent = it) }, ThemeAppearanceConfig.MIN_GLASS_VIBRANCY_PERCENT, ThemeAppearanceConfig.MAX_GLASS_VIBRANCY_PERCENT)
    bool("widgetBlurGrainEnabled", { it.widgetBlurGrainEnabled }, { copy(widgetBlurGrainEnabled = it) })
    bool("showWidgetBorders", { it.showWidgetBorders }, { copy(showWidgetBorders = it) })
    custom(
        read = { s, acc ->
            acc.copy(
                themeColorOverrides = ThemePresetCodec.parseColorOverridesJson(s.optJSONObject("themeColorOverrides")),
                surfaceColorOverrides = ThemePresetCodec.parseSurfaceOverridesJson(s.optJSONObject("surfaceColorOverrides"))
            )
        },
        write = { out, v ->
            if (!v.themeColorOverrides.isEmpty) {
                out.put("themeColorOverrides", ThemePresetCodec.colorOverridesToJson(v.themeColorOverrides))
            }
            if (!v.surfaceColorOverrides.isEmpty) {
                out.put("surfaceColorOverrides", ThemePresetCodec.surfaceOverridesToJson(v.surfaceColorOverrides))
            }
        }
    )

    // Weather & Calendar
    custom(
        read = { s, acc ->
            val showW = when {
                s.has("showWeatherWidget") -> s.optBoolean("showWeatherWidget", acc.showWeatherWidget)
                s.has("showWeatherInSmartHub") -> s.optBoolean("showWeatherInSmartHub", acc.showWeatherWidget)
                else -> acc.showWeatherWidget
            }
            acc.copy(showWeatherWidget = showW)
        },
        write = { out, v -> out.put("showWeatherWidget", v.showWeatherWidget) }
    )
    string("weatherApiKey", { it.weatherApiKey }, { copy(weatherApiKey = it) })
    bool("weatherUseFahrenheit", { it.weatherUseFahrenheit }, { copy(weatherUseFahrenheit = it) })
    string("weatherManualLocation", { it.weatherManualLocation }, { copy(weatherManualLocation = it) })
    int("weatherUpdateIntervalMinutes", { it.weatherUpdateIntervalMinutes }, { copy(weatherUpdateIntervalMinutes = it) }, WeatherConfig.MIN_UPDATE_INTERVAL_MINUTES, WeatherConfig.MAX_UPDATE_INTERVAL_MINUTES)
    bool("weatherShowFeelsLike", { it.weatherShowFeelsLike }, { copy(weatherShowFeelsLike = it) })
    bool("weatherShowHighLow", { it.weatherShowHighLow }, { copy(weatherShowHighLow = it) })
    bool("weatherShowHumidity", { it.weatherShowHumidity }, { copy(weatherShowHumidity = it) })
    bool("weatherShowPrecipitation", { it.weatherShowPrecipitation }, { copy(weatherShowPrecipitation = it) })
    bool("weatherShowWind", { it.weatherShowWind }, { copy(weatherShowWind = it) })
    bool("weatherShowSunrise", { it.weatherShowSunrise }, { copy(weatherShowSunrise = it) })
    bool("weatherShowSunset", { it.weatherShowSunset }, { copy(weatherShowSunset = it) })
    custom(
        read = { s, acc ->
            val showC = when {
                s.has("showCalendarWidget") -> s.optBoolean("showCalendarWidget", acc.showCalendarWidget)
                s.has("showCalendarInSmartHub") -> s.optBoolean("showCalendarInSmartHub", acc.showCalendarWidget)
                else -> acc.showCalendarWidget
            }
            acc.copy(showCalendarWidget = showC)
        },
        write = { out, v -> out.put("showCalendarWidget", v.showCalendarWidget) }
    )
    int("calendarEventCount", { it.calendarEventCount }, { copy(calendarEventCount = it) }, CalendarWidgetConfig.MIN_EVENT_COUNT, CalendarWidgetConfig.MAX_EVENT_COUNT)

    // Gestures, privacy & diagnostics
    enumField("doubleTapHomeAction", { it.doubleTapHomeAction }, { copy(doubleTapHomeAction = it) }, { HomeGestureAction.fromStorageKey(it, HomeGestureAction.LOCK_SCREEN) })
    string("doubleTapHomeTarget", { it.doubleTapHomeTarget }, { copy(doubleTapHomeTarget = it) }, trim = true)
    enumField("swipeUpHomeAction", { it.swipeUpHomeAction }, { copy(swipeUpHomeAction = it) }, { HomeGestureAction.fromStorageKey(it, HomeGestureAction.OPEN_SEARCH) })
    string("swipeUpHomeTarget", { it.swipeUpHomeTarget }, { copy(swipeUpHomeTarget = it) }, trim = true)
    enumField("swipeDownHomeAction", { it.swipeDownHomeAction }, { copy(swipeDownHomeAction = it) }, { HomeGestureAction.fromStorageKey(it, HomeGestureAction.OPEN_SEARCH) })
    string("swipeDownHomeTarget", { it.swipeDownHomeTarget }, { copy(swipeDownHomeTarget = it) }, trim = true)
    bool("drawerSwipeDownToClose", { it.drawerSwipeDownToClose }, { copy(drawerSwipeDownToClose = it) })
    bool("directCallContacts", { it.directCallContacts }, { copy(directCallContacts = it) })
    bool("lockHiddenItemsVault", { it.lockHiddenItemsVault }, { copy(lockHiddenItemsVault = it) })
    int("appLockTimeoutSeconds", { it.appLockTimeoutSeconds }, { copy(appLockTimeoutSeconds = it) }, sanitize = AppLockConfig::sanitizeTimeoutSeconds, sanitizeOnWrite = true)
    bool("redactLockedAppNotifications", { it.redactLockedAppNotifications }, { copy(redactLockedAppNotifications = it) })
    bool("hidePrivateSpaceInDrawer", { it.hidePrivateSpaceInDrawer }, { copy(hidePrivateSpaceInDrawer = it) })
    bool("enableDebugLogging", { it.enableDebugLogging }, { copy(enableDebugLogging = it) })
}

internal fun parseLauncherSettingsJson(settingsObj: JSONObject?): LauncherSettings =
    LauncherSettingsCodec.decode(settingsObj)

internal fun launcherSettingsToJson(settings: LauncherSettings): JSONObject =
    LauncherSettingsCodec.encode(settings)
