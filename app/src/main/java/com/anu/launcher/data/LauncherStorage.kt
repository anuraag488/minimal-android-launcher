package com.anu.launcher.data

import android.appwidget.AppWidgetManager
import android.content.Context
import com.anu.launcher.model.AppUsageStats
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.CalendarWidgetConfig
import com.anu.launcher.model.DrawerAzPadPosition
import com.anu.launcher.model.DrawerHiddenItemKeys
import com.anu.launcher.model.DrawerPinnedItemKeys
import com.anu.launcher.model.DrawerAzRailPosition
import com.anu.launcher.model.DrawerLayoutConfig
import com.anu.launcher.model.DrawerScrollMode
import com.anu.launcher.model.DrawerScrollTopPosition
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.DrawerSearchBarPosition
import com.anu.launcher.model.DrawerSectionOption
import com.anu.launcher.model.FolderGridConfig
import com.anu.launcher.model.FolderSortMode
import com.anu.launcher.model.FolderWidget
import com.anu.launcher.model.GridRect
import com.anu.launcher.model.HideFolderAppsMode
import com.anu.launcher.model.HomeGestureAction
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HomePage
import com.anu.launcher.model.IconAppearanceConfig
import com.anu.launcher.model.IconShapeOption
import com.anu.launcher.model.LayoutSpacingConfig
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.NotificationCardContainerConfig
import com.anu.launcher.model.NotificationCardContainerSource
import com.anu.launcher.model.NotificationCardContainerStyle
import com.anu.launcher.model.NotificationCardItemContainer
import com.anu.launcher.model.NotificationCardSearchPosition
import com.anu.launcher.model.NotificationCategoryFilter
import com.anu.launcher.model.NotificationFlagFilter
import com.anu.launcher.model.NotificationRule
import com.anu.launcher.model.NotificationRuleDefaults
import com.anu.launcher.model.NotificationTextMatchMode
import com.anu.launcher.model.NotificationSwipeAction
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.RecentSearchConfig
import com.anu.launcher.model.RecentSearchStyleOption
import com.anu.launcher.model.RecentSearchItem
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.ThemeAccentOption
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.ThemeModeOption
import com.anu.launcher.model.WallpaperColorSource
import com.anu.launcher.model.WallpaperThemeVariant
import com.anu.launcher.model.WeatherConfig
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class LauncherStorage(context: Context) {

    private val appContext = context.applicationContext
    private val stateFile = File(appContext.filesDir, "launcher_state.json")

    init {
        LauncherLogger.init(appContext)
    }
    private val backupFile = File(appContext.filesDir, "launcher_state.json.bak")
    private val tempFile = File(appContext.filesDir, "launcher_state.json.tmp")
    private val ioLock = Any()

    fun lastModifiedMillis(): Long = synchronized(ioLock) {
        if (stateFile.exists()) stateFile.lastModified() else 0L
    }

    fun load(): LauncherState = synchronized(ioLock) {
        if (stateFile.exists()) {
            val primary = runCatching {
                parseJson(stateFile.readText(Charsets.UTF_8)).getOrThrow()
            }.onFailure { err ->
                LauncherLogger.e(TAG, "Failed to load primary launcher_state.json; trying backup", err)
            }.getOrNull()
            if (primary != null) return@synchronized primary
        }
        if (backupFile.exists()) {
            val fallback = runCatching {
                parseJson(backupFile.readText(Charsets.UTF_8)).getOrThrow()
            }.onFailure { err ->
                LauncherLogger.e(TAG, "Failed to load backup launcher_state.json.bak; falling back to default state", err)
            }.getOrNull()
            if (fallback != null) return@synchronized fallback
        }
        LauncherState()
    }

    fun save(state: LauncherState): Long = synchronized(ioLock) {
        runCatching {
            val payload = toJsonObject(state, resolveProvider = null).toString().toByteArray(Charsets.UTF_8)
            FileOutputStream(tempFile).use { fos ->
                fos.write(payload)
                fos.flush()
                runCatching { fos.fd.sync() }
            }
            if (stateFile.exists() && stateFile.length() > 0L) {
                runCatching { stateFile.copyTo(backupFile, overwrite = true) }
            }
            if (!tempFile.renameTo(stateFile)) {
                tempFile.copyTo(stateFile, overwrite = true)
                runCatching { tempFile.delete() }
            }
            stateFile.lastModified()
        }.onFailure { err ->
            LauncherLogger.e(TAG, "Failed to save launcher_state.json", err)
        }.getOrDefault(if (stateFile.exists()) stateFile.lastModified() else 0L)
    }

    fun exportBackupJson(
        state: LauncherState,
        resolveProvider: (Int) -> String?
    ): String {
        val root = toJsonObject(state, resolveProvider = resolveProvider)
        root.put("backupFormat", BACKUP_FORMAT)
        root.put("backupVersion", BACKUP_VERSION)
        root.put("exportedAtMillis", System.currentTimeMillis())
        return root.toString(2)
    }

    fun parseBackupJson(rawJson: String): Result<LauncherState> = parseJson(rawJson, requireLauncherKeys = true)

    private fun parseJson(
        rawJson: String,
        requireLauncherKeys: Boolean = false
    ): Result<LauncherState> = runCatching {
        val root = JSONObject(rawJson)
        if (requireLauncherKeys) {
            val hasRecognizedKey = root.has("pages") ||
                root.has("folders") ||
                root.has("settings") ||
                root.optString("backupFormat") == BACKUP_FORMAT
            require(hasRecognizedKey) { "File is not a valid Minimal Launcher backup" }
        }

        val settingsObj = root.optJSONObject("settings")
        val legacyShowMostUsed = settingsObj?.optBoolean("showMostUsedAppsInDrawer", true) ?: true
        val legacyShowRecentSearches = settingsObj?.optBoolean("showRecentSearchesInDrawer", true) ?: true
        val parsedHiddenDrawerSections = if (settingsObj != null && settingsObj.has("hiddenDrawerSections")) {
            buildSet {
                val arr = settingsObj.optJSONArray("hiddenDrawerSections")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        DrawerSectionOption.fromStorageKeyOrNull(arr.optString(i))?.let { add(it) }
                    }
                }
            }
        } else {
            buildSet {
                if (!legacyShowMostUsed) add(DrawerSectionOption.MOST_USED)
                if (!legacyShowRecentSearches) add(DrawerSectionOption.RECENT_SEARCHES)
            }
        }
        val settings = LauncherSettings(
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
            widgetPaddingDp = run {
                val legacyRemove = settingsObj?.optBoolean("removeWidgetPadding", false) ?: false
                val fallback = if (legacyRemove) 0 else LayoutSpacingConfig.DEFAULT_WIDGET_PADDING_DP
                val raw = if (settingsObj != null && settingsObj.has("widgetPaddingDp")) {
                    settingsObj.optInt("widgetPaddingDp", fallback)
                } else {
                    fallback
                }
                raw.coerceIn(
                    LayoutSpacingConfig.MIN_WIDGET_PADDING_DP,
                    LayoutSpacingConfig.MAX_WIDGET_PADDING_DP
                )
            },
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
            showNotificationsInNotificationCard = settingsObj?.optBoolean("showNotificationsInNotificationCard", true) ?: true,
            showWeatherCalendarCard = settingsObj?.optBoolean("showWeatherCalendarCard", true) ?: true,
            pinWeatherCalendarInNotificationCard = settingsObj?.optBoolean("pinWeatherCalendarInNotificationCard", false) ?: false,
            showNotificationBadges = settingsObj?.optBoolean("showNotificationBadges", true) ?: true,
            openNotificationDialogOnAppTap = settingsObj?.optBoolean("openNotificationDialogOnAppTap", false) ?: false,
            hideOngoingNotifications = settingsObj?.optBoolean("hideOngoingNotifications", false) ?: false,
            notificationDynamicHeight = settingsObj?.optBoolean("notificationDynamicHeight", false) ?: false,
            notificationPushContentBelow = settingsObj?.optBoolean("notificationPushContentBelow", false) ?: false,
            notificationMaxHeightDp = (
                settingsObj?.optInt("notificationMaxHeightDp", NotificationWidgetConfig.DEFAULT_MAX_HEIGHT_DP)
                    ?: NotificationWidgetConfig.DEFAULT_MAX_HEIGHT_DP
                ).coerceIn(NotificationWidgetConfig.MIN_MAX_HEIGHT_DP, NotificationWidgetConfig.MAX_MAX_HEIGHT_DP),
            notificationSwipeLeftAction = NotificationSwipeAction.fromStorageKey(
                settingsObj?.optString("notificationSwipeLeftAction"),
                if (settingsObj?.optBoolean("notificationSwipeToCancel", true) != false) {
                    NotificationSwipeAction.DISMISS
                } else {
                    NotificationSwipeAction.OFF
                }
            ),
            notificationSwipeRightAction = NotificationSwipeAction.fromStorageKey(
                settingsObj?.optString("notificationSwipeRightAction"),
                if (settingsObj?.optBoolean("notificationSwipeToCancel", true) != false) {
                    NotificationSwipeAction.DISMISS
                } else {
                    NotificationSwipeAction.OFF
                }
            ),
            notificationSnoozeMinutes = (
                settingsObj?.optInt("notificationSnoozeMinutes", NotificationWidgetConfig.DEFAULT_SNOOZE_MINUTES)
                    ?: NotificationWidgetConfig.DEFAULT_SNOOZE_MINUTES
                ).coerceIn(NotificationWidgetConfig.MIN_SNOOZE_MINUTES, NotificationWidgetConfig.MAX_SNOOZE_MINUTES),
            showNotificationCloseButton = settingsObj?.optBoolean("showNotificationCloseButton", true) ?: true,
            notificationCloseButtonOnLeft = settingsObj?.optBoolean("notificationCloseButtonOnLeft", false) ?: false,
            notificationCornerRadiusDp = (
                settingsObj?.optInt("notificationCornerRadiusDp", NotificationWidgetConfig.DEFAULT_CORNER_RADIUS_DP)
                    ?: NotificationWidgetConfig.DEFAULT_CORNER_RADIUS_DP
                ).coerceIn(NotificationWidgetConfig.MIN_CORNER_RADIUS_DP, NotificationWidgetConfig.MAX_CORNER_RADIUS_DP),
            notificationTextScalePercent = (
                settingsObj?.optInt("notificationTextScalePercent", NotificationWidgetConfig.DEFAULT_TEXT_SCALE_PERCENT)
                    ?: NotificationWidgetConfig.DEFAULT_TEXT_SCALE_PERCENT
                ).coerceIn(NotificationWidgetConfig.MIN_TEXT_SCALE_PERCENT, NotificationWidgetConfig.MAX_TEXT_SCALE_PERCENT),
            notificationItemSpacingDp = (
                settingsObj?.optInt("notificationItemSpacingDp", NotificationWidgetConfig.DEFAULT_ITEM_SPACING_DP)
                    ?: NotificationWidgetConfig.DEFAULT_ITEM_SPACING_DP
                ).coerceIn(NotificationWidgetConfig.MIN_ITEM_SPACING_DP, NotificationWidgetConfig.MAX_ITEM_SPACING_DP),
            notificationCardPaddingDp = (
                settingsObj?.optInt("notificationCardPaddingDp", NotificationWidgetConfig.DEFAULT_CARD_PADDING_DP)
                    ?: NotificationWidgetConfig.DEFAULT_CARD_PADDING_DP
                ).coerceIn(NotificationWidgetConfig.MIN_CARD_PADDING_DP, NotificationWidgetConfig.MAX_CARD_PADDING_DP),
            showNotificationCardHeader = settingsObj?.optBoolean("showNotificationCardHeader", true) ?: true,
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
            notificationCardSearchPosition = NotificationCardSearchPosition.fromStorageKey(
                settingsObj?.optString("notificationCardSearchPosition")
            ),
            showMostUsedAppsInDrawer = DrawerSectionOption.MOST_USED !in parsedHiddenDrawerSections,
            showMostUsedFolderInDrawer = settingsObj?.optBoolean("showMostUsedFolderInDrawer", true) ?: true,
            showNotificationsFolderInDrawer = settingsObj?.optBoolean("showNotificationsFolderInDrawer", true) ?: true,
            notificationsFolderSortMode = if (settingsObj != null && settingsObj.has("notificationsFolderSortMode") && !settingsObj.isNull("notificationsFolderSortMode")) {
                FolderSortMode.fromStorageKeyOrNull(settingsObj.optString("notificationsFolderSortMode"))
                    ?.takeIf { it == FolderSortMode.NAME || it == FolderSortMode.USAGE }
            } else {
                null
            },
            notificationsFolderGridColumns = if (settingsObj != null && settingsObj.has("notificationsFolderGridColumns") && !settingsObj.isNull("notificationsFolderGridColumns")) {
                FolderGridConfig.sanitizeColumns(
                    settingsObj.optInt("notificationsFolderGridColumns", FolderGridConfig.DEFAULT_COLUMNS)
                )
            } else {
                null
            },
            notificationsFolderGridRows = if (settingsObj != null && settingsObj.has("notificationsFolderGridRows") && !settingsObj.isNull("notificationsFolderGridRows")) {
                FolderGridConfig.sanitizeRows(
                    settingsObj.optInt("notificationsFolderGridRows", FolderGridConfig.DEFAULT_ROWS)
                )
            } else {
                null
            },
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
            mostUsedFolderSortMode = if (settingsObj != null && settingsObj.has("mostUsedFolderSortMode") && !settingsObj.isNull("mostUsedFolderSortMode")) {
                FolderSortMode.fromStorageKeyOrNull(settingsObj.optString("mostUsedFolderSortMode"))
                    ?.takeIf { it == FolderSortMode.NAME || it == FolderSortMode.USAGE }
            } else {
                null
            },
            mostUsedFolderGridColumns = if (settingsObj != null && settingsObj.has("mostUsedFolderGridColumns") && !settingsObj.isNull("mostUsedFolderGridColumns")) {
                FolderGridConfig.sanitizeColumns(
                    settingsObj.optInt("mostUsedFolderGridColumns", FolderGridConfig.DEFAULT_COLUMNS)
                )
            } else {
                null
            },
            mostUsedFolderGridRows = if (settingsObj != null && settingsObj.has("mostUsedFolderGridRows") && !settingsObj.isNull("mostUsedFolderGridRows")) {
                FolderGridConfig.sanitizeRows(
                    settingsObj.optInt("mostUsedFolderGridRows", FolderGridConfig.DEFAULT_ROWS)
                )
            } else {
                null
            },
            mostUsedIncludeApps = settingsObj?.optBoolean("mostUsedIncludeApps", true) ?: true,
            mostUsedIncludeShortcuts = settingsObj?.optBoolean("mostUsedIncludeShortcuts", true) ?: true,
            mostUsedIncludeContacts = settingsObj?.optBoolean("mostUsedIncludeContacts", true) ?: true,
            mostUsedFolderLimit = (
                settingsObj?.optInt("mostUsedFolderLimit", SmartFolders.SMART_FOLDER_APP_LIMIT)
                    ?: SmartFolders.SMART_FOLDER_APP_LIMIT
                ).coerceIn(SmartFolders.MIN_FOLDER_LIMIT, SmartFolders.MAX_FOLDER_LIMIT),
            showRecentSearchesInDrawer = DrawerSectionOption.RECENT_SEARCHES !in parsedHiddenDrawerSections,
            recentSearchIncludeApps = settingsObj?.optBoolean("recentSearchIncludeApps", true) ?: true,
            recentSearchIncludeShortcuts = settingsObj?.optBoolean("recentSearchIncludeShortcuts", true) ?: true,
            recentSearchIncludeContacts = settingsObj?.optBoolean("recentSearchIncludeContacts", true) ?: true,
            recentSearchIncludeFolders = settingsObj?.optBoolean("recentSearchIncludeFolders", true) ?: true,
            recentSearchLimit = (
                settingsObj?.optInt("recentSearchLimit", RecentSearchConfig.DEFAULT_LIMIT)
                    ?: RecentSearchConfig.DEFAULT_LIMIT
                ).coerceIn(RecentSearchConfig.MIN_LIMIT, RecentSearchConfig.MAX_LIMIT),
            recentSearchStyle = RecentSearchStyleOption.fromStorageKey(settingsObj?.optString("recentSearchStyle")),
            recentSearchCornerRadiusDp = (
                settingsObj?.optInt("recentSearchCornerRadiusDp", RecentSearchConfig.DEFAULT_CORNER_RADIUS_DP)
                    ?: RecentSearchConfig.DEFAULT_CORNER_RADIUS_DP
                ).coerceIn(RecentSearchConfig.MIN_CORNER_RADIUS_DP, RecentSearchConfig.MAX_CORNER_RADIUS_DP),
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
            removeWidgetPadding = settingsObj?.optBoolean("removeWidgetPadding", false) ?: false,
            transparentStatusBar = settingsObj?.optBoolean("transparentStatusBar", true) ?: true,
            transparentNavigationBar = settingsObj?.optBoolean("transparentNavigationBar", true) ?: true,
            themeMode = ThemeModeOption.fromStorageKey(settingsObj?.optString("themeMode")),
            wallpaperThemeVariant = WallpaperThemeVariant.fromStorageKey(settingsObj?.optString("wallpaperThemeVariant")),
            wallpaperColorSource = WallpaperColorSource.fromStorageKey(settingsObj?.optString("wallpaperColorSource")),
            themeAccent = ThemeAccentOption.fromStorageKey(settingsObj?.optString("themeAccent")),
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
            showWidgetBorders = settingsObj?.optBoolean("showWidgetBorders", true) ?: true,
            showWeatherInNotificationCard = settingsObj?.optBoolean("showWeatherInNotificationCard", true) ?: true,
            weatherApiKey = settingsObj?.optString("weatherApiKey", "") ?: "",
            weatherUseFahrenheit = settingsObj?.optBoolean("weatherUseFahrenheit", false) ?: false,
            weatherManualLocation = settingsObj?.optString("weatherManualLocation", "") ?: "",
            weatherUpdateIntervalMinutes = (
                settingsObj?.optInt("weatherUpdateIntervalMinutes", WeatherConfig.DEFAULT_UPDATE_INTERVAL_MINUTES)
                    ?: WeatherConfig.DEFAULT_UPDATE_INTERVAL_MINUTES
                ).coerceIn(WeatherConfig.MIN_UPDATE_INTERVAL_MINUTES, WeatherConfig.MAX_UPDATE_INTERVAL_MINUTES),
            weatherShowFeelsLike = settingsObj?.optBoolean("weatherShowFeelsLike", true) ?: true,
            weatherShowHighLow = settingsObj?.optBoolean("weatherShowHighLow", true) ?: true,
            weatherShowHumidity = settingsObj?.optBoolean("weatherShowHumidity", true) ?: true,
            weatherShowPrecipitation = settingsObj?.optBoolean("weatherShowPrecipitation", true) ?: true,
            weatherShowWind = settingsObj?.optBoolean("weatherShowWind", false) ?: false,
            weatherShowSunrise = settingsObj?.optBoolean("weatherShowSunrise", false) ?: false,
            weatherShowSunset = settingsObj?.optBoolean("weatherShowSunset", false) ?: false,
            showCalendarInNotificationCard = settingsObj?.optBoolean("showCalendarInNotificationCard", true) ?: true,
            calendarEventCount = (
                settingsObj?.optInt("calendarEventCount", CalendarWidgetConfig.DEFAULT_EVENT_COUNT)
                    ?: CalendarWidgetConfig.DEFAULT_EVENT_COUNT
                ).coerceIn(CalendarWidgetConfig.MIN_EVENT_COUNT, CalendarWidgetConfig.MAX_EVENT_COUNT),
            doubleTapHomeAction = HomeGestureAction.fromStorageKey(
                settingsObj?.optString("doubleTapHomeAction"),
                HomeGestureAction.LOCK_SCREEN
            ),
            swipeUpHomeAction = HomeGestureAction.fromStorageKey(
                settingsObj?.optString("swipeUpHomeAction"),
                HomeGestureAction.OPEN_DRAWER
            ),
            swipeDownHomeAction = HomeGestureAction.fromStorageKey(
                settingsObj?.optString("swipeDownHomeAction"),
                HomeGestureAction.OPEN_SEARCH
            ),
            drawerSwipeDownToClose = settingsObj?.optBoolean("drawerSwipeDownToClose", true) ?: true
        )

        val shortcutsMap = linkedMapOf<String, PinnedShortcut>()
        val shortcutsArray = root.optJSONArray("pinnedShortcuts") ?: JSONArray()
        for (i in 0 until shortcutsArray.length()) {
            val obj = shortcutsArray.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            if (id.isBlank()) continue
            val label = obj.optString("label").ifBlank { "Shortcut" }
            val packageName = obj.optString("packageName")
            val shortcutId = obj.optString("shortcutId").takeIf { it.isNotBlank() }
            val intentUri = obj.optString("intentUri").takeIf { it.isNotBlank() }
            val iconBase64 = obj.optString("iconBase64").takeIf { it.isNotBlank() }
            if (shortcutId != null || intentUri != null) {
                shortcutsMap[id] = PinnedShortcut(
                    id = id,
                    label = label,
                    packageName = packageName,
                    shortcutId = shortcutId,
                    intentUri = intentUri,
                    iconBase64 = iconBase64
                )
            }
        }

        val contactsMap = linkedMapOf<String, CachedContact>()
        val contactsArr = root.optJSONArray("cachedContacts") ?: JSONArray()
        for (i in 0 until contactsArr.length()) {
            val cObj = contactsArr.optJSONObject(i) ?: continue
            val lookupKey = cObj.optString("lookupKey")
            val contactId = cObj.optLong("contactId", -1L)
            val displayName = cObj.optString("displayName")
            if (lookupKey.isBlank() || displayName.isBlank() || contactId <= 0L) continue
            contactsMap[lookupKey] = CachedContact(
                lookupKey = lookupKey,
                contactId = contactId,
                displayName = displayName,
                primaryPhone = cObj.optString("primaryPhone").takeIf { it.isNotBlank() },
                photoUri = cObj.optString("photoUri").takeIf { it.isNotBlank() }
            )
        }

        val foldersMap = linkedMapOf<String, LauncherFolder>()
        val rawChildFolderIds = linkedMapOf<String, List<String>>()
        val foldersArray = root.optJSONArray("folders") ?: JSONArray()
        for (i in 0 until foldersArray.length()) {
            val obj = foldersArray.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            val name = obj.optString("name")
            if (id.isBlank()) continue
            val appKeys = buildList {
                val arr = obj.optJSONArray("appKeys") ?: JSONArray()
                for (j in 0 until arr.length()) {
                    val key = arr.optString(j)
                    if (key.isNotBlank()) add(key)
                }
            }
            val folderWidgets = buildList {
                val wArr = obj.optJSONArray("widgets") ?: JSONArray()
                for (j in 0 until wArr.length()) {
                    val wObj = wArr.optJSONObject(j) ?: continue
                    val wId = wObj.optString("id").ifBlank { UUID.randomUUID().toString() }
                    val appWidgetId = wObj.optInt("appWidgetId", AppWidgetManager.INVALID_APPWIDGET_ID)
                    val heightDp = wObj.optInt("heightDp", 160).coerceIn(90, 480)
                    val providerComponent = wObj.optString("providerComponent").takeIf { it.isNotBlank() }
                    val removePadding = if (wObj.has("removePadding") && !wObj.isNull("removePadding")) {
                        wObj.optBoolean("removePadding")
                    } else {
                        null
                    }
                    if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID || providerComponent != null) {
                        add(
                            FolderWidget(
                                id = wId,
                                appWidgetId = appWidgetId,
                                heightDp = heightDp,
                                providerComponent = providerComponent,
                                removePadding = removePadding
                            )
                        )
                    }
                }
            }
            val folderShortcutIds = buildList {
                val sArr = obj.optJSONArray("shortcutIds") ?: JSONArray()
                for (j in 0 until sArr.length()) {
                    val sId = sArr.optString(j)
                    if (sId in shortcutsMap) add(sId)
                }
            }
            val folderContactKeys = buildList {
                val cArr = obj.optJSONArray("contactLookupKeys") ?: JSONArray()
                for (j in 0 until cArr.length()) {
                    val lk = cArr.optString(j)
                    if (lk in contactsMap) add(lk)
                }
            }
            val childIds = buildList {
                val chArr = obj.optJSONArray("childFolderIds") ?: JSONArray()
                for (j in 0 until chArr.length()) {
                    val cid = chArr.optString(j)
                    if (cid.isNotBlank() && cid != id) add(cid)
                }
            }.distinct()
            if (childIds.isNotEmpty()) {
                rawChildFolderIds[id] = childIds
            }
            val folderSortMode = if (obj.has("sortMode") && !obj.isNull("sortMode")) {
                FolderSortMode.fromStorageKeyOrNull(obj.optString("sortMode"))
            } else {
                null
            }
            val folderGridCols = if (obj.has("gridColumns") && !obj.isNull("gridColumns")) {
                FolderGridConfig.sanitizeColumns(obj.optInt("gridColumns", FolderGridConfig.DEFAULT_COLUMNS))
            } else {
                null
            }
            val folderGridRows = if (obj.has("gridRows") && !obj.isNull("gridRows")) {
                FolderGridConfig.sanitizeRows(obj.optInt("gridRows", FolderGridConfig.DEFAULT_ROWS))
            } else {
                null
            }
            val folderShowSections = if (obj.has("showSections") && !obj.isNull("showSections")) {
                obj.optBoolean("showSections")
            } else {
                null
            }
            val customOrder = buildList {
                val ordArr = obj.optJSONArray("customItemOrder") ?: JSONArray()
                for (j in 0 until ordArr.length()) {
                    val token = ordArr.optString(j)
                    if (token.isNotBlank()) add(token)
                }
            }.distinct()
            foldersMap[id] = LauncherFolder(
                id = id,
                name = name.ifBlank { "Folder" },
                appKeys = appKeys,
                widgets = folderWidgets,
                shortcutIds = folderShortcutIds,
                contactLookupKeys = folderContactKeys,
                childFolderIds = emptyList(),
                sortMode = folderSortMode,
                gridColumns = folderGridCols,
                gridRows = folderGridRows,
                showSections = folderShowSections,
                customItemOrder = customOrder
            )
        }
        // Second pass: attach valid, acyclic nested childFolderIds
        if (rawChildFolderIds.isNotEmpty()) {
            fun wouldCreateCycle(parentId: String, childId: String): Boolean {
                if (parentId == childId) return true
                val visited = HashSet<String>()
                val queue = ArrayDeque<String>()
                queue.add(childId)
                visited.add(childId)
                while (queue.isNotEmpty()) {
                    val cur = queue.removeFirst()
                    val curChildren = foldersMap[cur]?.childFolderIds.orEmpty()
                    for (next in curChildren) {
                        if (next == parentId) return true
                        if (visited.add(next)) queue.addLast(next)
                    }
                }
                return false
            }
            rawChildFolderIds.forEach { (parentId, candidateChildren) ->
                val parent = foldersMap[parentId] ?: return@forEach
                val validChildren = mutableListOf<String>()
                for (cid in candidateChildren) {
                    if (cid in foldersMap && !SmartFolders.isSmartFolder(cid) && !wouldCreateCycle(parentId, cid)) {
                        validChildren.add(cid)
                        foldersMap[parentId] = parent.copy(childFolderIds = validChildren.toList())
                    }
                }
            }
        }

        val drawerFolderIds = buildList {
            val arr = root.optJSONArray("drawerFolderIds") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val id = arr.optString(i)
                if (id in foldersMap) add(id)
            }
        }.distinct()

        val drawerShortcutIds = buildList {
            val arr = root.optJSONArray("drawerShortcutIds") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val id = arr.optString(i)
                if (id in shortcutsMap) add(id)
            }
        }.distinct()

        val drawerContactLookupKeys = buildList {
            val arr = root.optJSONArray("drawerContactLookupKeys") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val lk = arr.optString(i)
                if (lk in contactsMap) add(lk)
            }
        }.distinct()

        val pinnedDrawerAppKeys = buildList {
            val arr = root.optJSONArray("pinnedDrawerAppKeys") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val key = arr.optString(i)
                if (key.isNotBlank()) add(key)
            }
        }.distinct()

        val pinnedDrawerShortcutIds = buildList {
            val arr = root.optJSONArray("pinnedDrawerShortcutIds") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val sid = arr.optString(i)
                if (sid in shortcutsMap) add(sid)
            }
        }.distinct()

        val pinnedAppSet = pinnedDrawerAppKeys.toSet()
        val pinnedScSet = pinnedDrawerShortcutIds.toSet()
        val pinnedDrawerItemOrder = buildList {
            val arr = root.optJSONArray("pinnedDrawerItemOrder") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val token = arr.optString(i)
                val ak = DrawerPinnedItemKeys.appKeyFrom(token)
                val sid = DrawerPinnedItemKeys.shortcutIdFrom(token)
                if ((ak != null && ak in pinnedAppSet) || (sid != null && sid in pinnedScSet)) {
                    add(token)
                }
            }
        }.distinct()

        val drawerFolderSet = drawerFolderIds.toSet()
        val drawerShortcutSet = drawerShortcutIds.toSet()
        val drawerContactSet = drawerContactLookupKeys.toSet()
        val hiddenDrawerItemKeys = buildSet {
            val arr = root.optJSONArray("hiddenDrawerItemKeys") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val token = arr.optString(i)
                if (token.isBlank()) continue
                val fid = DrawerHiddenItemKeys.folderIdFrom(token)
                val sid = DrawerHiddenItemKeys.shortcutIdFrom(token)
                val lk = DrawerHiddenItemKeys.contactLookupKeyFrom(token)
                val keep = when {
                    fid != null -> fid in drawerFolderSet
                    sid != null -> sid in drawerShortcutSet
                    lk != null -> lk in drawerContactSet
                    else -> true
                }
                if (keep) add(token)
            }
        }

        val pagesArray = root.optJSONArray("pages")
        val pages = if (pagesArray != null && pagesArray.length() > 0) {
            buildList {
                for (p in 0 until pagesArray.length()) {
                    val pageObj = pagesArray.optJSONObject(p) ?: continue
                    val pageId = pageObj.optString("id").ifBlank { UUID.randomUUID().toString() }
                    val verticalScrollEnabled = pageObj.optBoolean("verticalScrollEnabled", false)
                    val itemsArr = pageObj.optJSONArray("items") ?: JSONArray()
                    add(
                        HomePage(
                            id = pageId,
                            items = parseHomeItems(itemsArr, foldersMap, shortcutsMap, contactsMap, settings, verticalScrollEnabled),
                            verticalScrollEnabled = verticalScrollEnabled
                        )
                    )
                }
            }
        } else {
            emptyList()
        }.ifEmpty {
            listOf(HomePage(id = "page_default"))
        }

        val usageStats = linkedMapOf<String, AppUsageStats>()
        val nowMillis = System.currentTimeMillis()
        val statsObj = root.optJSONObject("appUsageStats")
        if (statsObj != null) {
            val keys = statsObj.keys()
            while (keys.hasNext()) {
                val appKey = keys.next()
                val entry = statsObj.optJSONObject(appKey) ?: continue
                val score = entry.optDouble("score", 0.0)
                val lastLaunch = entry.optLong("lastLaunchMillis", nowMillis).coerceAtLeast(0L)
                val total = entry.optInt("totalLaunches", 1).coerceAtLeast(1)
                if (appKey.isNotBlank() && score.isFinite() && score > 0.0) {
                    usageStats[appKey] = AppUsageStats(
                        score = score,
                        lastLaunchMillis = lastLaunch,
                        totalLaunches = total
                    )
                }
            }
        }

        val recentSearchItems = buildList {
            val rArr = root.optJSONArray("recentSearchItems") ?: JSONArray()
            val seen = HashSet<String>()
            for (i in 0 until rArr.length()) {
                val rObj = rArr.optJSONObject(i) ?: continue
                val type = rObj.optString("type")
                val ref = rObj.optString("ref")
                if (ref.isBlank()) continue
                val parsed: RecentSearchItem? = when (type) {
                    "app" -> RecentSearchItem.App(ref)
                    "shortcut" -> if (ref in shortcutsMap) RecentSearchItem.Shortcut(ref) else null
                    "folder" -> if (ref in foldersMap || SmartFolders.isSmartFolder(ref)) RecentSearchItem.Folder(ref) else null
                    "contact" -> if (ref in contactsMap) RecentSearchItem.Contact(ref) else null
                    else -> null
                }
                if (parsed != null && seen.add(parsed.id) && size < RecentSearchConfig.STORAGE_MAX_ITEMS) {
                    add(parsed)
                }
            }
        }

        val notificationRules = buildList {
            val rulesArr = root.optJSONArray("notificationRules") ?: JSONArray()
            for (i in 0 until rulesArr.length()) {
                val obj = rulesArr.optJSONObject(i) ?: continue
                val id = obj.optString("id").ifBlank { UUID.randomUUID().toString() }
                val name = obj.optString("name").ifBlank { "Rule" }
                val legacyPkg = obj.optString("packageName").takeIf { it.isNotBlank() }
                val legacyLabel = obj.optString("appLabel").takeIf { it.isNotBlank() }
                val parsedPkgs = buildList {
                    val arr = obj.optJSONArray("packageNames")
                    if (arr != null) {
                        for (j in 0 until arr.length()) {
                            val p = arr.optString(j)
                            if (p.isNotBlank()) add(p)
                        }
                    }
                    if (isEmpty() && legacyPkg != null) {
                        add(legacyPkg)
                    }
                }.distinct()
                val parsedLabels = buildList {
                    val arr = obj.optJSONArray("appLabels")
                    if (arr != null) {
                        for (j in 0 until arr.length()) {
                            val lbl = arr.optString(j)
                            if (lbl.isNotBlank()) add(lbl)
                        }
                    }
                    if (isEmpty() && legacyLabel != null) {
                        add(legacyLabel)
                    }
                }
                add(
                    NotificationRule(
                        id = id,
                        name = name,
                        enabled = obj.optBoolean("enabled", true),
                        packageName = parsedPkgs.firstOrNull(),
                        appLabel = parsedLabels.firstOrNull(),
                        packageNames = parsedPkgs,
                        appLabels = parsedLabels,
                        titleMatchMode = NotificationTextMatchMode.fromStorageKey(obj.optString("titleMatchMode")),
                        titlePattern = obj.optString("titlePattern", ""),
                        textMatchMode = NotificationTextMatchMode.fromStorageKey(obj.optString("textMatchMode")),
                        textPattern = obj.optString("textPattern", ""),
                        flagFilter = NotificationFlagFilter.fromStorageKey(obj.optString("flagFilter")),
                        categoryFilter = NotificationCategoryFilter.fromStorageKey(obj.optString("categoryFilter")),
                        timeWindowEnabled = obj.optBoolean("timeWindowEnabled", false),
                        startMinuteOfDay = obj.optInt("startMinuteOfDay", 9 * 60).coerceIn(0, 1439),
                        endMinuteOfDay = obj.optInt("endMinuteOfDay", 18 * 60).coerceIn(0, 1439),
                        actionIncludeInCard = obj.optBoolean("actionIncludeInCard", false),
                        actionPinToTop = obj.optBoolean("actionPinToTop", false),
                        actionHighlight = obj.optBoolean("actionHighlight", false),
                        highlightColorArgb = obj.optInt("highlightColorArgb", NotificationRuleDefaults.DEFAULT_HIGHLIGHT_COLOR_ARGB),
                        actionAutoCopyOtp = obj.optBoolean("actionAutoCopyOtp", false),
                        actionAutoTap = obj.optBoolean("actionAutoTap", false),
                        autoTapActionQuery = obj.optString("autoTapActionQuery", ""),
                        actionSnooze = obj.optBoolean("actionSnooze", false),
                        snoozeDurationMinutes = obj.optInt(
                            "snoozeDurationMinutes",
                            NotificationRuleDefaults.DEFAULT_SNOOZE_MINUTES
                        ).coerceIn(NotificationRuleDefaults.MIN_SNOOZE_MINUTES, NotificationRuleDefaults.MAX_SNOOZE_MINUTES),
                        actionAutoDismiss = obj.optBoolean("actionAutoDismiss", false),
                        actionSkipHistory = obj.optBoolean("actionSkipHistory", false)
                    )
                )
            }
        }

        val notificationCardContainers = buildList {
            val cArr = root.optJSONArray("notificationCardContainers") ?: JSONArray()
            for (i in 0 until cArr.length()) {
                val obj = cArr.optJSONObject(i) ?: continue
                val id = obj.optString("id").ifBlank { UUID.randomUUID().toString() }
                val title = obj.optString("title").ifBlank { "Quick Items" }
                val sourcesArr = obj.optJSONArray("sources")
                val parsedSources = buildList {
                    if (sourcesArr != null) {
                        for (j in 0 until sourcesArr.length()) {
                            NotificationCardContainerSource.fromStorageKeyOrNull(sourcesArr.optString(j))?.let { add(it) }
                        }
                    }
                }.distinct().ifEmpty { listOf(NotificationCardContainerSource.PINNED) }
                add(
                    NotificationCardItemContainer(
                        id = id,
                        title = title,
                        enabled = obj.optBoolean("enabled", true),
                        sources = parsedSources,
                        style = NotificationCardContainerStyle.fromStorageKey(obj.optString("style")),
                        columns = obj.optInt("columns", NotificationCardContainerConfig.DEFAULT_COLUMNS)
                            .coerceIn(NotificationCardContainerConfig.MIN_COLUMNS, NotificationCardContainerConfig.MAX_COLUMNS),
                        maxItems = obj.optInt("maxItems", NotificationCardContainerConfig.DEFAULT_MAX_ITEMS)
                            .coerceIn(NotificationCardContainerConfig.MIN_MAX_ITEMS, NotificationCardContainerConfig.MAX_MAX_ITEMS),
                        showHeader = obj.optBoolean("showHeader", true),
                        manualItemTokens = buildList {
                            val tokArr = obj.optJSONArray("manualItemTokens")
                            if (tokArr != null) {
                                for (j in 0 until tokArr.length()) {
                                    val tok = tokArr.optString(j)
                                    if (tok.isNotBlank()) add(tok)
                                }
                            }
                        }.distinct()
                    )
                )
            }
        }

        val rememberedAppLabels = linkedMapOf<String, String>()
        val remObj = root.optJSONObject("rememberedAppLabels")
        if (remObj != null) {
            val keys = remObj.keys()
            while (keys.hasNext()) {
                val appKey = keys.next()
                val label = remObj.optString(appKey).trim()
                if (appKey.isNotBlank() && label.isNotEmpty()) {
                    rememberedAppLabels[appKey] = label
                }
            }
        }

        LauncherState(
            folders = foldersMap,
            drawerFolderIds = drawerFolderIds,
            drawerShortcutIds = drawerShortcutIds,
            drawerContactLookupKeys = drawerContactLookupKeys,
            pinnedDrawerAppKeys = pinnedDrawerAppKeys,
            pinnedDrawerShortcutIds = pinnedDrawerShortcutIds,
            pinnedDrawerItemOrder = pinnedDrawerItemOrder,
            hiddenDrawerItemKeys = hiddenDrawerItemKeys,
            pages = pages,
            primaryPageIndex = root.optInt("primaryPageIndex", 0).coerceIn(0, (pages.size - 1).coerceAtLeast(0)),
            settings = settings,
            appUsageStats = usageStats,
            pinnedShortcuts = shortcutsMap,
            cachedContacts = contactsMap,
            rememberedAppLabels = rememberedAppLabels,
            recentSearchItems = recentSearchItems,
            notificationRules = notificationRules,
            notificationCardContainers = notificationCardContainers
        )
    }

    private fun parseHomeItems(
        arr: JSONArray,
        foldersMap: Map<String, LauncherFolder>,
        shortcutsMap: MutableMap<String, PinnedShortcut>,
        contactsMap: Map<String, CachedContact>,
        settings: LauncherSettings,
        verticalScrollEnabled: Boolean = false
    ): List<HomeItem> {
        val subCols = settings.subColumns
        val subRows = if (verticalScrollEnabled) {
            maxOf(settings.subRows, HomeGridConfig.MAX_SCROLLABLE_SUB_ROWS)
        } else {
            settings.subRows
        }
        val iconSpan = HomeGridConfig.SUBGRID_SCALE
        val placed = mutableListOf<HomeItem>()
        val occupied = mutableListOf<GridRect>()

        fun allocateRect(
            requestedCol: Int?,
            requestedRow: Int?,
            colSpan: Int,
            rowSpan: Int
        ): GridRect {
            val cSpan = colSpan.coerceIn(1, subCols)
            val rSpan = rowSpan.coerceIn(1, subRows)
            if (requestedCol != null && requestedRow != null) {
                val c = requestedCol.coerceIn(0, subCols - cSpan)
                val r = requestedRow.coerceIn(0, subRows - rSpan)
                val candidate = GridRect(c, r, cSpan, rSpan)
                if (occupied.none { it.overlaps(candidate) }) {
                    occupied.add(candidate)
                    return candidate
                }
            }
            // Prefer whole-cell aligned free slots first, then any sub-grid free slot
            for (step in listOf(HomeGridConfig.SUBGRID_SCALE, 1)) {
                var r = 0
                while (r <= subRows - rSpan) {
                    var c = 0
                    while (c <= subCols - cSpan) {
                        val candidate = GridRect(c, r, cSpan, rSpan)
                        if (occupied.none { it.overlaps(candidate) }) {
                            occupied.add(candidate)
                            return candidate
                        }
                        c += step
                    }
                    r += step
                }
            }
            val fallback = GridRect(0, 0, cSpan, rSpan)
            occupied.add(fallback)
            return fallback
        }

        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            if (id.isBlank()) continue
            val reqCol = if (obj.has("col")) obj.optInt("col") else null
            val reqRow = if (obj.has("row")) obj.optInt("row") else null

            when (obj.optString("type")) {
                "app" -> {
                    val appKey = obj.optString("appKey")
                    if (appKey.isNotBlank()) {
                        val rect = allocateRect(reqCol, reqRow, iconSpan, iconSpan)
                        placed.add(HomeItem.AppShortcut(id = id, appKey = appKey, col = rect.col, row = rect.row))
                    }
                }
                "folder" -> {
                    val folderId = obj.optString("folderId")
                    if (folderId in foldersMap || SmartFolders.isSmartFolder(folderId)) {
                        val rect = allocateRect(reqCol, reqRow, iconSpan, iconSpan)
                        placed.add(HomeItem.FolderRef(id = id, folderId = folderId, col = rect.col, row = rect.row))
                    }
                }
                "widget" -> {
                    val appWidgetId = obj.optInt("appWidgetId", AppWidgetManager.INVALID_APPWIDGET_ID)
                    val providerComponent = obj.optString("providerComponent").takeIf { it.isNotBlank() }
                    val heightDp = obj.optInt("heightDp", 180).coerceIn(80, 600)
                    val colSpan = obj.optInt("colSpan", subCols).coerceIn(1, subCols)
                    val rowSpan = obj.optInt("rowSpan", 2 * HomeGridConfig.SUBGRID_SCALE).coerceIn(1, subRows)

                    val removePadding = if (obj.has("removePadding") && !obj.isNull("removePadding")) {
                        obj.optBoolean("removePadding")
                    } else {
                        null
                    }
                    if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID || providerComponent != null) {
                        val rect = allocateRect(reqCol, reqRow, colSpan, rowSpan)
                        placed.add(
                            HomeItem.Widget(
                                id = id,
                                appWidgetId = appWidgetId,
                                col = rect.col,
                                row = rect.row,
                                colSpan = rect.colSpan,
                                rowSpan = rect.rowSpan,
                                heightDp = heightDp,
                                providerComponent = providerComponent,
                                removePadding = removePadding
                            )
                        )
                    }
                }
                "notification_card" -> {
                    val colSpan = obj.optInt("colSpan", subCols).coerceIn(3, subCols)
                    val rowSpan = obj.optInt("rowSpan", 2 * HomeGridConfig.SUBGRID_SCALE).coerceIn(2, subRows)
                    val rect = allocateRect(reqCol, reqRow, colSpan, rowSpan)
                    val showNotifOv = if (obj.has("showNotificationsOverride") && !obj.isNull("showNotificationsOverride")) {
                        obj.optBoolean("showNotificationsOverride")
                    } else null
                    val showWcOv = if (obj.has("showWeatherCalendarOverride") && !obj.isNull("showWeatherCalendarOverride")) {
                        obj.optBoolean("showWeatherCalendarOverride")
                    } else null
                    val pinWcOv = if (obj.has("pinWeatherCalendarOverride") && !obj.isNull("pinWeatherCalendarOverride")) {
                        obj.optBoolean("pinWeatherCalendarOverride")
                    } else null
                    val searchPosOv = if (obj.has("searchPositionOverride") && !obj.isNull("searchPositionOverride")) {
                        NotificationCardSearchPosition.fromStorageKey(obj.optString("searchPositionOverride"))
                    } else null
                    val containerIdsOv = if (obj.has("enabledContainerIdsOverride") && !obj.isNull("enabledContainerIdsOverride")) {
                        val arrIds = obj.optJSONArray("enabledContainerIdsOverride")
                        buildList {
                            if (arrIds != null) {
                                for (k in 0 until arrIds.length()) {
                                    val cid = arrIds.optString(k)
                                    if (cid.isNotBlank()) add(cid)
                                }
                            }
                        }.distinct()
                    } else null
                    placed.add(
                        HomeItem.NotificationCard(
                            id = id,
                            col = rect.col,
                            row = rect.row,
                            colSpan = rect.colSpan,
                            rowSpan = rect.rowSpan,
                            showNotificationsOverride = showNotifOv,
                            showWeatherCalendarOverride = showWcOv,
                            pinWeatherCalendarOverride = pinWcOv,
                            searchPositionOverride = searchPosOv,
                            enabledContainerIdsOverride = containerIdsOv
                        )
                    )
                }
                "app_drawer_widget" -> {
                    val colSpan = obj.optInt("colSpan", subCols).coerceIn(3, subCols)
                    val rowSpan = obj.optInt("rowSpan", 3 * HomeGridConfig.SUBGRID_SCALE).coerceIn(2, subRows)
                    val rect = allocateRect(reqCol, reqRow, colSpan, rowSpan)
                    placed.add(
                        HomeItem.AppDrawerWidget(
                            id = id,
                            col = rect.col,
                            row = rect.row,
                            colSpan = rect.colSpan,
                            rowSpan = rect.rowSpan
                        )
                    )
                }
                "lock_shortcut" -> {
                    val lockSc = LauncherBuiltinShortcuts.lockScreenShortcut()
                    shortcutsMap.putIfAbsent(lockSc.id, lockSc)
                    val rect = allocateRect(reqCol, reqRow, iconSpan, iconSpan)
                    placed.add(
                        HomeItem.PinnedShortcutRef(
                            id = id,
                            shortcutId = lockSc.id,
                            col = rect.col,
                            row = rect.row
                        )
                    )
                }
                "shortcut" -> {
                    val shortcutId = obj.optString("shortcutId")
                    if (shortcutId in shortcutsMap) {
                        val rect = allocateRect(reqCol, reqRow, iconSpan, iconSpan)
                        placed.add(
                            HomeItem.PinnedShortcutRef(
                                id = id,
                                shortcutId = shortcutId,
                                col = rect.col,
                                row = rect.row
                            )
                        )
                    }
                }
                "contact" -> {
                    val lookupKey = obj.optString("lookupKey")
                    if (lookupKey in contactsMap) {
                        val rect = allocateRect(reqCol, reqRow, iconSpan, iconSpan)
                        placed.add(
                            HomeItem.ContactRef(
                                id = id,
                                lookupKey = lookupKey,
                                col = rect.col,
                                row = rect.row
                            )
                        )
                    }
                }
            }
        }
        return placed
    }

    private fun toJsonObject(
        state: LauncherState,
        resolveProvider: ((Int) -> String?)?
    ): JSONObject {
        val root = JSONObject()

        val settingsObj = JSONObject().apply {
            put("showPageIndicator", state.settings.showPageIndicator)
            put("autoRemoveEmptyPages", state.settings.autoRemoveEmptyPages)
            put("homeHorizontalMarginDp", state.settings.homeHorizontalMarginDp)
            put("homeVerticalMarginDp", state.settings.homeVerticalMarginDp)
            put("iconTilePaddingDp", state.settings.iconTilePaddingDp)
            put("widgetPaddingDp", state.settings.widgetPaddingDp)
            put("hideFolderAppsMode", state.settings.hideFolderAppsMode.storageKey)
            put("hideHomeAppsInDrawer", state.settings.hideHomeAppsInDrawer)
            put("hideFolderAppsInDrawerHighlights", state.settings.hideFolderAppsInDrawerHighlights)
            put("showFolderSections", state.settings.showFolderSections)
            put("folderColumns", state.settings.folderColumns)
            put("folderRows", state.settings.folderRows)
            put("folderSortMode", state.settings.folderSortMode.storageKey)
            put("homeColumns", state.settings.homeColumns)
            put("homeRows", state.settings.homeRows)
            put("drawerColumns", state.settings.drawerColumns)
            put("drawerHeightPercent", state.settings.drawerHeightPercent)
            put("drawerScrollToExpandHeight", state.settings.drawerScrollToExpandHeight)
            put("drawerScrollMode", state.settings.drawerScrollMode.storageKey)
            put("drawerSearchBarPosition", state.settings.drawerSearchBarPosition.storageKey)
            put("drawerAzRailPosition", state.settings.drawerAzRailPosition.storageKey)
            put("drawerAzPadPosition", state.settings.drawerAzPadPosition.storageKey)
            put("drawerAzPadWidthPercent", state.settings.drawerAzPadWidthPercent)
            put("drawerAzPadDimBackground", state.settings.drawerAzPadDimBackground)
            put("drawerScrollTopPosition", state.settings.drawerScrollTopPosition.storageKey)
            put("drawerSortMode", state.settings.drawerSortMode.storageKey)
            put("resetDrawerSortOnBack", state.settings.resetDrawerSortOnBack)
            put("subGridPositioning", state.settings.subGridPositioning)
            put("lockLayoutEditing", state.settings.lockLayoutEditing)
            put("showNotificationsInNotificationCard", state.settings.showNotificationsInNotificationCard)
            put("showWeatherCalendarCard", state.settings.showWeatherCalendarCard)
            put("pinWeatherCalendarInNotificationCard", state.settings.pinWeatherCalendarInNotificationCard)
            put("showNotificationBadges", state.settings.showNotificationBadges)
            put("openNotificationDialogOnAppTap", state.settings.openNotificationDialogOnAppTap)
            put("hideOngoingNotifications", state.settings.hideOngoingNotifications)
            put("notificationDynamicHeight", state.settings.notificationDynamicHeight)
            put("notificationPushContentBelow", state.settings.notificationPushContentBelow)
            put("notificationMaxHeightDp", state.settings.notificationMaxHeightDp)
            put("notificationSwipeLeftAction", state.settings.notificationSwipeLeftAction.storageKey)
            put("notificationSwipeRightAction", state.settings.notificationSwipeRightAction.storageKey)
            put("notificationSnoozeMinutes", state.settings.notificationSnoozeMinutes)
            put("showNotificationCloseButton", state.settings.showNotificationCloseButton)
            put("notificationCloseButtonOnLeft", state.settings.notificationCloseButtonOnLeft)
            put("notificationCornerRadiusDp", state.settings.notificationCornerRadiusDp)
            put("notificationTextScalePercent", state.settings.notificationTextScalePercent)
            put("notificationItemSpacingDp", state.settings.notificationItemSpacingDp)
            put("notificationCardPaddingDp", state.settings.notificationCardPaddingDp)
            put("showNotificationCardHeader", state.settings.showNotificationCardHeader)
            put("notificationMaxVisibleCount", state.settings.notificationMaxVisibleCount)
            put("autoCollapseEmptyNotifications", state.settings.autoCollapseEmptyNotifications)
            put("groupNotificationsByApp", state.settings.groupNotificationsByApp)
            put("notificationHistoryEnabled", state.settings.notificationHistoryEnabled)
            put("notificationHistoryLimit", state.settings.notificationHistoryLimit)
            put("notificationCardSearchPosition", state.settings.notificationCardSearchPosition.storageKey)
            put("showMostUsedAppsInDrawer", state.settings.showMostUsedAppsInDrawer)
            put("showMostUsedFolderInDrawer", state.settings.showMostUsedFolderInDrawer)
            put("showNotificationsFolderInDrawer", state.settings.showNotificationsFolderInDrawer)
            if (state.settings.notificationsFolderSortMode != null) {
                put("notificationsFolderSortMode", state.settings.notificationsFolderSortMode.storageKey)
            }
            if (state.settings.notificationsFolderGridColumns != null) {
                put("notificationsFolderGridColumns", state.settings.notificationsFolderGridColumns)
            }
            if (state.settings.notificationsFolderGridRows != null) {
                put("notificationsFolderGridRows", state.settings.notificationsFolderGridRows)
            }
            put("showDrawerSections", state.settings.showDrawerSections)
            put(
                "drawerSectionOrder",
                JSONArray(DrawerSectionOption.sanitizeOrder(state.settings.drawerSectionOrder).map { it.storageKey })
            )
            put(
                "hiddenDrawerSections",
                JSONArray(state.settings.hiddenDrawerSections.map { it.storageKey })
            )
            put("showMostUsedFolderSections", state.settings.showMostUsedFolderSections)
            if (state.settings.mostUsedFolderSortMode != null) {
                put("mostUsedFolderSortMode", state.settings.mostUsedFolderSortMode.storageKey)
            }
            if (state.settings.mostUsedFolderGridColumns != null) {
                put("mostUsedFolderGridColumns", state.settings.mostUsedFolderGridColumns)
            }
            if (state.settings.mostUsedFolderGridRows != null) {
                put("mostUsedFolderGridRows", state.settings.mostUsedFolderGridRows)
            }
            put("mostUsedIncludeApps", state.settings.mostUsedIncludeApps)
            put("mostUsedIncludeShortcuts", state.settings.mostUsedIncludeShortcuts)
            put("mostUsedIncludeContacts", state.settings.mostUsedIncludeContacts)
            put("mostUsedFolderLimit", state.settings.mostUsedFolderLimit)
            put("showRecentSearchesInDrawer", state.settings.showRecentSearchesInDrawer)
            put("recentSearchIncludeApps", state.settings.recentSearchIncludeApps)
            put("recentSearchIncludeShortcuts", state.settings.recentSearchIncludeShortcuts)
            put("recentSearchIncludeContacts", state.settings.recentSearchIncludeContacts)
            put("recentSearchIncludeFolders", state.settings.recentSearchIncludeFolders)
            put("recentSearchLimit", state.settings.recentSearchLimit)
            put("recentSearchStyle", state.settings.recentSearchStyle.storageKey)
            put("recentSearchCornerRadiusDp", state.settings.recentSearchCornerRadiusDp)
            put("iconSizePercent", state.settings.iconSizePercent)
            put("iconLabelSizeSp", state.settings.iconLabelSizeSp)
            put("showIconLabelBackground", state.settings.showIconLabelBackground)
            put("iconShape", state.settings.iconShape.storageKey)
            put("normalizeIconSizes", state.settings.normalizeIconSizes)
            put("reshapeLegacyIcons", state.settings.reshapeLegacyIcons)
            put("removeWidgetPadding", state.settings.removeWidgetPadding)
            put("transparentStatusBar", state.settings.transparentStatusBar)
            put("transparentNavigationBar", state.settings.transparentNavigationBar)
            put("themeMode", state.settings.themeMode.storageKey)
            put("wallpaperThemeVariant", state.settings.wallpaperThemeVariant.storageKey)
            put("wallpaperColorSource", state.settings.wallpaperColorSource.storageKey)
            put("themeAccent", state.settings.themeAccent.storageKey)
            put("surfaceOpacityPercent", state.settings.surfaceOpacityPercent)
            put("glassBlurRadiusDp", state.settings.glassBlurRadiusDp)
            put("showWidgetBorders", state.settings.showWidgetBorders)
            put("showWeatherInNotificationCard", state.settings.showWeatherInNotificationCard)
            put("weatherApiKey", state.settings.weatherApiKey)
            put("weatherUseFahrenheit", state.settings.weatherUseFahrenheit)
            put("weatherManualLocation", state.settings.weatherManualLocation)
            put("weatherUpdateIntervalMinutes", state.settings.weatherUpdateIntervalMinutes)
            put("weatherShowFeelsLike", state.settings.weatherShowFeelsLike)
            put("weatherShowHighLow", state.settings.weatherShowHighLow)
            put("weatherShowHumidity", state.settings.weatherShowHumidity)
            put("weatherShowPrecipitation", state.settings.weatherShowPrecipitation)
            put("weatherShowWind", state.settings.weatherShowWind)
            put("weatherShowSunrise", state.settings.weatherShowSunrise)
            put("weatherShowSunset", state.settings.weatherShowSunset)
            put("showCalendarInNotificationCard", state.settings.showCalendarInNotificationCard)
            put("calendarEventCount", state.settings.calendarEventCount)
            put("doubleTapHomeAction", state.settings.doubleTapHomeAction.storageKey)
            put("swipeUpHomeAction", state.settings.swipeUpHomeAction.storageKey)
            put("swipeDownHomeAction", state.settings.swipeDownHomeAction.storageKey)
            put("drawerSwipeDownToClose", state.settings.drawerSwipeDownToClose)
        }
        root.put("settings", settingsObj)

        val foldersArray = JSONArray()
        state.folders.values.forEach { folder ->
            val obj = JSONObject()
            obj.put("id", folder.id)
            obj.put("name", folder.name)
            obj.put("appKeys", JSONArray(folder.appKeys))
            val widgetsArr = JSONArray()
            folder.widgets.forEach { fw ->
                val provider = fw.providerComponent ?: resolveProvider?.invoke(fw.appWidgetId)
                val wObj = JSONObject()
                wObj.put("id", fw.id)
                wObj.put("appWidgetId", fw.appWidgetId)
                wObj.put("heightDp", fw.heightDp)
                if (!provider.isNullOrBlank()) {
                    wObj.put("providerComponent", provider)
                }
                if (fw.removePadding != null) {
                    wObj.put("removePadding", fw.removePadding)
                }
                widgetsArr.put(wObj)
            }
            obj.put("widgets", widgetsArr)
            obj.put("shortcutIds", JSONArray(folder.shortcutIds))
            obj.put("contactLookupKeys", JSONArray(folder.contactLookupKeys))
            if (folder.childFolderIds.isNotEmpty()) {
                obj.put("childFolderIds", JSONArray(folder.childFolderIds))
            }
            if (folder.sortMode != null) {
                obj.put("sortMode", folder.sortMode.storageKey)
            }
            if (folder.gridColumns != null) {
                obj.put("gridColumns", folder.gridColumns)
            }
            if (folder.gridRows != null) {
                obj.put("gridRows", folder.gridRows)
            }
            if (folder.showSections != null) {
                obj.put("showSections", folder.showSections)
            }
            if (folder.customItemOrder.isNotEmpty()) {
                obj.put("customItemOrder", JSONArray(folder.customItemOrder))
            }
            foldersArray.put(obj)
        }
        root.put("folders", foldersArray)
        root.put("drawerFolderIds", JSONArray(state.drawerFolderIds))
        root.put("drawerShortcutIds", JSONArray(state.drawerShortcutIds))
        root.put("drawerContactLookupKeys", JSONArray(state.drawerContactLookupKeys))
        if (state.pinnedDrawerAppKeys.isNotEmpty()) {
            root.put("pinnedDrawerAppKeys", JSONArray(state.pinnedDrawerAppKeys))
        }
        if (state.pinnedDrawerShortcutIds.isNotEmpty()) {
            root.put("pinnedDrawerShortcutIds", JSONArray(state.pinnedDrawerShortcutIds))
        }
        val orderedPinnedTokens = state.orderedPinnedDrawerItemTokens()
        if (orderedPinnedTokens.isNotEmpty()) {
            root.put("pinnedDrawerItemOrder", JSONArray(orderedPinnedTokens))
        }
        if (state.hiddenDrawerItemKeys.isNotEmpty()) {
            root.put("hiddenDrawerItemKeys", JSONArray(state.hiddenDrawerItemKeys.toList()))
        }

        val pagesArray = JSONArray()
        state.pages.forEach { page ->
            val pageObj = JSONObject()
            pageObj.put("id", page.id)
            if (page.verticalScrollEnabled) {
                pageObj.put("verticalScrollEnabled", true)
            }
            val itemsArray = JSONArray()
            page.items.forEach { item ->
                val obj = JSONObject()
                obj.put("id", item.id)
                obj.put("col", item.col)
                obj.put("row", item.row)
                when (item) {
                    is HomeItem.AppShortcut -> {
                        obj.put("type", "app")
                        obj.put("appKey", item.appKey)
                    }
                    is HomeItem.FolderRef -> {
                        obj.put("type", "folder")
                        obj.put("folderId", item.folderId)
                    }
                    is HomeItem.Widget -> {
                        val provider = item.providerComponent ?: resolveProvider?.invoke(item.appWidgetId)
                        obj.put("type", "widget")
                        obj.put("appWidgetId", item.appWidgetId)
                        obj.put("colSpan", item.colSpan)
                        obj.put("rowSpan", item.rowSpan)
                        obj.put("heightDp", item.heightDp)
                        if (!provider.isNullOrBlank()) {
                            obj.put("providerComponent", provider)
                        }
                        if (item.removePadding != null) {
                            obj.put("removePadding", item.removePadding)
                        }
                    }
                    is HomeItem.NotificationCard -> {
                        obj.put("type", "notification_card")
                        obj.put("colSpan", item.colSpan)
                        obj.put("rowSpan", item.rowSpan)
                        if (item.showNotificationsOverride != null) obj.put("showNotificationsOverride", item.showNotificationsOverride)
                        if (item.showWeatherCalendarOverride != null) obj.put("showWeatherCalendarOverride", item.showWeatherCalendarOverride)
                        if (item.pinWeatherCalendarOverride != null) obj.put("pinWeatherCalendarOverride", item.pinWeatherCalendarOverride)
                        if (item.searchPositionOverride != null) obj.put("searchPositionOverride", item.searchPositionOverride.storageKey)
                        if (item.enabledContainerIdsOverride != null) obj.put("enabledContainerIdsOverride", JSONArray(item.enabledContainerIdsOverride))
                    }
                    is HomeItem.AppDrawerWidget -> {
                        obj.put("type", "app_drawer_widget")
                        obj.put("colSpan", item.colSpan)
                        obj.put("rowSpan", item.rowSpan)
                    }
                    is HomeItem.PinnedShortcutRef -> {
                        obj.put("type", "shortcut")
                        obj.put("shortcutId", item.shortcutId)
                    }
                    is HomeItem.ContactRef -> {
                        obj.put("type", "contact")
                        obj.put("lookupKey", item.lookupKey)
                    }
                }
                itemsArray.put(obj)
            }
            pageObj.put("items", itemsArray)
            pagesArray.put(pageObj)
        }
        root.put("pages", pagesArray)
        root.put("primaryPageIndex", state.safePrimaryPageIndex)

        val statsObj = JSONObject()
        state.appUsageStats.forEach { (appKey, stats) ->
            if (appKey.isNotBlank() && stats.score.isFinite() && stats.score > 0.0) {
                val entry = JSONObject().apply {
                    put("score", stats.score)
                    put("lastLaunchMillis", stats.lastLaunchMillis)
                    put("totalLaunches", stats.totalLaunches)
                }
                statsObj.put(appKey, entry)
            }
        }
        root.put("appUsageStats", statsObj)

        val shortcutsArr = JSONArray()
        state.pinnedShortcuts.values.forEach { sc ->
            val sObj = JSONObject()
            sObj.put("id", sc.id)
            sObj.put("label", sc.label)
            sObj.put("packageName", sc.packageName)
            if (!sc.shortcutId.isNullOrBlank()) sObj.put("shortcutId", sc.shortcutId)
            if (!sc.intentUri.isNullOrBlank()) sObj.put("intentUri", sc.intentUri)
            if (!sc.iconBase64.isNullOrBlank()) sObj.put("iconBase64", sc.iconBase64)
            shortcutsArr.put(sObj)
        }
        root.put("pinnedShortcuts", shortcutsArr)

        val contactsArr = JSONArray()
        state.cachedContacts.values.forEach { c ->
            val cObj = JSONObject()
            cObj.put("lookupKey", c.lookupKey)
            cObj.put("contactId", c.contactId)
            cObj.put("displayName", c.displayName)
            if (!c.primaryPhone.isNullOrBlank()) cObj.put("primaryPhone", c.primaryPhone)
            if (!c.photoUri.isNullOrBlank()) cObj.put("photoUri", c.photoUri)
            contactsArr.put(cObj)
        }
        root.put("cachedContacts", contactsArr)

        if (state.rememberedAppLabels.isNotEmpty()) {
            val remLabelsObj = JSONObject()
            state.rememberedAppLabels.forEach { (appKey, lbl) ->
                if (appKey.isNotBlank() && lbl.isNotBlank()) {
                    remLabelsObj.put(appKey, lbl)
                }
            }
            root.put("rememberedAppLabels", remLabelsObj)
        }

        val recentArr = JSONArray()
        state.recentSearchItems.take(RecentSearchConfig.STORAGE_MAX_ITEMS).forEach { item ->
            val rObj = JSONObject()
            when (item) {
                is RecentSearchItem.App -> {
                    rObj.put("type", "app")
                    rObj.put("ref", item.appKey)
                }
                is RecentSearchItem.Shortcut -> {
                    rObj.put("type", "shortcut")
                    rObj.put("ref", item.shortcutId)
                }
                is RecentSearchItem.Folder -> {
                    rObj.put("type", "folder")
                    rObj.put("ref", item.folderId)
                }
                is RecentSearchItem.Contact -> {
                    rObj.put("type", "contact")
                    rObj.put("ref", item.lookupKey)
                }
            }
            recentArr.put(rObj)
        }
        root.put("recentSearchItems", recentArr)

        val rulesArr = JSONArray()
        state.notificationRules.forEach { rule ->
            val rObj = JSONObject().apply {
                put("id", rule.id)
                put("name", rule.name)
                put("enabled", rule.enabled)
                val pkgs = rule.effectivePackageNames
                val labels = rule.effectiveAppLabels
                if (pkgs.isNotEmpty()) {
                    put("packageName", pkgs.first())
                    put("packageNames", JSONArray(pkgs))
                }
                if (labels.isNotEmpty()) {
                    put("appLabel", labels.first())
                    put("appLabels", JSONArray(labels))
                }
                put("titleMatchMode", rule.titleMatchMode.storageKey)
                put("titlePattern", rule.titlePattern)
                put("textMatchMode", rule.textMatchMode.storageKey)
                put("textPattern", rule.textPattern)
                put("flagFilter", rule.flagFilter.storageKey)
                put("categoryFilter", rule.categoryFilter.storageKey)
                put("timeWindowEnabled", rule.timeWindowEnabled)
                put("startMinuteOfDay", rule.startMinuteOfDay)
                put("endMinuteOfDay", rule.endMinuteOfDay)
                put("actionIncludeInCard", rule.actionIncludeInCard)
                put("actionPinToTop", rule.actionPinToTop)
                put("actionHighlight", rule.actionHighlight)
                put("highlightColorArgb", rule.highlightColorArgb)
                put("actionAutoCopyOtp", rule.actionAutoCopyOtp)
                put("actionAutoTap", rule.actionAutoTap)
                put("autoTapActionQuery", rule.autoTapActionQuery)
                put("actionSnooze", rule.actionSnooze)
                put("snoozeDurationMinutes", rule.snoozeDurationMinutes)
                put("actionAutoDismiss", rule.actionAutoDismiss)
                put("actionSkipHistory", rule.actionSkipHistory)
            }
            rulesArr.put(rObj)
        }
        root.put("notificationRules", rulesArr)

        val containersArr = JSONArray()
        state.notificationCardContainers.forEach { container ->
            val cObj = JSONObject().apply {
                put("id", container.id)
                put("title", container.title)
                put("enabled", container.enabled)
                put("sources", JSONArray(container.sources.map { it.storageKey }))
                put("style", container.style.storageKey)
                put("columns", container.columns)
                put("maxItems", container.maxItems)
                put("showHeader", container.showHeader)
                if (container.manualItemTokens.isNotEmpty()) {
                    put("manualItemTokens", JSONArray(container.manualItemTokens))
                }
            }
            containersArr.put(cObj)
        }
        root.put("notificationCardContainers", containersArr)

        return root
    }

    companion object {
        private const val TAG = "LauncherStorage"
        const val BACKUP_FORMAT = "minimal-launcher-backup"
        const val BACKUP_VERSION = 4
    }
}
