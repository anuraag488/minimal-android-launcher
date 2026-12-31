package com.anu.launcher.model
import kotlinx.serialization.Serializable

@Serializable
enum class BuiltinWidgetType(
    val defaultTitle: String,
    val subtitle: String,
    val defaultWFrac: Float = 1f,
    val defaultHDp: Float = 240f,
    val pickerSubtitle: String = subtitle,
    val pickerSearchKeywords: String = defaultTitle.lowercase()
) {
    WEATHER_CALENDAR(
        defaultTitle = "Weather & Calendar",
        subtitle = "Live weather forecast & upcoming calendar events",
        defaultWFrac = 1f,
        defaultHDp = 180f,
        pickerSubtitle = "Standalone live weather & upcoming calendar events",
        pickerSearchKeywords = "weather forecast temperature calendar events schedule agenda date"
    ),
    NOTIFICATIONS(
        defaultTitle = "Notifications",
        subtitle = "Live notifications, media controls & quick replies",
        defaultWFrac = 1f,
        defaultHDp = 240f,
        pickerSubtitle = "Standalone notifications, media controls & quick replies",
        pickerSearchKeywords = "notifications alerts messages media reply snooze"
    ),
    ITEMS(
        defaultTitle = "Items Widget",
        subtitle = "Horizontal or vertical apps, folders, notifications & frequent items",
        defaultWFrac = 1f,
        defaultHDp = 240f,
        pickerSubtitle = "Horizontal/vertical folder contents, notifications, frequent & newly installed",
        pickerSearchKeywords = "items apps folders folder contents notifications frequent frecency most used recent newly installed favourites strip grid horizontal vertical dock"
    ),
    APP_DRAWER(
        defaultTitle = "App Drawer",
        subtitle = "Embedded searchable App Drawer with A–Z pad, sort & filter",
        defaultWFrac = 1f,
        defaultHDp = 480f,
        pickerSubtitle = "Embedded App Drawer with Search, A–Z pad, Sort, Filter & Views",
        pickerSearchKeywords = "app drawer all apps search az pad sort filter library folders embedded"
    ),
    DOCK(
        defaultTitle = "Dock",
        subtitle = "Customizable bar with Search (A–Z pad), App Drawer, Sort, Filter, Actions & Items",
        defaultWFrac = 1f,
        defaultHDp = 120f,
        pickerSubtitle = "Search (swipe up A–Z), Drawer, Sort, Filter, Actions & pinned apps",
        pickerSearchKeywords = "dock bar bottom search az pad app drawer sort filter menu actions shortcuts favourites"
    ),
    EMPTY(
        defaultTitle = "Empty Widget",
        subtitle = "Transparent spacer widget of any size with no background",
        defaultWFrac = 0.5f,
        defaultHDp = 120f,
        pickerSubtitle = "Freeform transparent spacer of any size with no background",
        pickerSearchKeywords = "empty blank spacer transparent invisible placeholder gap padding"
    );

    fun defaultFreeformBounds(yDp: Float = 0f): FreeformBounds = FreeformBounds(
        xFrac = 0f,
        yDp = yDp,
        wFrac = defaultWFrac,
        hDp = defaultHDp
    )
}
