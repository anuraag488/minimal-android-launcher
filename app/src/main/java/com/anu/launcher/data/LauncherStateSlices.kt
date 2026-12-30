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
import com.anu.launcher.model.ThemeModeAdjustments
import com.anu.launcher.model.ThemeSurfaceTintOption
import com.anu.launcher.model.ContactDefaultAction
import com.anu.launcher.model.HomeGestureAction
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.BadgeCornerPosition
import com.anu.launcher.model.FolderPreviewStyle
import com.anu.launcher.model.IconBadgeType
import com.anu.launcher.feature.notifications.NotificationWidgetBehavior
import com.anu.launcher.model.ThemeSchemeStyleOption
import com.anu.launcher.model.WeatherIconStyle
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.DrawerSearchBarPosition
import com.anu.launcher.model.DrawerBrowseSection
import com.anu.launcher.model.DrawerSortMode
import com.anu.launcher.model.DrawerViewType
import com.anu.launcher.model.FolderSortMode
import com.anu.launcher.model.LauncherFolder
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.BuiltinWidgetType
import com.anu.launcher.model.ItemsWidgetSource
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.WeatherProviderOption

@Immutable
data class NotificationConfigSlice(
    val rules: List<NotificationRule>,
    val historyEnabled: Boolean,
    val historyLimit: Int,
    val hideOngoingNotifications: Boolean,
    val monitoringEnabled: Boolean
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
data class BuiltinWidgetBridgeSlice(
    val folders: Map<String, LauncherFolder>,
    val pinnedShortcuts: Map<String, PinnedShortcut>,
    val cachedContacts: Map<String, CachedContact>,
    val drawerFolderIds: List<String>,
    val drawerShortcutIds: List<String>,
    val drawerContactLookupKeys: List<String>,
    val pinnedDrawerItemOrder: List<String>,
    val hiddenDrawerItemKeys: Set<String>,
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
    val drawerBarTokens: List<String>,
    val drawerBarIconSizePercent: Int,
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
data class AzPadSettingsSlice(
    val azPadDimBackground: Boolean,
    val azPadWidthPercent: Int
)

@Immutable
data class LauncherRootChromeSlice(
    val pageCount: Int,
    val safePrimaryPageIndex: Int,
    val lockLayoutEditing: Boolean,
    val folders: Map<String, LauncherFolder>,
    val folderPreviewStyle: FolderPreviewStyle,
    val folderSortMode: FolderSortMode,
    val iconSizePercent: Int,
    val iconLabelSizeSp: Int,
    val showIconLabelBackground: Boolean,
    val weatherShowFeelsLike: Boolean,
    val weatherShowHighLow: Boolean,
    val weatherShowHumidity: Boolean,
    val weatherShowPrecipitation: Boolean,
    val weatherShowWind: Boolean,
    val weatherShowSunrise: Boolean,
    val weatherShowSunset: Boolean,
    val weatherIconStyle: WeatherIconStyle,
    val iconBadgeSizePercent: Int,
    val iconBadgeOrder: List<IconBadgeType>,
    val pinBadgeCorner: BadgeCornerPosition,
    val countBadgeCorner: BadgeCornerPosition,
    val linkBadgeCorner: BadgeCornerPosition,
    val shortcutBadgeCorner: BadgeCornerPosition,
    val showShortcutOwnerBadge: Boolean,
    val transparentSurfaces: Boolean,
    val glassBlurRadiusDp: Int,
    val blurBehindFolder: Boolean,
    val blurBehindAppDrawer: Boolean,
    val widgetBlurEnabled: Boolean,
)

@Immutable
data class NotificationUiSlice(
    val notificationRules: List<NotificationRule>,
    val lockedAppKeys: Set<String>,
    val hideOngoingNotifications: Boolean,
    val redactLockedAppNotifications: Boolean,
    val appLockTimeoutSeconds: Int,
    val showNotificationBadges: Boolean,
    val widgetBehaviorDefaults: NotificationWidgetBehavior
) {
    fun shouldRedactPackageNotification(packageName: String): Boolean {
        if (!redactLockedAppNotifications || lockedAppKeys.isEmpty() || packageName.isBlank()) return false
        val prefix = "$packageName/"
        val isLocked = lockedAppKeys.any { it.startsWith(prefix) }
        return isLocked && !AppLockSessionStore.isPackageUnlocked(packageName, appLockTimeoutSeconds)
    }
}

@Immutable
data class DockAzPadSlice(
    val enabled: Boolean = false,
    val folders: Map<String, LauncherFolder> = emptyMap(),
    val pinnedShortcuts: Map<String, PinnedShortcut> = emptyMap(),
    val cachedContacts: Map<String, CachedContact> = emptyMap(),
    val drawerShortcutIds: List<String> = emptyList(),
    val drawerContactLookupKeys: List<String> = emptyList(),
    val pinnedDrawerItemOrder: List<String> = emptyList(),
    val hiddenDrawerItemKeys: Set<String> = emptySet(),
    val showFrequentFolderInDrawer: Boolean = false,
    val showNotificationsFolderInDrawer: Boolean = false,
    val showOtherAppsFolderInDrawer: Boolean = false
) {
    companion object {
        val EMPTY = DockAzPadSlice()
    }
}

internal fun LauncherState.needsNotificationMonitoring(): Boolean {
    val s = settings
    if (
        s.showNotificationBadges ||
        s.notificationHistoryEnabled ||
        s.openNotificationDialogOnAppTap ||
        s.showNotificationsFolderInDrawer ||
        DrawerBrowseSection.NOTIFICATIONS !in s.hiddenDrawerSections ||
        notificationRules.any { it.enabled }
    ) {
        return true
    }

    val notifFolderToken = "folder:${SmartFolders.NOTIFICATIONS_ID}"
    if (notifFolderToken in s.dockTokens || notifFolderToken in s.drawerBarTokens) {
        return true
    }
    if (folders.values.any { SmartFolders.NOTIFICATIONS_ID in it.childFolderIds }) {
        return true
    }

    return pages.any { page ->
        page.items.any { item ->
            when (item) {
                is HomeItem.BuiltinWidget -> when (item.type) {
                    BuiltinWidgetType.NOTIFICATIONS -> true
                    BuiltinWidgetType.ITEMS -> {
                        val cfg = item.itemsConfig
                        cfg != null && (
                            ItemsWidgetSource.NOTIFICATIONS in cfg.sources ||
                                ItemsWidgetSource.NOTIFICATIONS in cfg.excludedSources ||
                                (ItemsWidgetSource.FOLDER_CONTENTS in cfg.sources &&
                                    SmartFolders.NOTIFICATIONS_ID in cfg.sourceFolderIds) ||
                                (ItemsWidgetSource.MANUAL in cfg.sources &&
                                    notifFolderToken in cfg.manualItemTokens)
                            )
                    }
                    else -> false
                }
                is HomeItem.FolderRef -> item.folderId == SmartFolders.NOTIFICATIONS_ID
                else -> false
            }
        }
    }
}

internal fun LauncherState.toNotificationConfigSlice(): NotificationConfigSlice =
    NotificationConfigSlice(
        rules = notificationRules,
        historyEnabled = settings.notificationHistoryEnabled,
        historyLimit = settings.notificationHistoryLimit,
        hideOngoingNotifications = settings.hideOngoingNotifications,
        monitoringEnabled = needsNotificationMonitoring()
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
        drawerBarTokens = s.drawerBarTokens,
        drawerBarIconSizePercent = s.drawerBarIconSizePercent,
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

internal fun LauncherState.toAzPadSettingsSlice(): AzPadSettingsSlice {
    val s = settings
    return AzPadSettingsSlice(
        azPadDimBackground = s.drawerAzPadDimBackground,
        azPadWidthPercent = s.drawerAzPadWidthPercent
    )
}

internal fun LauncherState.toRootChromeSlice(): LauncherRootChromeSlice {
    val s = settings
    return LauncherRootChromeSlice(
        pageCount = pages.size.coerceAtLeast(1),
        safePrimaryPageIndex = safePrimaryPageIndex,
        lockLayoutEditing = s.lockLayoutEditing,
        folders = folders,
        folderPreviewStyle = s.folderPreviewStyle,
        folderSortMode = s.folderSortMode,
        iconSizePercent = s.iconSizePercent,
        iconLabelSizeSp = s.iconLabelSizeSp,
        showIconLabelBackground = s.showIconLabelBackground,
        weatherShowFeelsLike = s.weatherShowFeelsLike,
        weatherShowHighLow = s.weatherShowHighLow,
        weatherShowHumidity = s.weatherShowHumidity,
        weatherShowPrecipitation = s.weatherShowPrecipitation,
        weatherShowWind = s.weatherShowWind,
        weatherShowSunrise = s.weatherShowSunrise,
        weatherShowSunset = s.weatherShowSunset,
        weatherIconStyle = s.weatherIconStyle,
        iconBadgeSizePercent = s.iconBadgeSizePercent,
        iconBadgeOrder = s.iconBadgeOrder,
        pinBadgeCorner = s.pinBadgeCorner,
        countBadgeCorner = s.countBadgeCorner,
        linkBadgeCorner = s.linkBadgeCorner,
        shortcutBadgeCorner = s.shortcutBadgeCorner,
        showShortcutOwnerBadge = s.showShortcutOwnerBadge,
        transparentSurfaces = s.transparentSurfaces,
        glassBlurRadiusDp = s.glassBlurRadiusDp,
        blurBehindFolder = s.blurBehindFolder,
        blurBehindAppDrawer = s.blurBehindAppDrawer,
        widgetBlurEnabled = s.widgetBlurEnabled,
    )
}

internal fun LauncherState.toNotificationUiSlice(): NotificationUiSlice {
    val s = settings
    return NotificationUiSlice(
        notificationRules = notificationRules,
        lockedAppKeys = lockedAppKeys,
        hideOngoingNotifications = s.hideOngoingNotifications,
        redactLockedAppNotifications = s.redactLockedAppNotifications,
        appLockTimeoutSeconds = s.appLockTimeoutSeconds,
        showNotificationBadges = s.showNotificationBadges,
        widgetBehaviorDefaults = NotificationWidgetBehavior(
            includePackages = s.notificationIncludePackages,
            excludePackages = s.notificationExcludePackages,
            swipeLeftAction = s.notificationSwipeLeftAction,
            swipeRightAction = s.notificationSwipeRightAction,
            defaultSnoozeMinutes = s.notificationSnoozeMinutes,
            showWidgetBorders = s.showWidgetBorders,
            textScalePercent = s.notificationTextScalePercent,
            headerTextScalePercent = s.notificationHeaderTextScalePercent,
            titleTextScalePercent = s.notificationTitleTextScalePercent,
            bodyTextScalePercent = s.notificationBodyTextScalePercent,
            imageScalePercent = s.notificationImageScalePercent,
            appIconScalePercent = s.notificationAppIconScalePercent,
            thumbScalePercent = s.notificationThumbScalePercent,
            bigPictureScalePercent = s.notificationBigPictureScalePercent,
            chatPhotoScalePercent = s.notificationChatPhotoScalePercent,
            showSnoozeButton = s.showNotificationSnoozeButton,
            controlButtonScalePercent = s.notificationControlButtonScalePercent,
            actionButtonScalePercent = s.notificationActionButtonScalePercent,
            itemSpacingDp = s.notificationItemSpacingDp,
            cardPaddingDp = s.notificationCardPaddingDp,
            hideBackground = s.hideNotificationsBackground,
            showNotificationsHeader = s.showNotificationsHeader,
            maxVisibleCount = s.notificationMaxVisibleCount,
            autoCollapseWhenEmpty = s.autoCollapseEmptyNotifications,
            groupNotificationsByApp = s.groupNotificationsByApp,
            stickyGroupHeaders = s.stickyNotificationGroupHeaders
        )
    )
}

internal fun LauncherState.toDockAzPadSlice(): DockAzPadSlice {
    val hasDock = pages.any { page ->
        page.items.any { it is HomeItem.BuiltinWidget && it.type == BuiltinWidgetType.DOCK }
    }
    if (!hasDock) return DockAzPadSlice.EMPTY
    val s = settings
    return DockAzPadSlice(
        enabled = true,
        folders = folders,
        pinnedShortcuts = pinnedShortcuts,
        cachedContacts = cachedContacts,
        drawerShortcutIds = drawerShortcutIds,
        drawerContactLookupKeys = drawerContactLookupKeys,
        pinnedDrawerItemOrder = pinnedDrawerItemOrder,
        hiddenDrawerItemKeys = hiddenDrawerItemKeys,
        showFrequentFolderInDrawer = s.showFrequentFolderInDrawer,
        showNotificationsFolderInDrawer = s.showNotificationsFolderInDrawer,
        showOtherAppsFolderInDrawer = s.showOtherAppsFolderInDrawer
    )
}


