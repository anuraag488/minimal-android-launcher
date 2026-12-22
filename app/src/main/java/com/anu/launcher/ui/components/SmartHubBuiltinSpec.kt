package com.anu.launcher.ui.components

import com.anu.launcher.model.NotificationMediaDisplayMode

import com.anu.launcher.R
import com.anu.launcher.model.BuiltinHubFeed
import com.anu.launcher.model.BuiltinWidgetConfig
import com.anu.launcher.model.BuiltinWidgetType
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.SmartHubBuiltinDefaults
import com.anu.launcher.model.SmartHubBuiltinWidget

/**
 * Central plugin descriptor for every built-in Smart Hub widget type.
 * Adding a future built-in widget only requires implementing a [SmartHubBuiltinSpec]
 * and registering it in [SmartHubBuiltinRegistry].
 */
interface SmartHubBuiltinSpec {
    val type: BuiltinWidgetType
    val iconRes: Int
    val displayName: String get() = type.defaultTitle
    val description: String get() = type.subtitle
    val requiredFeeds: Set<BuiltinHubFeed> get() = type.requiredFeeds
    val supportsHeaderToggle: Boolean get() = true
    val supportsAutoCollapse: Boolean get() = false

    fun defaultConfig(): BuiltinWidgetConfig = SmartHubBuiltinDefaults.defaultConfigFor(type)

    fun summary(
        widget: SmartHubBuiltinWidget,
        settings: LauncherSettings
    ): String
}

private object WeatherCalendarBuiltinSpec : SmartHubBuiltinSpec {
    override val type: BuiltinWidgetType = BuiltinWidgetType.WEATHER_CALENDAR
    override val iconRes: Int = R.drawable.ic_weather
    override val supportsHeaderToggle: Boolean = false
    override val supportsAutoCollapse: Boolean = false

    override fun summary(widget: SmartHubBuiltinWidget, settings: LauncherSettings): String {
        val cfg = widget.config as? BuiltinWidgetConfig.WeatherCalendar ?: BuiltinWidgetConfig.WeatherCalendar()
        val showW = cfg.showWeatherOverride ?: settings.showWeatherInSmartHub
        val showC = cfg.showCalendarOverride ?: settings.showCalendarInSmartHub
        return buildList {
            add("Built-in")
            if (showW) add(if (settings.weatherUseFahrenheit) "Weather (°F)" else "Weather (°C)")
            if (showC) add("Calendar (${settings.calendarEventCount})")
            if (!showW && !showC) add("Hidden content")
            if (widget.pinnedAtTop) add("Pinned")
        }.joinToString(" • ")
    }
}

private object NotificationsBuiltinSpec : SmartHubBuiltinSpec {
    override val type: BuiltinWidgetType = BuiltinWidgetType.NOTIFICATIONS
    override val iconRes: Int = R.drawable.ic_notifications
    override val supportsHeaderToggle: Boolean = true
    override val supportsAutoCollapse: Boolean = true

    override fun summary(widget: SmartHubBuiltinWidget, settings: LauncherSettings): String {
        val cfg = widget.config as? BuiltinWidgetConfig.Notifications ?: BuiltinWidgetConfig.Notifications()
        val includeCount = (cfg.includePackagesOverride ?: settings.notificationIncludePackages).size
        val excludeCount = (cfg.excludePackagesOverride ?: settings.notificationExcludePackages).size
        val grouped = cfg.groupNotificationsOverride ?: settings.groupNotificationsByApp
        val maxVis = cfg.maxVisibleCountOverride ?: settings.notificationMaxVisibleCount
        return buildList {
            add("Built-in")
            if (widget.pinnedAtTop) add("Pinned")
            if (widget.autoCollapse && widget.showHeader) add("Auto-collapse")
            if (grouped) add("Grouped")
            if (maxVis > 0) add("Max $maxVis")
            if (includeCount > 0) add("Only $includeCount app${if (includeCount == 1) "" else "s"}")
            if (excludeCount > 0) add("$excludeCount excluded")
            when (cfg.mediaDisplayMode) {
                NotificationMediaDisplayMode.ALWAYS_HIDE -> add("No media")
                NotificationMediaDisplayMode.ALWAYS_SHOW -> add("Always media")
                NotificationMediaDisplayMode.AUTO -> Unit
            }
            if (size == 1) add("Tap to configure")
        }.joinToString(" • ")
    }
}

private object AppDrawerBuiltinSpec : SmartHubBuiltinSpec {
    override val type: BuiltinWidgetType = BuiltinWidgetType.APP_DRAWER
    override val iconRes: Int = R.drawable.ic_apps
    override val supportsHeaderToggle: Boolean = true
    override val supportsAutoCollapse: Boolean = true

    override fun summary(widget: SmartHubBuiltinWidget, settings: LauncherSettings): String {
        val cfg = widget.config as? BuiltinWidgetConfig.AppDrawer ?: BuiltinWidgetConfig.AppDrawer()
        val heightDp = (cfg.heightDpOverride ?: settings.smartHubAppDrawerHeightDp).coerceIn(
            NotificationWidgetConfig.MIN_SMART_HUB_DRAWER_HEIGHT_DP,
            NotificationWidgetConfig.MAX_SMART_HUB_DRAWER_HEIGHT_DP
        )
        return buildList {
            add("Built-in")
            add("Height ${heightDp}dp")
            if (widget.pinnedAtTop) add("Pinned")
            if (widget.autoCollapse && widget.showHeader) add("Auto-collapse")
        }.joinToString(" • ")
    }
}

private object MediaPlayerBuiltinSpec : SmartHubBuiltinSpec {
    override val type: BuiltinWidgetType = BuiltinWidgetType.MEDIA_PLAYER
    override val iconRes: Int = R.drawable.ic_media_play
    override val supportsHeaderToggle: Boolean = true
    override val supportsAutoCollapse: Boolean = false

    override fun summary(widget: SmartHubBuiltinWidget, settings: LauncherSettings): String {
        val cfg = widget.config as? BuiltinWidgetConfig.MediaPlayer ?: BuiltinWidgetConfig.MediaPlayer()
        return buildList {
            add("Dynamic")
            add(if (cfg.showWhenIdle) "Always shown" else "Auto-hides when idle")
            if (widget.pinnedAtTop) add("Pinned")
        }.joinToString(" • ")
    }
}

object SmartHubBuiltinRegistry {
    val all: List<SmartHubBuiltinSpec> = listOf(
        WeatherCalendarBuiltinSpec,
        MediaPlayerBuiltinSpec,
        NotificationsBuiltinSpec,
        AppDrawerBuiltinSpec
    )

    private val byType: Map<BuiltinWidgetType, SmartHubBuiltinSpec> = all.associateBy { it.type }

    operator fun get(type: BuiltinWidgetType): SmartHubBuiltinSpec =
        byType[type] ?: error("No SmartHubBuiltinSpec registered for $type")
}
