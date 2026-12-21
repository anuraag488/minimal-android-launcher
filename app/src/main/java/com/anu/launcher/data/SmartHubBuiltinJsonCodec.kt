package com.anu.launcher.data

import com.anu.launcher.model.BuiltinWidgetConfig
import com.anu.launcher.model.BuiltinWidgetType
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HomePage
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.SmartHubBuiltinDefaults
import com.anu.launcher.model.SmartHubBuiltinWidget
import com.anu.launcher.model.SmartHubSectionKeys
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal data class LegacySmartHubBuiltinMigration(
    val builtins: List<SmartHubBuiltinWidget>,
    val pages: List<HomePage>,
    val settings: LauncherSettings
)

internal fun parseSmartHubBuiltinsJson(arr: JSONArray?): List<SmartHubBuiltinWidget> {
    if (arr == null) return emptyList()
    val seenIds = HashSet<String>()
    return buildList {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val type = BuiltinWidgetType.fromStorageKeyOrNull(obj.optString("type")) ?: continue
            val id = obj.optString("id").ifBlank { UUID.randomUUID().toString() }
            if (!seenIds.add(id)) continue
            val title = obj.optString("title").trim().ifEmpty { type.defaultTitle }
            val cfgObj = obj.optJSONObject("config")
            val config: BuiltinWidgetConfig = when (type) {
                BuiltinWidgetType.WEATHER_CALENDAR -> BuiltinWidgetConfig.WeatherCalendar(
                    showWeatherOverride = cfgObj?.optBooleanOrNull("showWeatherOverride"),
                    showCalendarOverride = cfgObj?.optBooleanOrNull("showCalendarOverride")
                )
                BuiltinWidgetType.NOTIFICATIONS -> BuiltinWidgetConfig.Notifications(
                    showHeaderOverride = cfgObj?.optBooleanOrNull("showHeaderOverride"),
                    groupNotificationsOverride = cfgObj?.optBooleanOrNull("groupNotificationsOverride"),
                    maxVisibleCountOverride = cfgObj?.optIntOrNull("maxVisibleCountOverride")?.coerceIn(
                        NotificationWidgetConfig.MIN_MAX_VISIBLE_COUNT,
                        NotificationWidgetConfig.MAX_MAX_VISIBLE_COUNT
                    ),
                    includePackagesOverride = cfgObj?.optStringListOrNull("includePackagesOverride"),
                    excludePackagesOverride = cfgObj?.optStringListOrNull("excludePackagesOverride")
                )
                BuiltinWidgetType.APP_DRAWER -> BuiltinWidgetConfig.AppDrawer(
                    heightDpOverride = cfgObj?.optIntOrNull("heightDpOverride")?.coerceIn(
                        NotificationWidgetConfig.MIN_SMART_HUB_DRAWER_HEIGHT_DP,
                        NotificationWidgetConfig.MAX_SMART_HUB_DRAWER_HEIGHT_DP
                    )
                )
            }
            add(
                SmartHubBuiltinWidget(
                    id = id,
                    type = type,
                    title = title,
                    enabled = obj.optBoolean("enabled", true),
                    showHeader = obj.optBoolean("showHeader", type != BuiltinWidgetType.WEATHER_CALENDAR),
                    pinnedAtTop = obj.optBoolean("pinnedAtTop", false),
                    autoCollapse = obj.optBoolean("autoCollapse", false),
                    config = config
                )
            )
        }
    }
}

internal fun smartHubBuiltinsToJson(builtins: List<SmartHubBuiltinWidget>): JSONArray {
    val arr = JSONArray()
    builtins.forEach { bw ->
        val cfgObj = JSONObject()
        when (val cfg = bw.config) {
            is BuiltinWidgetConfig.WeatherCalendar -> {
                if (cfg.showWeatherOverride != null) cfgObj.put("showWeatherOverride", cfg.showWeatherOverride)
                if (cfg.showCalendarOverride != null) cfgObj.put("showCalendarOverride", cfg.showCalendarOverride)
            }
            is BuiltinWidgetConfig.Notifications -> {
                if (cfg.showHeaderOverride != null) cfgObj.put("showHeaderOverride", cfg.showHeaderOverride)
                if (cfg.groupNotificationsOverride != null) cfgObj.put("groupNotificationsOverride", cfg.groupNotificationsOverride)
                if (cfg.maxVisibleCountOverride != null) cfgObj.put("maxVisibleCountOverride", cfg.maxVisibleCountOverride)
                if (cfg.includePackagesOverride != null) cfgObj.put("includePackagesOverride", JSONArray(cfg.includePackagesOverride))
                if (cfg.excludePackagesOverride != null) cfgObj.put("excludePackagesOverride", JSONArray(cfg.excludePackagesOverride))
            }
            is BuiltinWidgetConfig.AppDrawer -> {
                if (cfg.heightDpOverride != null) cfgObj.put("heightDpOverride", cfg.heightDpOverride)
            }
        }
        val obj = JSONObject().apply {
            put("id", bw.id)
            put("type", bw.type.storageKey)
            put("title", bw.title)
            put("enabled", bw.enabled)
            put("showHeader", bw.showHeader)
            if (bw.pinnedAtTop) put("pinnedAtTop", true)
            if (bw.autoCollapse) put("autoCollapse", true)
            if (cfgObj.length() > 0) put("config", cfgObj)
        }
        arr.put(obj)
    }
    return arr
}

/**
 * Lossless v5 -> v6 migration: materializes deletable [SmartHubBuiltinWidget] entities from
 * legacy boolean flags on [LauncherSettings] and per-hub overrides on [HomeItem.SmartHub].
 */
internal fun migrateLegacySmartHubBuiltins(
    pages: List<HomePage>,
    settings: LauncherSettings
): LegacySmartHubBuiltinMigration {
    val builtins = mutableListOf<SmartHubBuiltinWidget>()

    val globalWcId = if (settings.showWeatherCalendarInSmartHub) {
        SmartHubBuiltinDefaults.DEFAULT_WEATHER_CALENDAR_ID.also { id ->
            builtins.add(
                SmartHubBuiltinWidget(
                    id = id,
                    type = BuiltinWidgetType.WEATHER_CALENDAR,
                    title = BuiltinWidgetType.WEATHER_CALENDAR.defaultTitle,
                    enabled = true,
                    showHeader = false,
                    pinnedAtTop = settings.pinWeatherCalendarInSmartHub,
                    autoCollapse = false,
                    config = BuiltinWidgetConfig.WeatherCalendar()
                )
            )
        }
    } else {
        null
    }

    val globalNotifId = if (settings.showNotificationsInSmartHub) {
        SmartHubBuiltinDefaults.DEFAULT_NOTIFICATIONS_ID.also { id ->
            builtins.add(
                SmartHubBuiltinWidget(
                    id = id,
                    type = BuiltinWidgetType.NOTIFICATIONS,
                    title = BuiltinWidgetType.NOTIFICATIONS.defaultTitle,
                    enabled = true,
                    showHeader = settings.showNotificationsHeader,
                    pinnedAtTop = settings.pinNotificationsInSmartHub,
                    autoCollapse = settings.autoCollapseEmptyNotifications && settings.showNotificationsHeader,
                    config = BuiltinWidgetConfig.Notifications()
                )
            )
        }
    } else {
        null
    }

    val globalDrawerId = if (settings.showAppDrawerInSmartHub) {
        SmartHubBuiltinDefaults.DEFAULT_APP_DRAWER_ID.also { id ->
            builtins.add(
                SmartHubBuiltinWidget(
                    id = id,
                    type = BuiltinWidgetType.APP_DRAWER,
                    title = BuiltinWidgetType.APP_DRAWER.defaultTitle,
                    enabled = true,
                    showHeader = true,
                    pinnedAtTop = false,
                    autoCollapse = false,
                    config = BuiltinWidgetConfig.AppDrawer()
                )
            )
        }
    } else {
        null
    }

    fun remapSectionOrder(
        rawOrder: List<String>,
        wcId: String?,
        notifId: String?,
        drawerId: String?
    ): List<String> {
        if (rawOrder.isEmpty()) return emptyList()
        return rawOrder.mapNotNull { tok ->
            when (tok) {
                SmartHubSectionKeys.WEATHER_CALENDAR -> wcId?.let { SmartHubSectionKeys.forBuiltin(it) }
                SmartHubSectionKeys.NOTIFICATIONS -> notifId?.let { SmartHubSectionKeys.forBuiltin(it) }
                SmartHubSectionKeys.APP_DRAWER -> drawerId?.let { SmartHubSectionKeys.forBuiltin(it) }
                else -> tok
            }
        }.distinct()
    }

    val migratedPages = pages.map { page ->
        val hasHub = page.items.any { it is HomeItem.SmartHub }
        if (!hasHub) {
            page
        } else {
            page.copy(
                items = page.items.map { item ->
                    if (item !is HomeItem.SmartHub) {
                        item
                    } else if (item.enabledBuiltinIdsOverride != null) {
                        item
                    } else {
                        val hasCustomBuiltinSetup =
                            item.showWeatherCalendarOverride != null ||
                                item.pinWeatherCalendarOverride != null ||
                                item.showNotificationsOverride != null ||
                                item.pinNotificationsOverride != null ||
                                item.showHeaderOverride != null ||
                                item.groupNotificationsOverride != null ||
                                item.maxVisibleCountOverride != null ||
                                item.notificationIncludePackagesOverride != null ||
                                item.notificationExcludePackagesOverride != null ||
                                item.showAppDrawerOverride != null

                        if (!hasCustomBuiltinSetup) {
                            val nextOrder = item.sectionOrderOverride?.let { ord ->
                                remapSectionOrder(ord, globalWcId, globalNotifId, globalDrawerId)
                            }
                            if (nextOrder == item.sectionOrderOverride) item
                            else item.copy(sectionOrderOverride = nextOrder)
                        } else {
                            val hubBuiltinIds = mutableListOf<String>()
                            var hubWcId: String? = null
                            var hubNotifId: String? = null
                            var hubDrawerId: String? = null

                            val showWc = item.showWeatherCalendarOverride ?: settings.showWeatherCalendarInSmartHub
                            if (showWc) {
                                val needsDedicatedWc = globalWcId == null ||
                                    (item.pinWeatherCalendarOverride != null &&
                                        item.pinWeatherCalendarOverride != settings.pinWeatherCalendarInSmartHub)
                                hubWcId = if (!needsDedicatedWc && globalWcId != null) {
                                    globalWcId
                                } else {
                                    UUID.randomUUID().toString().also { newId ->
                                        builtins.add(
                                            SmartHubBuiltinWidget(
                                                id = newId,
                                                type = BuiltinWidgetType.WEATHER_CALENDAR,
                                                title = BuiltinWidgetType.WEATHER_CALENDAR.defaultTitle,
                                                enabled = false,
                                                showHeader = false,
                                                pinnedAtTop = item.pinWeatherCalendarOverride ?: settings.pinWeatherCalendarInSmartHub,
                                                autoCollapse = false,
                                                config = BuiltinWidgetConfig.WeatherCalendar()
                                            )
                                        )
                                    }
                                }
                                hubBuiltinIds.add(hubWcId)
                            }

                            val showNotif = item.showNotificationsOverride ?: settings.showNotificationsInSmartHub
                            if (showNotif) {
                                val hasNotifConfigOverride =
                                    (item.pinNotificationsOverride != null && item.pinNotificationsOverride != settings.pinNotificationsInSmartHub) ||
                                        (item.showHeaderOverride != null && item.showHeaderOverride != settings.showNotificationsHeader) ||
                                        item.groupNotificationsOverride != null ||
                                        item.maxVisibleCountOverride != null ||
                                        item.notificationIncludePackagesOverride != null ||
                                        item.notificationExcludePackagesOverride != null
                                hubNotifId = if (globalNotifId != null && !hasNotifConfigOverride) {
                                    globalNotifId
                                } else {
                                    UUID.randomUUID().toString().also { newId ->
                                        val effHeader = item.showHeaderOverride ?: settings.showNotificationsHeader
                                        builtins.add(
                                            SmartHubBuiltinWidget(
                                                id = newId,
                                                type = BuiltinWidgetType.NOTIFICATIONS,
                                                title = BuiltinWidgetType.NOTIFICATIONS.defaultTitle,
                                                enabled = false,
                                                showHeader = effHeader,
                                                pinnedAtTop = item.pinNotificationsOverride ?: settings.pinNotificationsInSmartHub,
                                                autoCollapse = settings.autoCollapseEmptyNotifications && effHeader,
                                                config = BuiltinWidgetConfig.Notifications(
                                                    showHeaderOverride = item.showHeaderOverride,
                                                    groupNotificationsOverride = item.groupNotificationsOverride,
                                                    maxVisibleCountOverride = item.maxVisibleCountOverride,
                                                    includePackagesOverride = item.notificationIncludePackagesOverride,
                                                    excludePackagesOverride = item.notificationExcludePackagesOverride
                                                )
                                            )
                                        )
                                    }
                                }
                                hubBuiltinIds.add(hubNotifId)
                            }

                            val showDrawer = item.showAppDrawerOverride ?: settings.showAppDrawerInSmartHub
                            if (showDrawer) {
                                hubDrawerId = globalDrawerId ?: UUID.randomUUID().toString().also { newId ->
                                    builtins.add(
                                        SmartHubBuiltinWidget(
                                            id = newId,
                                            type = BuiltinWidgetType.APP_DRAWER,
                                            title = BuiltinWidgetType.APP_DRAWER.defaultTitle,
                                            enabled = false,
                                            showHeader = true,
                                            pinnedAtTop = false,
                                            autoCollapse = false,
                                            config = BuiltinWidgetConfig.AppDrawer()
                                        )
                                    )
                                }
                                hubBuiltinIds.add(hubDrawerId)
                            }

                            val nextOrder = item.sectionOrderOverride?.let { ord ->
                                remapSectionOrder(ord, hubWcId, hubNotifId, hubDrawerId)
                            }
                            item.copy(
                                showWeatherCalendarOverride = null,
                                pinWeatherCalendarOverride = null,
                                showNotificationsOverride = null,
                                pinNotificationsOverride = null,
                                showHeaderOverride = null,
                                groupNotificationsOverride = null,
                                maxVisibleCountOverride = null,
                                notificationIncludePackagesOverride = null,
                                notificationExcludePackagesOverride = null,
                                showAppDrawerOverride = null,
                                enabledBuiltinIdsOverride = hubBuiltinIds.distinct(),
                                sectionOrderOverride = nextOrder
                            )
                        }
                    }
                }
            )
        }
    }

    val migratedSettings = if (settings.smartHubSectionOrder.isNotEmpty()) {
        settings.copy(
            smartHubSectionOrder = remapSectionOrder(
                settings.smartHubSectionOrder,
                globalWcId,
                globalNotifId,
                globalDrawerId
            )
        )
    } else {
        settings
    }

    return LegacySmartHubBuiltinMigration(
        builtins = builtins,
        pages = migratedPages,
        settings = migratedSettings
    )
}
