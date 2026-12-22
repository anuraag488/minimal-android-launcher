package com.anu.launcher.data

import com.anu.launcher.model.NotificationMediaDisplayMode

import com.anu.launcher.model.BuiltinWidgetConfig
import com.anu.launcher.model.BuiltinWidgetType
import com.anu.launcher.model.DrawerAzRailPosition
import com.anu.launcher.model.DrawerLayoutStyle
import com.anu.launcher.model.DrawerSearchBarPosition
import com.anu.launcher.model.DrawerSectionOption
import com.anu.launcher.model.HomeGridConfig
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

internal fun parseBuiltinWidgetConfigJson(
    type: BuiltinWidgetType,
    cfgObj: JSONObject?
): BuiltinWidgetConfig = when (type) {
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
        excludePackagesOverride = cfgObj?.optStringListOrNull("excludePackagesOverride"),
        mediaDisplayMode = NotificationMediaDisplayMode.fromStorageKey(cfgObj?.optStringOrNull("mediaDisplayMode"))
    )
    BuiltinWidgetType.APP_DRAWER -> BuiltinWidgetConfig.AppDrawer(
        heightDpOverride = cfgObj?.optIntOrNull("heightDpOverride")?.coerceIn(
            NotificationWidgetConfig.MIN_SMART_HUB_DRAWER_HEIGHT_DP,
            NotificationWidgetConfig.MAX_SMART_HUB_DRAWER_HEIGHT_DP
        ),
        layoutStyleOverride = cfgObj?.optStringOrNull("layoutStyleOverride")
            ?.let { DrawerLayoutStyle.fromStorageKey(it) },
        columnsOverride = cfgObj?.optIntOrNull("columnsOverride")
            ?.coerceIn(HomeGridConfig.MIN_DRAWER_COLUMNS, HomeGridConfig.MAX_DRAWER_COLUMNS),
        searchBarPositionOverride = cfgObj?.optStringOrNull("searchBarPositionOverride")
            ?.let { DrawerSearchBarPosition.fromStorageKey(it) },
        showBottomBarOverride = cfgObj?.optBooleanOrNull("showBottomBarOverride"),
        showSectionsOverride = cfgObj?.optBooleanOrNull("showSectionsOverride"),
        hiddenSectionsOverride = cfgObj?.optStringListOrNull("hiddenSectionsOverride")
            ?.mapNotNullTo(linkedSetOf()) { DrawerSectionOption.fromStorageKeyOrNull(it) },
        hideHomeAppsOverride = cfgObj?.optBooleanOrNull("hideHomeAppsOverride"),
        azRailPositionOverride = cfgObj?.optStringOrNull("azRailPositionOverride")
            ?.let { DrawerAzRailPosition.fromStorageKey(it) }
    )
    BuiltinWidgetType.MEDIA_PLAYER -> BuiltinWidgetConfig.MediaPlayer(
        showWhenIdle = cfgObj?.optBoolean("showWhenIdle", false) ?: false
    )
}

internal fun builtinWidgetConfigToJson(config: BuiltinWidgetConfig): JSONObject {
    val cfgObj = JSONObject()
    when (config) {
        is BuiltinWidgetConfig.WeatherCalendar -> {
            if (config.showWeatherOverride != null) cfgObj.put("showWeatherOverride", config.showWeatherOverride)
            if (config.showCalendarOverride != null) cfgObj.put("showCalendarOverride", config.showCalendarOverride)
        }
        is BuiltinWidgetConfig.Notifications -> {
            if (config.showHeaderOverride != null) cfgObj.put("showHeaderOverride", config.showHeaderOverride)
            if (config.groupNotificationsOverride != null) cfgObj.put("groupNotificationsOverride", config.groupNotificationsOverride)
            if (config.maxVisibleCountOverride != null) cfgObj.put("maxVisibleCountOverride", config.maxVisibleCountOverride)
            if (config.includePackagesOverride != null) cfgObj.put("includePackagesOverride", JSONArray(config.includePackagesOverride))
            if (config.excludePackagesOverride != null) cfgObj.put("excludePackagesOverride", JSONArray(config.excludePackagesOverride))
            if (config.mediaDisplayMode != NotificationMediaDisplayMode.AUTO) {
                cfgObj.put("mediaDisplayMode", config.mediaDisplayMode.storageKey)
            }
        }
        is BuiltinWidgetConfig.AppDrawer -> {
            if (config.heightDpOverride != null) cfgObj.put("heightDpOverride", config.heightDpOverride)
            if (config.layoutStyleOverride != null) cfgObj.put("layoutStyleOverride", config.layoutStyleOverride.storageKey)
            if (config.columnsOverride != null) cfgObj.put("columnsOverride", config.columnsOverride)
            if (config.searchBarPositionOverride != null) cfgObj.put("searchBarPositionOverride", config.searchBarPositionOverride.storageKey)
            if (config.showBottomBarOverride != null) cfgObj.put("showBottomBarOverride", config.showBottomBarOverride)
            if (config.showSectionsOverride != null) cfgObj.put("showSectionsOverride", config.showSectionsOverride)
            if (config.hiddenSectionsOverride != null) {
                cfgObj.put("hiddenSectionsOverride", JSONArray(config.hiddenSectionsOverride.map { it.storageKey }))
            }
            if (config.hideHomeAppsOverride != null) cfgObj.put("hideHomeAppsOverride", config.hideHomeAppsOverride)
            if (config.azRailPositionOverride != null) cfgObj.put("azRailPositionOverride", config.azRailPositionOverride.storageKey)
        }
        is BuiltinWidgetConfig.MediaPlayer -> {
            if (config.showWhenIdle) cfgObj.put("showWhenIdle", true)
        }
    }
    return cfgObj
}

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
            add(
                SmartHubBuiltinWidget(
                    id = id,
                    type = type,
                    title = title,
                    enabled = obj.optBoolean("enabled", true),
                    showHeader = obj.optBoolean("showHeader", type != BuiltinWidgetType.WEATHER_CALENDAR && type != BuiltinWidgetType.MEDIA_PLAYER),
                    pinnedAtTop = obj.optBoolean("pinnedAtTop", false),
                    autoCollapse = obj.optBoolean("autoCollapse", false),
                    config = parseBuiltinWidgetConfigJson(type, obj.optJSONObject("config"))
                )
            )
        }
    }
}

internal fun smartHubBuiltinsToJson(builtins: List<SmartHubBuiltinWidget>): JSONArray {
    val arr = JSONArray()
    builtins.forEach { bw ->
        val cfgObj = builtinWidgetConfigToJson(bw.config)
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
    settings: LauncherSettings,
    legacySettingsObj: JSONObject? = null,
    legacyPagesArray: JSONArray? = null
): LegacySmartHubBuiltinMigration {
    val builtins = mutableListOf<SmartHubBuiltinWidget>()

    val legacyShowWc = legacySettingsObj?.optBoolean("showWeatherCalendarInSmartHub", true) ?: true
    val legacyPinWc = legacySettingsObj?.optBoolean("pinWeatherCalendarInSmartHub", false) ?: false
    val legacyShowNotif = legacySettingsObj?.optBoolean("showNotificationsInSmartHub", true) ?: true
    val legacyPinNotif = legacySettingsObj?.optBoolean("pinNotificationsInSmartHub", false) ?: false
    val legacyShowDrawer = legacySettingsObj?.optBoolean("showAppDrawerInSmartHub", false) ?: false

    val globalWcId = if (legacyShowWc) {
        SmartHubBuiltinDefaults.DEFAULT_WEATHER_CALENDAR_ID.also { id ->
            builtins.add(
                SmartHubBuiltinWidget(
                    id = id,
                    type = BuiltinWidgetType.WEATHER_CALENDAR,
                    title = BuiltinWidgetType.WEATHER_CALENDAR.defaultTitle,
                    enabled = true,
                    showHeader = false,
                    pinnedAtTop = legacyPinWc,
                    autoCollapse = false,
                    config = BuiltinWidgetConfig.WeatherCalendar()
                )
            )
        }
    } else {
        null
    }

    val globalNotifId = if (legacyShowNotif) {
        SmartHubBuiltinDefaults.DEFAULT_NOTIFICATIONS_ID.also { id ->
            builtins.add(
                SmartHubBuiltinWidget(
                    id = id,
                    type = BuiltinWidgetType.NOTIFICATIONS,
                    title = BuiltinWidgetType.NOTIFICATIONS.defaultTitle,
                    enabled = true,
                    showHeader = settings.showNotificationsHeader,
                    pinnedAtTop = legacyPinNotif,
                    autoCollapse = settings.autoCollapseEmptyNotifications && settings.showNotificationsHeader,
                    config = BuiltinWidgetConfig.Notifications()
                )
            )
        }
    } else {
        null
    }

    val globalDrawerId = if (legacyShowDrawer) {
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

    val legacyHubJsonById = HashMap<String, JSONObject>()
    if (legacyPagesArray != null) {
        for (p in 0 until legacyPagesArray.length()) {
            val itemsArr = legacyPagesArray.optJSONObject(p)?.optJSONArray("items") ?: continue
            for (i in 0 until itemsArr.length()) {
                val obj = itemsArr.optJSONObject(i) ?: continue
                if (obj.optString("type") == "smart_hub") {
                    val hubId = obj.optString("id")
                    if (hubId.isNotBlank()) legacyHubJsonById[hubId] = obj
                }
            }
        }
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
                    if (item !is HomeItem.SmartHub || item.enabledBuiltinIdsOverride != null) {
                        item
                    } else {
                        val hubObj = legacyHubJsonById[item.id]
                        val showWcOv = hubObj?.optBooleanOrNull("showWeatherCalendarOverride")
                        val pinWcOv = hubObj?.optBooleanOrNull("pinWeatherCalendarOverride")
                        val showNotifOv = hubObj?.optBooleanOrNull("showNotificationsOverride")
                        val pinNotifOv = hubObj?.optBooleanOrNull("pinNotificationsOverride")
                        val showHeaderOv = hubObj?.optBooleanOrNull("showHeaderOverride")
                        val groupNotifOv = hubObj?.optBooleanOrNull("groupNotificationsOverride")
                        val maxVisOv = hubObj?.optIntOrNull("maxVisibleCountOverride")?.coerceIn(
                            NotificationWidgetConfig.MIN_MAX_VISIBLE_COUNT,
                            NotificationWidgetConfig.MAX_MAX_VISIBLE_COUNT
                        )
                        val includePkgsOv = hubObj?.optStringListOrNull("notificationIncludePackagesOverride")
                        val excludePkgsOv = hubObj?.optStringListOrNull("notificationExcludePackagesOverride")
                        val showDrawerOv = hubObj?.optBooleanOrNull("showAppDrawerOverride")

                        val hasCustomBuiltinSetup =
                            showWcOv != null || pinWcOv != null ||
                                showNotifOv != null || pinNotifOv != null ||
                                showHeaderOv != null || groupNotifOv != null ||
                                maxVisOv != null || includePkgsOv != null ||
                                excludePkgsOv != null || showDrawerOv != null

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

                            val showWc = showWcOv ?: legacyShowWc
                            if (showWc) {
                                val needsDedicatedWc = globalWcId == null ||
                                    (pinWcOv != null && pinWcOv != legacyPinWc)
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
                                                pinnedAtTop = pinWcOv ?: legacyPinWc,
                                                autoCollapse = false,
                                                config = BuiltinWidgetConfig.WeatherCalendar()
                                            )
                                        )
                                    }
                                }
                                hubBuiltinIds.add(hubWcId)
                            }

                            val showNotif = showNotifOv ?: legacyShowNotif
                            if (showNotif) {
                                val hasNotifConfigOverride =
                                    (pinNotifOv != null && pinNotifOv != legacyPinNotif) ||
                                        (showHeaderOv != null && showHeaderOv != settings.showNotificationsHeader) ||
                                        groupNotifOv != null ||
                                        maxVisOv != null ||
                                        includePkgsOv != null ||
                                        excludePkgsOv != null
                                hubNotifId = if (globalNotifId != null && !hasNotifConfigOverride) {
                                    globalNotifId
                                } else {
                                    UUID.randomUUID().toString().also { newId ->
                                        val effHeader = showHeaderOv ?: settings.showNotificationsHeader
                                        builtins.add(
                                            SmartHubBuiltinWidget(
                                                id = newId,
                                                type = BuiltinWidgetType.NOTIFICATIONS,
                                                title = BuiltinWidgetType.NOTIFICATIONS.defaultTitle,
                                                enabled = false,
                                                showHeader = effHeader,
                                                pinnedAtTop = pinNotifOv ?: legacyPinNotif,
                                                autoCollapse = settings.autoCollapseEmptyNotifications && effHeader,
                                                config = BuiltinWidgetConfig.Notifications(
                                                    showHeaderOverride = showHeaderOv,
                                                    groupNotificationsOverride = groupNotifOv,
                                                    maxVisibleCountOverride = maxVisOv,
                                                    includePackagesOverride = includePkgsOv,
                                                    excludePackagesOverride = excludePkgsOv
                                                )
                                            )
                                        )
                                    }
                                }
                                hubBuiltinIds.add(hubNotifId)
                            }

                            val showDrawer = showDrawerOv ?: legacyShowDrawer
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
