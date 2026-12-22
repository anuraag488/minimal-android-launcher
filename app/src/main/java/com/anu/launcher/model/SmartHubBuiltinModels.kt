package com.anu.launcher.model

import androidx.compose.runtime.Immutable

enum class BuiltinHubFeed {
    WEATHER,
    CALENDAR,
    NOTIFICATIONS
}

enum class BuiltinWidgetType(
    val storageKey: String,
    val defaultTitle: String,
    val subtitle: String,
    val requiredFeeds: Set<BuiltinHubFeed> = emptySet(),
    val defaultHomeRowSpan: Int = 2 * HomeGridConfig.SUBGRID_SCALE,
    val pickerSubtitle: String = subtitle,
    val pickerSearchKeywords: String = defaultTitle.lowercase()
) {
    WEATHER_CALENDAR(
        storageKey = "weather_calendar",
        defaultTitle = "Weather & Calendar",
        subtitle = "Live weather forecast & upcoming calendar events",
        requiredFeeds = setOf(BuiltinHubFeed.WEATHER, BuiltinHubFeed.CALENDAR),
        defaultHomeRowSpan = 3,
        pickerSubtitle = "4×1.5 cells • Standalone live weather & upcoming events",
        pickerSearchKeywords = "weather forecast temperature calendar events schedule agenda date"
    ),
    NOTIFICATIONS(
        storageKey = "notifications",
        defaultTitle = "Notifications",
        subtitle = "Live notifications, media controls & quick replies",
        requiredFeeds = setOf(BuiltinHubFeed.NOTIFICATIONS),
        defaultHomeRowSpan = 2 * HomeGridConfig.SUBGRID_SCALE,
        pickerSubtitle = "4×2 cells • Standalone notifications, media & quick replies",
        pickerSearchKeywords = "notifications alerts messages media reply snooze"
    ),
    APP_DRAWER(
        storageKey = "app_drawer",
        defaultTitle = "App Drawer",
        subtitle = "Embedded searchable apps, folders & shortcuts",
        requiredFeeds = emptySet(),
        defaultHomeRowSpan = 3 * HomeGridConfig.SUBGRID_SCALE,
        pickerSubtitle = "4×3 cells • Searchable apps, folders & A–Z rail",
        pickerSearchKeywords = "app drawer search folders apps grid"
    ),
    MEDIA_PLAYER(
        storageKey = "media_player",
        defaultTitle = "Media Player",
        subtitle = "Dynamic now-playing controls (auto-hides when idle)",
        requiredFeeds = setOf(BuiltinHubFeed.NOTIFICATIONS),
        defaultHomeRowSpan = 3,
        pickerSubtitle = "4×1.5 cells • Dynamic media player (auto-hides when idle)",
        pickerSearchKeywords = "media player music audio spotify playback controls now playing"
    );

    companion object {
        fun fromStorageKeyOrNull(key: String?): BuiltinWidgetType? =
            if (key.isNullOrBlank()) null else entries.firstOrNull { it.storageKey == key }
    }
}

enum class NotificationMediaDisplayMode(
    override val storageKey: String,
    val label: String
) : StorageKeyEnum {
    AUTO("auto", "Auto"),
    ALWAYS_SHOW("always_show", "Show"),
    ALWAYS_HIDE("always_hide", "Hide");

    companion object {
        fun fromStorageKey(key: String?): NotificationMediaDisplayMode = enumFromStorageKey(key, AUTO)
    }
}

@Immutable
sealed interface BuiltinWidgetConfig {
    @Immutable
    data class WeatherCalendar(
        val showWeatherOverride: Boolean? = null,
        val showCalendarOverride: Boolean? = null
    ) : BuiltinWidgetConfig

    @Immutable
    data class Notifications(
        val showHeaderOverride: Boolean? = null,
        val groupNotificationsOverride: Boolean? = null,
        val maxVisibleCountOverride: Int? = null,
        val includePackagesOverride: List<String>? = null,
        val excludePackagesOverride: List<String>? = null,
        val mediaDisplayMode: NotificationMediaDisplayMode = NotificationMediaDisplayMode.AUTO
    ) : BuiltinWidgetConfig

    @Immutable
    data class MediaPlayer(
        val showWhenIdle: Boolean = false
    ) : BuiltinWidgetConfig

    @Immutable
    data class AppDrawer(
        val heightDpOverride: Int? = null,
        val layoutStyleOverride: DrawerLayoutStyle? = null,
        val columnsOverride: Int? = null,
        val searchBarPositionOverride: DrawerSearchBarPosition? = null,
        val showBottomBarOverride: Boolean? = null,
        val showSectionsOverride: Boolean? = null,
        val hiddenSectionsOverride: Set<DrawerSectionOption>? = null,
        val hideHomeAppsOverride: Boolean? = null,
        val azRailPositionOverride: DrawerAzRailPosition? = null
    ) : BuiltinWidgetConfig {
        val hasCustomDrawerOverrides: Boolean
            get() = layoutStyleOverride != null ||
                columnsOverride != null ||
                searchBarPositionOverride != null ||
                showBottomBarOverride != null ||
                showSectionsOverride != null ||
                hiddenSectionsOverride != null ||
                hideHomeAppsOverride != null ||
                azRailPositionOverride != null

        fun applyToState(state: LauncherState): LauncherState {
            if (!hasCustomDrawerOverrides) return state
            val s = state.settings
            return state.copy(
                settings = s.copy(
                    drawerLayoutStyle = layoutStyleOverride ?: s.drawerLayoutStyle,
                    drawerColumns = columnsOverride ?: s.drawerColumns,
                    drawerSearchBarPosition = searchBarPositionOverride ?: s.drawerSearchBarPosition,
                    showDrawerBottomBar = showBottomBarOverride ?: s.showDrawerBottomBar,
                    showDrawerSections = showSectionsOverride ?: s.showDrawerSections,
                    hiddenDrawerSections = hiddenSectionsOverride ?: s.hiddenDrawerSections,
                    hideHomeAppsInDrawer = hideHomeAppsOverride ?: s.hideHomeAppsInDrawer,
                    drawerAzRailPosition = azRailPositionOverride ?: s.drawerAzRailPosition
                )
            )
        }
    }
}

@Immutable
data class SmartHubBuiltinWidget(
    val id: String,
    val type: BuiltinWidgetType,
    val title: String = type.defaultTitle,
    val enabled: Boolean = true,
    val showHeader: Boolean = true,
    val pinnedAtTop: Boolean = false,
    val autoCollapse: Boolean = false,
    val config: BuiltinWidgetConfig = SmartHubBuiltinDefaults.defaultConfigFor(type)
)

object SmartHubBuiltinDefaults {
    const val DEFAULT_WEATHER_CALENDAR_ID = "builtin_default_weather_calendar"
    const val DEFAULT_NOTIFICATIONS_ID = "builtin_default_notifications"
    const val DEFAULT_APP_DRAWER_ID = "builtin_default_app_drawer"

    fun defaultConfigFor(type: BuiltinWidgetType): BuiltinWidgetConfig = when (type) {
        BuiltinWidgetType.WEATHER_CALENDAR -> BuiltinWidgetConfig.WeatherCalendar()
        BuiltinWidgetType.NOTIFICATIONS -> BuiltinWidgetConfig.Notifications()
        BuiltinWidgetType.APP_DRAWER -> BuiltinWidgetConfig.AppDrawer()
        BuiltinWidgetType.MEDIA_PLAYER -> BuiltinWidgetConfig.MediaPlayer()
    }

    fun defaultSmartHubBuiltins(): List<SmartHubBuiltinWidget> = listOf(
        SmartHubBuiltinWidget(
            id = DEFAULT_WEATHER_CALENDAR_ID,
            type = BuiltinWidgetType.WEATHER_CALENDAR,
            title = BuiltinWidgetType.WEATHER_CALENDAR.defaultTitle,
            enabled = true,
            showHeader = false,
            pinnedAtTop = false,
            autoCollapse = false,
            config = BuiltinWidgetConfig.WeatherCalendar()
        ),
        SmartHubBuiltinWidget(
            id = DEFAULT_NOTIFICATIONS_ID,
            type = BuiltinWidgetType.NOTIFICATIONS,
            title = BuiltinWidgetType.NOTIFICATIONS.defaultTitle,
            enabled = true,
            showHeader = true,
            pinnedAtTop = false,
            autoCollapse = false,
            config = BuiltinWidgetConfig.Notifications()
        )
    )
}
