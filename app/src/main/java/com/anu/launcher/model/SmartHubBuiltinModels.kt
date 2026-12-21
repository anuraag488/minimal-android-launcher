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
    val requiredFeeds: Set<BuiltinHubFeed> = emptySet()
) {
    WEATHER_CALENDAR(
        storageKey = "weather_calendar",
        defaultTitle = "Weather & Calendar",
        subtitle = "Live weather forecast & upcoming calendar events",
        requiredFeeds = setOf(BuiltinHubFeed.WEATHER, BuiltinHubFeed.CALENDAR)
    ),
    NOTIFICATIONS(
        storageKey = "notifications",
        defaultTitle = "Notifications",
        subtitle = "Live notifications, media controls & quick replies",
        requiredFeeds = setOf(BuiltinHubFeed.NOTIFICATIONS)
    ),
    APP_DRAWER(
        storageKey = "app_drawer",
        defaultTitle = "App Drawer",
        subtitle = "Embedded searchable apps, folders & shortcuts",
        requiredFeeds = emptySet()
    );

    companion object {
        fun fromStorageKeyOrNull(key: String?): BuiltinWidgetType? =
            if (key.isNullOrBlank()) null else entries.firstOrNull { it.storageKey == key }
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
        val excludePackagesOverride: List<String>? = null
    ) : BuiltinWidgetConfig

    @Immutable
    data class AppDrawer(
        val heightDpOverride: Int? = null
    ) : BuiltinWidgetConfig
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
