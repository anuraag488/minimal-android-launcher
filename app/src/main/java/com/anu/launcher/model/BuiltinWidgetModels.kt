package com.anu.launcher.model
import kotlinx.serialization.Serializable

@Serializable
enum class BuiltinWidgetType(
    val storageKey: String,
    val defaultTitle: String,
    val subtitle: String,
    val defaultHomeRowSpan: Int = 2 * HomeGridConfig.SUBGRID_SCALE,
    val pickerSubtitle: String = subtitle,
    val pickerSearchKeywords: String = defaultTitle.lowercase()
) {
    WEATHER_CALENDAR(
        storageKey = "weather_calendar",
        defaultTitle = "Weather & Calendar",
        subtitle = "Live weather forecast & upcoming calendar events",
        defaultHomeRowSpan = HomeGridConfig.SUBGRID_SCALE,
        pickerSubtitle = "4×1 cells • Standalone live weather & upcoming events",
        pickerSearchKeywords = "weather forecast temperature calendar events schedule agenda date"
    ),
    NOTIFICATIONS(
        storageKey = "notifications",
        defaultTitle = "Notifications",
        subtitle = "Live notifications, media controls & quick replies",
        defaultHomeRowSpan = 2 * HomeGridConfig.SUBGRID_SCALE,
        pickerSubtitle = "4×2 cells • Standalone notifications, media & quick replies",
        pickerSearchKeywords = "notifications alerts messages media reply snooze"
    ),
    ITEMS(
        storageKey = "items",
        defaultTitle = "Items Widget",
        subtitle = "Horizontal or vertical apps, folders, notifications & frequent items",
        defaultHomeRowSpan = 2 * HomeGridConfig.SUBGRID_SCALE,
        pickerSubtitle = "4×2 cells • Horizontal/vertical folder contents, notifications, frequent & newly installed",
        pickerSearchKeywords = "items apps folders folder contents notifications frequent frecency most used recent newly installed favourites strip grid chips dock"
    ),
    APP_DRAWER(
        storageKey = "app_drawer",
        defaultTitle = "App Drawer",
        subtitle = "Embedded searchable App Drawer with A–Z pad, sort & filter",
        defaultHomeRowSpan = 4 * HomeGridConfig.SUBGRID_SCALE,
        pickerSubtitle = "4×4 cells • Embedded App Drawer with Search, A–Z pad, Sort, Filter & Views",
        pickerSearchKeywords = "app drawer all apps search az pad sort filter library folders embedded"
    ),
    DOCK(
        storageKey = "dock",
        defaultTitle = "Dock",
        subtitle = "Customizable bar with Search (A–Z pad), App Drawer, Sort, Filter, Actions & Items",
        defaultHomeRowSpan = HomeGridConfig.SUBGRID_SCALE,
        pickerSubtitle = "4×1 cells • Search (swipe up A–Z), Drawer, Sort, Filter, Actions & pinned apps",
        pickerSearchKeywords = "dock bar bottom search az pad app drawer sort filter menu actions shortcuts favourites"
    ),
    EMPTY(
        storageKey = "empty",
        defaultTitle = "Empty Widget",
        subtitle = "Transparent spacer widget of any size with no background",
        defaultHomeRowSpan = HomeGridConfig.SUBGRID_SCALE,
        pickerSubtitle = "Any size (0.5×0.5 up to full page) • Transparent spacer with no background",
        pickerSearchKeywords = "empty blank spacer transparent invisible placeholder gap padding"
    );

    companion object {
        fun fromStorageKeyOrNull(key: String?): BuiltinWidgetType? =
            if (key.isNullOrBlank()) null else entries.firstOrNull { it.storageKey == key }
    }
}
