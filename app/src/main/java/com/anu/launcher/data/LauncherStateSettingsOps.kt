package com.anu.launcher.data

import android.appwidget.AppWidgetManager
import com.anu.launcher.model.AppUsageStats
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.DrawerPinnedItemKeys
import com.anu.launcher.model.DrawerHiddenItemKeys
import com.anu.launcher.model.DrawerAzRailPosition
import com.anu.launcher.model.DrawerLayoutStyle
import com.anu.launcher.model.DrawerControlBarButton
import com.anu.launcher.model.DrawerSearchBarPosition
import com.anu.launcher.model.DrawerSectionOption
import com.anu.launcher.model.HomeGestureAction
import com.anu.launcher.model.HomeGestureSlot
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HomePage
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.MostUsedKeys
import com.anu.launcher.model.NotificationCardItemContainer
import com.anu.launcher.model.FloatingSearchExtraButton
import com.anu.launcher.model.NotificationRule
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.RecentSearchConfig
import com.anu.launcher.model.RecentSearchItem
import com.anu.launcher.model.WeatherConfig
import com.anu.launcher.model.WeatherProviderOption
import java.util.UUID
import com.anu.launcher.model.BadgeCornerPosition
import com.anu.launcher.model.IconBadgeConfig
import com.anu.launcher.model.IconBadgeType
import com.anu.launcher.model.SmartHubSectionKeys

private fun prependRecentUsedItem(
    current: List<RecentSearchItem>,
    entry: RecentSearchItem
): List<RecentSearchItem> =
    (listOf(entry) + current.filterNot { it.id == entry.id })
        .take(RecentSearchConfig.STORAGE_MAX_ITEMS)

private fun incrementUsageStat(
    current: Map<String, AppUsageStats>,
    usageKey: String,
    nowMillis: Long
): Map<String, AppUsageStats> {
    val existing = current[usageKey]
    val decayedScore = existing?.effectiveScore(nowMillis) ?: 0.0
    val nextStats = AppUsageStats(
        score = decayedScore + 1.0,
        lastLaunchMillis = nowMillis,
        totalLaunches = (existing?.totalLaunches ?: 0) + 1
    )
    return current + (usageKey to nextStats)
}

internal fun LauncherStateHolder.setNotificationIncludePackagesImpl(packages: List<String>) {
    val clean = packages.filter { it.isNotBlank() }.distinct()
    update { current ->
        val nextExclude = current.settings.notificationExcludePackages.filterNot { it in clean }
        current.copy(
            settings = current.settings.copy(
                notificationIncludePackages = clean,
                notificationExcludePackages = nextExclude
            )
        )
    }
}

internal fun LauncherStateHolder.setNotificationExcludePackagesImpl(packages: List<String>) {
    val clean = packages.filter { it.isNotBlank() }.distinct()
    update { current ->
        val nextInclude = current.settings.notificationIncludePackages.filterNot { it in clean }
        current.copy(
            settings = current.settings.copy(
                notificationExcludePackages = clean,
                notificationIncludePackages = nextInclude
            )
        )
    }
}

internal fun LauncherStateHolder.resetNotificationElementTextSizesImpl() {
    updateSettings {
        copy(
            notificationHeaderTextScalePercent = NotificationWidgetConfig.DEFAULT_ELEMENT_TEXT_SCALE_PERCENT,
            notificationTitleTextScalePercent = NotificationWidgetConfig.DEFAULT_ELEMENT_TEXT_SCALE_PERCENT,
            notificationBodyTextScalePercent = NotificationWidgetConfig.DEFAULT_ELEMENT_TEXT_SCALE_PERCENT
        )
    }
}

internal fun LauncherStateHolder.resetNotificationElementImageSizesImpl() {
    updateSettings {
        copy(
            notificationAppIconScalePercent = NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT,
            notificationThumbScalePercent = NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT,
            notificationBigPictureScalePercent = NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT,
            notificationChatPhotoScalePercent = NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT
        )
    }
}

internal fun LauncherStateHolder.addOrUpdateNotificationRuleImpl(rule: NotificationRule) {
    update { current ->
        val exists = current.notificationRules.any { it.id == rule.id }
        val next = if (exists) {
            current.notificationRules.map { if (it.id == rule.id) rule else it }
        } else {
            current.notificationRules + rule
        }
        current.copy(notificationRules = next)
    }
}

internal fun LauncherStateHolder.toggleNotificationRuleEnabledImpl(ruleId: String, enabled: Boolean) {
    update { current ->
        current.copy(
            notificationRules = current.notificationRules.map {
                if (it.id == ruleId) it.copy(enabled = enabled) else it
            }
        )
    }
}

internal fun LauncherStateHolder.deleteNotificationRuleImpl(ruleId: String) {
    update { current ->
        current.copy(
            notificationRules = current.notificationRules.filterNot { it.id == ruleId }
        )
    }
}

internal fun LauncherStateHolder.moveFloatingSearchButtonOrderImpl(button: FloatingSearchExtraButton, delta: Int) {
    update { current ->
        val list = FloatingSearchExtraButton.sanitizeOrder(current.settings.floatingSearchButtonOrder).toMutableList()
        val idx = list.indexOf(button)
        if (idx < 0) return@update current
        val target = (idx + delta).coerceIn(0, list.lastIndex)
        if (target == idx) return@update current
        list.add(target, list.removeAt(idx))
        current.copy(settings = current.settings.copy(floatingSearchButtonOrder = list))
    }
}

internal fun LauncherStateHolder.updateNotificationCardImpl(
    itemId: String,
    transform: (HomeItem.NotificationCard) -> HomeItem.NotificationCard
) {
    update { current ->
        val nextPages = current.pages.map { page ->
            page.copy(
                items = page.items.map { item ->
                    if (item is HomeItem.NotificationCard && item.id == itemId) {
                        val next = transform(item)
                        next.copy(
                            enabledContainerIdsOverride = next.enabledContainerIdsOverride?.distinct(),
                            enabledHubWidgetIdsOverride = next.enabledHubWidgetIdsOverride?.distinct(),
                            sectionOrderOverride = next.sectionOrderOverride?.distinct(),
                            notificationIncludePackagesOverride = next.notificationIncludePackagesOverride?.distinct(),
                            notificationExcludePackagesOverride = next.notificationExcludePackagesOverride?.distinct(),
                            maxVisibleCountOverride = next.maxVisibleCountOverride?.coerceIn(
                                NotificationWidgetConfig.MIN_MAX_VISIBLE_COUNT,
                                NotificationWidgetConfig.MAX_MAX_VISIBLE_COUNT
                            )
                        )
                    } else {
                        item
                    }
                }
            )
        }
        current.copy(pages = nextPages)
    }
}

internal fun LauncherStateHolder.pruneOrphanedDisabledHubSectionsImpl(
    current: LauncherState,
    candidateContainerIds: Set<String>,
    candidateWidgetIds: Set<String>
): LauncherState {
    if (candidateContainerIds.isEmpty() && candidateWidgetIds.isEmpty()) return current
    val remainingHubs = current.pages
        .asSequence()
        .flatMap { it.items.asSequence() }
        .filterIsInstance<HomeItem.NotificationCard>()
        .toList()

    val orphanContainerIds = if (candidateContainerIds.isEmpty()) {
        emptySet()
    } else {
        current.notificationCardContainers
            .asSequence()
            .filter { c ->
                c.id in candidateContainerIds &&
                    !c.enabled &&
                    remainingHubs.none { hub -> hub.enabledContainerIdsOverride?.contains(c.id) == true }
            }
            .map { it.id }
            .toSet()
    }
    val orphanWidgets = if (candidateWidgetIds.isEmpty()) {
        emptyList()
    } else {
        current.smartHubWidgets.filter { hw ->
            hw.id in candidateWidgetIds &&
                !hw.enabled &&
                remainingHubs.none { hub -> hub.enabledHubWidgetIdsOverride?.contains(hw.id) == true }
        }
    }
    val orphanWidgetIds = orphanWidgets.mapTo(HashSet()) { it.id }
    if (orphanContainerIds.isEmpty() && orphanWidgetIds.isEmpty()) return current

    orphanWidgets.forEach { hw ->
        hw.slots.forEach { slot -> safeDeleteWidgetId(slot.appWidgetId) }
    }
    val removedTokens = buildSet {
        orphanContainerIds.forEach { add(SmartHubSectionKeys.forContainer(it)) }
        orphanWidgetIds.forEach { add(SmartHubSectionKeys.forWidget(it)) }
    }
    val removedShortcutIds = buildList {
        current.notificationCardContainers
            .filter { it.id in orphanContainerIds }
            .forEach { c ->
                c.manualItemTokens.forEach { tok ->
                    if (tok.startsWith("shortcut:")) add(tok.removePrefix("shortcut:"))
                }
            }
        orphanWidgets.forEach { hw ->
            hw.canvasIcons.forEach { ic ->
                if (ic.token.startsWith("shortcut:")) add(ic.token.removePrefix("shortcut:"))
            }
        }
    }.distinct()

    val nextContainers = if (orphanContainerIds.isEmpty()) {
        current.notificationCardContainers
    } else {
        current.notificationCardContainers
            .filterNot { it.id in orphanContainerIds }
            .map { c ->
                if (c.excludedContainerIds.any { it in orphanContainerIds }) {
                    c.copy(excludedContainerIds = c.excludedContainerIds.filterNot { it in orphanContainerIds })
                } else {
                    c
                }
            }
    }
    val nextWidgets = if (orphanWidgetIds.isEmpty()) {
        current.smartHubWidgets
    } else {
        current.smartHubWidgets.filterNot { it.id in orphanWidgetIds }
    }
    val nextGlobalOrder = current.settings.smartHubSectionOrder.filterNot { it in removedTokens }
    val nextPages = current.pages.map { page ->
        val needsCleanup = page.items.any {
            it is HomeItem.NotificationCard && (
                it.enabledContainerIdsOverride?.any { id -> id in orphanContainerIds } == true ||
                    it.enabledHubWidgetIdsOverride?.any { id -> id in orphanWidgetIds } == true ||
                    it.sectionOrderOverride?.any { tok -> tok in removedTokens } == true
                )
        }
        if (!needsCleanup) {
            page
        } else {
            page.copy(
                items = page.items.map { item ->
                    if (item is HomeItem.NotificationCard) {
                        item.copy(
                            enabledContainerIdsOverride = item.enabledContainerIdsOverride?.filterNot { it in orphanContainerIds },
                            enabledHubWidgetIdsOverride = item.enabledHubWidgetIdsOverride?.filterNot { it in orphanWidgetIds },
                            sectionOrderOverride = item.sectionOrderOverride?.filterNot { it in removedTokens }
                        )
                    } else {
                        item
                    }
                }
            )
        }
    }
    val cleaned = current.copy(
        pages = nextPages,
        notificationCardContainers = nextContainers,
        smartHubWidgets = nextWidgets,
        settings = current.settings.copy(smartHubSectionOrder = nextGlobalOrder)
    )
    return pruneOrphanShortcutStats(cleaned, removedShortcutIds)
}

internal fun LauncherStateHolder.updateWeatherCalendarWidgetOverridesImpl(
    itemId: String,
    showWeatherOverride: Boolean?,
    showCalendarOverride: Boolean?
) {
    update { current ->
        val nextPages = current.pages.map { page ->
            page.copy(
                items = page.items.map { item ->
                    if (item is HomeItem.WeatherCalendarWidget && item.id == itemId) {
                        item.copy(
                            showWeatherOverride = showWeatherOverride,
                            showCalendarOverride = showCalendarOverride
                        )
                    } else {
                        item
                    }
                }
            )
        }
        current.copy(pages = nextPages)
    }
}

internal fun LauncherStateHolder.updateNotificationsWidgetOverridesImpl(
    itemId: String,
    showCardHeaderOverride: Boolean?,
    hideCardBackgroundOverride: Boolean?,
    notificationIncludePackagesOverride: List<String>?,
    notificationExcludePackagesOverride: List<String>?,
    groupNotificationsOverride: Boolean?,
    maxVisibleCountOverride: Int?) {
    val clampedMax = maxVisibleCountOverride?.coerceIn(
        NotificationWidgetConfig.MIN_MAX_VISIBLE_COUNT,
        NotificationWidgetConfig.MAX_MAX_VISIBLE_COUNT
    )
    update { current ->
        val nextPages = current.pages.map { page ->
            page.copy(
                items = page.items.map { item ->
                    if (item is HomeItem.NotificationsWidget && item.id == itemId) {
                        item.copy(
                            showCardHeaderOverride = showCardHeaderOverride,
                            hideCardBackgroundOverride = hideCardBackgroundOverride,
                            notificationIncludePackagesOverride = notificationIncludePackagesOverride?.distinct(),
                            notificationExcludePackagesOverride = notificationExcludePackagesOverride?.distinct(),
                            groupNotificationsOverride = groupNotificationsOverride,
                            maxVisibleCountOverride = clampedMax
                        )
                    } else {
                        item
                    }
                }
            )
        }
        current.copy(pages = nextPages)
    }
}

internal fun LauncherStateHolder.updateAppDrawerWidgetOverridesImpl(
    itemId: String,
    layoutStyleOverride: DrawerLayoutStyle?,
    columnsOverride: Int?,
    searchBarPositionOverride: DrawerSearchBarPosition?,
    showBottomBarOverride: Boolean?,
    showSectionsOverride: Boolean?,
    hiddenSectionsOverride: Set<DrawerSectionOption>?,
    hideHomeAppsOverride: Boolean?,
    azRailPositionOverride: DrawerAzRailPosition?
) {
    val clampedCols = columnsOverride?.coerceIn(
        HomeGridConfig.MIN_DRAWER_COLUMNS,
        HomeGridConfig.MAX_DRAWER_COLUMNS
    )
    update { current ->
        val nextPages = current.pages.map { page ->
            page.copy(
                items = page.items.map { item ->
                    if (item is HomeItem.AppDrawerWidget && item.id == itemId) {
                        item.copy(
                            layoutStyleOverride = layoutStyleOverride,
                            columnsOverride = clampedCols,
                            searchBarPositionOverride = searchBarPositionOverride,
                            showBottomBarOverride = showBottomBarOverride,
                            showSectionsOverride = showSectionsOverride,
                            hiddenSectionsOverride = hiddenSectionsOverride,
                            hideHomeAppsOverride = hideHomeAppsOverride,
                            azRailPositionOverride = azRailPositionOverride
                        )
                    } else {
                        item
                    }
                }
            )
        }
        current.copy(pages = nextPages)
    }
}

internal fun LauncherStateHolder.addOrUpdateNotificationCardContainerImpl(container: NotificationCardItemContainer) {
    update { current ->
        val exists = current.notificationCardContainers.any { it.id == container.id }
        val next = if (exists) {
            current.notificationCardContainers.map { if (it.id == container.id) container else it }
        } else {
            current.notificationCardContainers + container
        }
        val nextOrder = if (current.settings.smartHubSectionOrder.isNotEmpty()) {
            SmartHubSectionKeys.sanitizeOrder(
                rawOrder = current.settings.smartHubSectionOrder,
                containerIds = next.map { it.id },
                widgetIds = current.smartHubWidgets.map { it.id }
            )
        } else {
            current.settings.smartHubSectionOrder
        }
        current.copy(
            notificationCardContainers = next,
            settings = current.settings.copy(smartHubSectionOrder = nextOrder)
        )
    }
}

internal fun LauncherStateHolder.toggleNotificationCardContainerEnabledImpl(containerId: String, enabled: Boolean) {
    update { current ->
        current.copy(
            notificationCardContainers = current.notificationCardContainers.map {
                if (it.id == containerId) it.copy(enabled = enabled) else it
            }
        )
    }
}

internal fun LauncherStateHolder.deleteNotificationCardContainerImpl(containerId: String) {
    update { current ->
        val nextContainers = current.notificationCardContainers
            .filterNot { it.id == containerId }
            .map { c ->
                if (containerId in c.excludedContainerIds) {
                    c.copy(excludedContainerIds = c.excludedContainerIds.filterNot { it == containerId })
                } else {
                    c
                }
            }
        val token = SmartHubSectionKeys.forContainer(containerId)
        val nextOrder = current.settings.smartHubSectionOrder.filterNot { it == token }
        val nextPages = current.pages.map { page ->
            val needsCleanup = page.items.any {
                it is HomeItem.NotificationCard && (
                    it.enabledContainerIdsOverride?.contains(containerId) == true ||
                        it.sectionOrderOverride?.contains(token) == true
                    )
            }
            if (!needsCleanup) {
                page
            } else {
                page.copy(
                    items = page.items.map { item ->
                        if (item is HomeItem.NotificationCard) {
                            item.copy(
                                enabledContainerIdsOverride = item.enabledContainerIdsOverride?.filterNot { it == containerId },
                                sectionOrderOverride = item.sectionOrderOverride?.filterNot { it == token }
                            )
                        } else {
                            item
                        }
                    }
                )
            }
        }
        val removedShortcutIds = current.notificationCardContainers
            .firstOrNull { it.id == containerId }
            ?.manualItemTokens
            ?.mapNotNull { tok -> tok.takeIf { it.startsWith("shortcut:") }?.removePrefix("shortcut:") }
            .orEmpty()
        val updated = current.copy(
            pages = nextPages,
            notificationCardContainers = nextContainers,
            settings = current.settings.copy(smartHubSectionOrder = nextOrder)
        )
        pruneOrphanShortcutStats(updated, removedShortcutIds)
    }
}

internal fun LauncherStateHolder.moveSmartHubSectionImpl(token: String, delta: Int) {
    update { current ->
        val sanitized = SmartHubSectionKeys.sanitizeOrder(
            rawOrder = current.settings.smartHubSectionOrder,
            containerIds = current.notificationCardContainers.map { it.id },
            widgetIds = current.smartHubWidgets.map { it.id }
        ).toMutableList()
        fun isVisibleInSheet(tok: String): Boolean = when (tok) {
            SmartHubSectionKeys.WEATHER_CALENDAR -> current.settings.showWeatherCalendarCard
            SmartHubSectionKeys.NOTIFICATIONS -> current.settings.showNotificationsInNotificationCard
            SmartHubSectionKeys.APP_DRAWER -> current.settings.showAppDrawerInSmartHub
            else -> true
        }
        val idx = sanitized.indexOf(token)
        if (idx < 0 || delta == 0) return@update current
        val step = if (delta < 0) -1 else 1
        var targetIdx = idx + step
        while (targetIdx in sanitized.indices && !isVisibleInSheet(sanitized[targetIdx])) {
            targetIdx += step
        }
        if (targetIdx !in sanitized.indices || targetIdx == idx) return@update current
        val moved = sanitized.removeAt(idx)
        sanitized.add(targetIdx, moved)
        val containerRank = HashMap<String, Int>()
        sanitized.forEachIndexed { i, t ->
            SmartHubSectionKeys.containerIdFrom(t)?.let { cid -> containerRank[cid] = i }
        }
        val sortedContainers = current.notificationCardContainers.sortedBy { containerRank[it.id] ?: Int.MAX_VALUE }
        current.copy(
            notificationCardContainers = sortedContainers,
            settings = current.settings.copy(smartHubSectionOrder = sanitized)
        )
    }
}

internal fun LauncherStateHolder.resetSmartHubSectionOrderImpl() {
    update { current ->
        current.copy(
            settings = current.settings.copy(smartHubSectionOrder = emptyList())
        )
    }
}

internal fun LauncherStateHolder.toggleDrawerSectionVisibilityImpl(section: DrawerSectionOption) {
    update { current ->
        val nextHidden = if (section in current.settings.hiddenDrawerSections) {
            current.settings.hiddenDrawerSections - section
        } else {
            current.settings.hiddenDrawerSections + section
        }
        current.copy(
            settings = current.settings.copy(
                hiddenDrawerSections = nextHidden
            )
        )
    }
}

internal fun LauncherStateHolder.resetDrawerSectionOrderImpl() {
    update { current ->
        current.copy(
            settings = current.settings.copy(
                drawerSectionOrder = DrawerSectionOption.DEFAULT_ORDER,
                hiddenDrawerSections = emptySet()
            )
        )
    }
}

internal fun LauncherStateHolder.recordRecentSearchItemImpl(item: RecentSearchItem) {
    update(debounceSaveMs = LauncherStateHolder.USAGE_SAVE_DEBOUNCE_MS) { current ->
        current.copy(recentSearchItems = prependRecentUsedItem(current.recentSearchItems, item))
    }
}

internal fun LauncherStateHolder.removeRecentSearchItemImpl(itemId: String) {
    if (itemId.isBlank()) return
    update { current ->
        current.copy(recentSearchItems = current.recentSearchItems.filterNot { it.id == itemId })
    }
}

internal fun LauncherStateHolder.clearRecentSearchItemsImpl() {
    update { current ->
        current.copy(recentSearchItems = emptyList())
    }
}

internal fun LauncherStateHolder.moveIconBadgeOrderImpl(badge: IconBadgeType, delta: Int) {
    val currentOrder = IconBadgeType.sanitizeOrder(state.settings.iconBadgeOrder).toMutableList()
    val idx = currentOrder.indexOf(badge)
    val targetIdx = (idx + delta).coerceIn(0, currentOrder.lastIndex)
    if (idx < 0 || idx == targetIdx) return
    val moved = currentOrder.removeAt(idx)
    currentOrder.add(targetIdx, moved)
    updateSettings { copy(iconBadgeOrder = currentOrder) }
}

internal fun LauncherStateHolder.setBadgeCornerImpl(badge: IconBadgeType, corner: BadgeCornerPosition) {
    update { current ->
        val s = current.settings
        val next = when (badge) {
            IconBadgeType.PIN -> s.copy(pinBadgeCorner = corner)
            IconBadgeType.COUNT -> s.copy(countBadgeCorner = corner)
            IconBadgeType.LINK -> s.copy(linkBadgeCorner = corner)
            IconBadgeType.SHORTCUT -> s.copy(shortcutBadgeCorner = corner)
        }
        current.copy(settings = next)
    }
}

internal fun LauncherStateHolder.resetIconBadgesToDefaultsImpl() {
    updateSettings {
        copy(
            iconBadgeSizePercent = IconBadgeConfig.DEFAULT_SIZE_PERCENT,
            iconBadgeOrder = IconBadgeType.DEFAULT_ORDER,
            pinBadgeCorner = IconBadgeConfig.DEFAULT_PIN_CORNER,
            countBadgeCorner = IconBadgeConfig.DEFAULT_COUNT_CORNER,
            linkBadgeCorner = IconBadgeConfig.DEFAULT_LINK_CORNER,
            shortcutBadgeCorner = IconBadgeConfig.DEFAULT_SHORTCUT_CORNER,
            showShortcutOwnerBadge = true
        )
    }
}

internal fun LauncherStateHolder.setWeatherConfigImpl(
    provider: WeatherProviderOption,
    apiKey: String,
    openWeatherApiKey: String,
    manualLocation: String,
    useFahrenheit: Boolean,
    updateIntervalMinutes: Int,
    showFeelsLike: Boolean,
    showHighLow: Boolean,
    showHumidity: Boolean,
    showPrecipitation: Boolean,
    showWind: Boolean,
    showSunrise: Boolean,
    showSunset: Boolean) {
    val clampedInterval = updateIntervalMinutes.coerceIn(
        WeatherConfig.MIN_UPDATE_INTERVAL_MINUTES,
        WeatherConfig.MAX_UPDATE_INTERVAL_MINUTES
    )
    updateSettings {
        copy(
            weatherProvider = provider,
            weatherApiKey = apiKey.trim(),
            openWeatherApiKey = openWeatherApiKey.trim(),
            weatherManualLocation = manualLocation.trim(),
            weatherUseFahrenheit = useFahrenheit,
            weatherUpdateIntervalMinutes = clampedInterval,
            weatherShowFeelsLike = showFeelsLike,
            weatherShowHighLow = showHighLow,
            weatherShowHumidity = showHumidity,
            weatherShowPrecipitation = showPrecipitation,
            weatherShowWind = showWind,
            weatherShowSunrise = showSunrise,
            weatherShowSunset = showSunset
        )
    }
}

internal fun LauncherStateHolder.toggleHomeWidgetPaddingImpl(itemId: String) {
    update { current ->
        val defaultZero = current.settings.widgetPaddingDp == 0
        val nextPages = current.pages.map { page ->
            page.copy(
                items = page.items.map { item ->
                    if (item is HomeItem.Widget && item.id == itemId) {
                        val currentlyRemoved = item.removePadding ?: defaultZero
                        val nextRemove = !currentlyRemoved
                        item.copy(removePadding = if (nextRemove == defaultZero) null else nextRemove)
                    } else {
                        item
                    }
                }
            )
        }
        current.copy(pages = nextPages)
    }
}

internal fun LauncherStateHolder.toggleFolderWidgetPaddingImpl(folderId: String, folderWidgetId: String) {
    update { current ->
        val folder = current.folders[folderId] ?: return@update current
        val defaultZero = current.settings.widgetPaddingDp == 0
        val nextWidgets = folder.widgets.map { fw ->
            if (fw.id == folderWidgetId) {
                val currentlyRemoved = fw.removePadding ?: defaultZero
                val nextRemove = !currentlyRemoved
                fw.copy(removePadding = if (nextRemove == defaultZero) null else nextRemove)
            } else {
                fw
            }
        }
        current.copy(folders = current.folders + (folderId to folder.copy(widgets = nextWidgets)))
    }
}

internal fun LauncherStateHolder.recordAppLaunchImpl(appKey: String, nowMillis: Long) {
    if (appKey.isBlank()) return
    val recentEntry = RecentSearchItem.App(appKey)
    update(debounceSaveMs = LauncherStateHolder.USAGE_SAVE_DEBOUNCE_MS) { current ->
        current.copy(
            appUsageStats = incrementUsageStat(current.appUsageStats, appKey, nowMillis),
            recentSearchItems = prependRecentUsedItem(current.recentSearchItems, recentEntry)
        )
    }
}

internal fun LauncherStateHolder.recordShortcutLaunchImpl(shortcutId: String, nowMillis: Long) {
    if (shortcutId.isBlank() || shortcutId !in state.pinnedShortcuts) return
    val usageKey = MostUsedKeys.forShortcut(shortcutId)
    val recentEntry = RecentSearchItem.Shortcut(shortcutId)
    update(debounceSaveMs = LauncherStateHolder.USAGE_SAVE_DEBOUNCE_MS) { current ->
        current.copy(
            appUsageStats = incrementUsageStat(current.appUsageStats, usageKey, nowMillis),
            recentSearchItems = prependRecentUsedItem(current.recentSearchItems, recentEntry)
        )
    }
}

internal fun LauncherStateHolder.recordAppShortcutLaunchImpl(
    shortcut: PinnedShortcut,
    nowMillis: Long): String {
    var resolvedId = shortcut.id
    update(debounceSaveMs = LauncherStateHolder.USAGE_SAVE_DEBOUNCE_MS) { current ->
        val existing = current.pinnedShortcuts.values.firstOrNull { candidate ->
            candidate.packageName == shortcut.packageName &&
                !candidate.shortcutId.isNullOrBlank() &&
                candidate.shortcutId == shortcut.shortcutId
        }
        val targetId = existing?.id ?: shortcut.id
        resolvedId = targetId
        val nextShortcuts = if (existing != null) {
            val updatedExisting = existing.copy(
                label = shortcut.label,
                iconBase64 = shortcut.iconBase64 ?: existing.iconBase64
            )
            if (updatedExisting == existing) current.pinnedShortcuts
            else current.pinnedShortcuts + (existing.id to updatedExisting)
        } else {
            current.pinnedShortcuts + (shortcut.id to shortcut)
        }
        val usageKey = MostUsedKeys.forShortcut(targetId)
        val recentEntry = RecentSearchItem.Shortcut(targetId)
        current.copy(
            pinnedShortcuts = nextShortcuts,
            appUsageStats = incrementUsageStat(current.appUsageStats, usageKey, nowMillis),
            recentSearchItems = prependRecentUsedItem(current.recentSearchItems, recentEntry)
        )
    }
    return resolvedId
}

internal fun LauncherStateHolder.recordContactInteractionImpl(
    contact: CachedContact,
    nowMillis: Long) {
    if (contact.lookupKey.isBlank()) return
    val usageKey = MostUsedKeys.forContact(contact.lookupKey)
    val recentEntry = RecentSearchItem.Contact(contact.lookupKey)
    update(debounceSaveMs = LauncherStateHolder.USAGE_SAVE_DEBOUNCE_MS) { current ->
        val nextContacts = if (current.cachedContacts[contact.lookupKey] == contact) {
            current.cachedContacts
        } else {
            current.cachedContacts + (contact.lookupKey to contact)
        }
        current.copy(
            cachedContacts = nextContacts,
            appUsageStats = incrementUsageStat(current.appUsageStats, usageKey, nowMillis),
            recentSearchItems = prependRecentUsedItem(current.recentSearchItems, recentEntry)
        )
    }
}

internal fun LauncherStateHolder.removeFromMostUsedImpl(usageKey: String) {
    if (usageKey.isBlank()) return
    update { current ->
        current.copy(appUsageStats = current.appUsageStats - usageKey)
    }
}

internal fun LauncherStateHolder.clearAppLaunchCountsImpl() {
    update { current ->
        current.copy(appUsageStats = emptyMap())
    }
}

internal fun LauncherStateHolder.toggleDrawerBottomBarButtonVisibilityImpl(button: DrawerControlBarButton) {
    update { current ->
        val nextHidden = if (button in current.settings.hiddenDrawerBottomBarButtons) {
            current.settings.hiddenDrawerBottomBarButtons - button
        } else {
            current.settings.hiddenDrawerBottomBarButtons + button
        }
        current.copy(settings = current.settings.copy(hiddenDrawerBottomBarButtons = nextHidden))
    }
}

internal fun LauncherStateHolder.resetDrawerBottomBarButtonsImpl() {
    update { current ->
        current.copy(
            settings = current.settings.copy(
                drawerBottomBarOrder = DrawerControlBarButton.DEFAULT_ORDER,
                hiddenDrawerBottomBarButtons = emptySet()
            )
        )
    }
}

internal fun LauncherStateHolder.togglePinAppInDrawerImpl(appKey: String): Boolean {
    if (appKey.isBlank()) return false
    var nowPinned = false
    val token = DrawerPinnedItemKeys.forApp(appKey)
    update { current ->
        val currentOrder = current.orderedPinnedDrawerItemTokens()
        if (token in currentOrder) {
            nowPinned = false
            current.copy(
                pinnedDrawerItemOrder = currentOrder.filterNot { it == token }
            )
        } else {
            nowPinned = true
            val hiddenToken = DrawerHiddenItemKeys.forApp(appKey)
            current.copy(
                pinnedDrawerItemOrder = (currentOrder + token).distinct(),
                hiddenDrawerItemKeys = current.hiddenDrawerItemKeys - hiddenToken
            )
        }
    }
    return nowPinned
}

internal fun LauncherStateHolder.togglePinShortcutInDrawerImpl(shortcutId: String): Boolean {
    if (shortcutId.isBlank() || shortcutId !in state.pinnedShortcuts) return false
    var nowPinned = false
    val token = DrawerPinnedItemKeys.forShortcut(shortcutId)
    update { current ->
        val currentOrder = current.orderedPinnedDrawerItemTokens()
        if (token in currentOrder) {
            nowPinned = false
            current.copy(
                pinnedDrawerItemOrder = currentOrder.filterNot { it == token }
            )
        } else {
            nowPinned = true
            val hiddenToken = DrawerHiddenItemKeys.forShortcut(shortcutId)
            val nextDrawer = if (shortcutId in current.drawerShortcutIds) {
                current.drawerShortcutIds
            } else {
                current.drawerShortcutIds + shortcutId
            }
            current.copy(
                drawerShortcutIds = nextDrawer,
                pinnedDrawerItemOrder = (currentOrder + token).distinct(),
                hiddenDrawerItemKeys = current.hiddenDrawerItemKeys - hiddenToken
            )
        }
    }
    return nowPinned
}

internal fun LauncherStateHolder.setPinnedDrawerItemOrderImpl(orderedTokens: List<String>) {
    val clean = orderedTokens.distinct()
    update { current ->
        val currentTokens = current.orderedPinnedDrawerItemTokens()
        val currentSet = currentTokens.toSet()
        val sanitized = (clean.filter { it in currentSet } + currentTokens.filterNot { it in clean }).distinct()
        current.copy(pinnedDrawerItemOrder = sanitized)
    }
}

internal fun LauncherStateHolder.toggleHideDrawerItemImpl(hiddenKey: String): Boolean {
    if (hiddenKey.isBlank()) return false
    var nowHidden = false
    update { current ->
        if (hiddenKey in current.hiddenDrawerItemKeys) {
            nowHidden = false
            current.copy(hiddenDrawerItemKeys = current.hiddenDrawerItemKeys - hiddenKey)
        } else {
            nowHidden = true
            current.copy(hiddenDrawerItemKeys = current.hiddenDrawerItemKeys + hiddenKey)
        }
    }
    return nowHidden
}

internal fun LauncherStateHolder.setHomeGestureImpl(
    slot: HomeGestureSlot,
    action: HomeGestureAction,
    target: String) {
    val cleanTarget = if (
        action == HomeGestureAction.LAUNCH_APP ||
        action == HomeGestureAction.LAUNCH_SHORTCUT
    ) {
        target.trim()
    } else {
        ""
    }
    update { current ->
        val s = current.settings
        val nextSettings = when (slot) {
            HomeGestureSlot.DOUBLE_TAP -> s.copy(
                doubleTapHomeAction = action,
                doubleTapHomeTarget = cleanTarget
            )
            HomeGestureSlot.SWIPE_UP -> s.copy(
                swipeUpHomeAction = action,
                swipeUpHomeTarget = cleanTarget
            )
            HomeGestureSlot.SWIPE_DOWN -> s.copy(
                swipeDownHomeAction = action,
                swipeDownHomeTarget = cleanTarget
            )
        }
        pruneOrphanPinnedShortcuts(current.copy(settings = nextSettings))
    }
}

internal fun LauncherStateHolder.assignPinnedShortcutToGestureImpl(
    slot: HomeGestureSlot,
    shortcut: PinnedShortcut
): String {
    var resolvedId = shortcut.id
    update { current ->
        val liveExisting = findExistingMatchingShortcut(current, shortcut)
        resolvedId = liveExisting?.id ?: shortcut.id
        val merged = if (liveExisting != null) {
            liveExisting.copy(
                label = shortcut.label.ifBlank { liveExisting.label },
                iconBase64 = shortcut.iconBase64 ?: liveExisting.iconBase64
            )
        } else {
            shortcut
        }
        val s = current.settings
        val nextSettings = when (slot) {
            HomeGestureSlot.DOUBLE_TAP -> s.copy(
                doubleTapHomeAction = HomeGestureAction.LAUNCH_SHORTCUT,
                doubleTapHomeTarget = resolvedId
            )
            HomeGestureSlot.SWIPE_UP -> s.copy(
                swipeUpHomeAction = HomeGestureAction.LAUNCH_SHORTCUT,
                swipeUpHomeTarget = resolvedId
            )
            HomeGestureSlot.SWIPE_DOWN -> s.copy(
                swipeDownHomeAction = HomeGestureAction.LAUNCH_SHORTCUT,
                swipeDownHomeTarget = resolvedId
            )
        }
        pruneOrphanPinnedShortcuts(
            current.copy(
                pinnedShortcuts = current.pinnedShortcuts + (resolvedId to merged),
                settings = nextSettings
            )
        )
    }
    return resolvedId
}

internal fun LauncherStateHolder.resetGesturesToDefaultsImpl() {
    update { current ->
        pruneOrphanPinnedShortcuts(
            current.copy(
                settings = current.settings.copy(
                    doubleTapHomeAction = HomeGestureAction.LOCK_SCREEN,
                    doubleTapHomeTarget = "",
                    swipeUpHomeAction = HomeGestureAction.OPEN_DRAWER,
                    swipeUpHomeTarget = "",
                    swipeDownHomeAction = HomeGestureAction.OPEN_SEARCH,
                    swipeDownHomeTarget = "",
                    drawerSwipeDownToClose = true
                )
            )
        )
    }
}

internal fun LauncherStateHolder.resetThemeAndSurfacesToDefaultsImpl() {
    val defaults = LauncherSettings()
    updateSettings {
        copy(
            themeMode = defaults.themeMode,
            wallpaperThemeVariant = defaults.wallpaperThemeVariant,
            useAmoledInSystemDark = defaults.useAmoledInSystemDark,
            wallpaperColorSource = defaults.wallpaperColorSource,
            themeAccent = defaults.themeAccent,
            themeContrast = defaults.themeContrast,
            themeSurfaceTint = defaults.themeSurfaceTint,
            themeMotionStyle = defaults.themeMotionStyle,
            themeFontStyle = defaults.themeFontStyle,
            surfaceOpacityPercent = defaults.surfaceOpacityPercent,
            glassBlurRadiusDp = defaults.glassBlurRadiusDp,
            notificationCornerRadiusDp = defaults.notificationCornerRadiusDp,
            showWidgetBorders = defaults.showWidgetBorders,
            widgetBlurEnabled = defaults.widgetBlurEnabled,
            widgetBlurRadiusDp = defaults.widgetBlurRadiusDp,
            widgetBlurVibrancyPercent = defaults.widgetBlurVibrancyPercent,
            widgetBlurGrainEnabled = defaults.widgetBlurGrainEnabled,
            transparentStatusBar = defaults.transparentStatusBar,
            transparentNavigationBar = defaults.transparentNavigationBar
        )
    }
}

internal fun LauncherStateHolder.resetAllSettingsToDefaultsImpl(keepWeatherApiKeys: Boolean) {
    val defaults = LauncherSettings()
    update { current ->
        val nextSettings = if (keepWeatherApiKeys) {
            defaults.copy(
                weatherApiKey = current.settings.weatherApiKey,
                openWeatherApiKey = current.settings.openWeatherApiKey
            )
        } else {
            defaults
        }
        val withSettings = current.copy(settings = nextSettings)
        if (current.settings.homeColumns != nextSettings.homeColumns ||
            current.settings.homeRows != nextSettings.homeRows
        ) {
            reflowHomeGridSize(withSettings, nextSettings.homeColumns, nextSettings.homeRows)
        } else {
            withSettings
        }
    }
    LauncherLogger.mirrorDebugToLogcat = state.settings.enableDebugLogging
}

internal fun LauncherStateHolder.setHomeGridSizeImpl(columns: Int, rows: Int) {
    val clampedCols = columns.coerceIn(HomeGridConfig.MIN_COLUMNS, HomeGridConfig.MAX_COLUMNS)
    val clampedRows = rows.coerceIn(HomeGridConfig.MIN_ROWS, HomeGridConfig.MAX_ROWS)
    if (clampedCols == state.settings.homeColumns && clampedRows == state.settings.homeRows) return
    LauncherLogger.d("LauncherStateHolder", "Home grid resized to ${clampedCols}x${clampedRows}")
    update { current -> reflowHomeGridSize(current, clampedCols, clampedRows) }
}

internal fun LauncherStateHolder.addHomePageImpl(): Int {
    if (state.pages.size >= HomeGridConfig.MAX_PAGES) {
        return state.pages.lastIndex.coerceAtLeast(0)
    }
    var newIndex = 0
    update { current ->
        if (current.pages.size >= HomeGridConfig.MAX_PAGES) {
            newIndex = current.pages.lastIndex.coerceAtLeast(0)
            current
        } else {
            val newPage = HomePage(id = UUID.randomUUID().toString())
            val nextPages = current.pages + newPage
            newIndex = nextPages.lastIndex
            current.copy(pages = nextPages)
        }
    }
    return newIndex
}

internal fun LauncherStateHolder.addHomePageAtLeftImpl(): Boolean {
    if (state.pages.size >= HomeGridConfig.MAX_PAGES) {
        return false
    }
    var added = false
    update { current ->
        if (current.pages.size >= HomeGridConfig.MAX_PAGES) {
            current
        } else {
            added = true
            val newPage = HomePage(id = UUID.randomUUID().toString())
            val nextPages = listOf(newPage) + current.pages
            val nextPrimary = (current.safePrimaryPageIndex + 1).coerceIn(0, nextPages.lastIndex)
            current.copy(
                pages = nextPages,
                primaryPageIndex = nextPrimary
            )
        }
    }
    return added
}

internal fun LauncherStateHolder.setPrimaryHomePageImpl(pageIndex: Int) {
    update { current ->
        val safeIdx = pageIndex.coerceIn(0, (current.pages.size - 1).coerceAtLeast(0))
        current.copy(primaryPageIndex = safeIdx)
    }
}

internal fun LauncherStateHolder.moveHomePageImpl(fromIndex: Int, toIndex: Int): Boolean {
    if (fromIndex == toIndex) return false
    if (fromIndex !in state.pages.indices || toIndex !in state.pages.indices) return false
    update { current ->
        if (fromIndex !in current.pages.indices || toIndex !in current.pages.indices) {
            current
        } else {
            val primaryId = current.pages.getOrNull(current.safePrimaryPageIndex)?.id
            val mut = current.pages.toMutableList()
            val moved = mut.removeAt(fromIndex)
            mut.add(toIndex, moved)
            val nextPrimary = primaryId
                ?.let { pid -> mut.indexOfFirst { it.id == pid }.takeIf { it >= 0 } }
                ?: current.safePrimaryPageIndex.coerceIn(0, mut.lastIndex)
            current.copy(
                pages = mut,
                primaryPageIndex = nextPrimary
            )
        }
    }
    return true
}

internal fun LauncherStateHolder.updatePopupWidgetShortcutHeightImpl(shortcutId: String, heightDp: Int) {
    val clamped = heightDp.coerceIn(
        LauncherBuiltinShortcuts.MIN_POPUP_WIDGET_HEIGHT_DP,
        LauncherBuiltinShortcuts.MAX_POPUP_WIDGET_HEIGHT_DP
    )
    update { current ->
        val existing = current.pinnedShortcuts[shortcutId] ?: return@update current
        if (existing.popupWidgetHeightDp == clamped) return@update current
        val nextMap = LinkedHashMap(current.pinnedShortcuts)
        nextMap[shortcutId] = existing.copy(popupWidgetHeightDp = clamped)
        current.copy(pinnedShortcuts = nextMap)
    }
}

internal fun LauncherStateHolder.updateBoundPopupWidgetShortcutIdImpl(
    shortcutId: String,
    newAppWidgetId: Int,
    providerComponent: String?
): Boolean {
    val existingShortcut = state.pinnedShortcuts[shortcutId] ?: return false
    val oldId = existingShortcut.popupWidgetId
    if (oldId != AppWidgetManager.INVALID_APPWIDGET_ID && oldId != newAppWidgetId) {
        safeDeleteWidgetId(oldId)
    }
    var updated = false
    update { current ->
        val existing = current.pinnedShortcuts[shortcutId] ?: return@update current
        updated = true
        val nextMap = LinkedHashMap(current.pinnedShortcuts)
        nextMap[shortcutId] = existing.copy(
            popupWidgetId = newAppWidgetId,
            popupWidgetProvider = providerComponent ?: existing.popupWidgetProvider
        )
        current.copy(pinnedShortcuts = nextMap)
    }
    return updated
}

internal fun LauncherStateHolder.setPageVerticalScrollEnabledImpl(pageIndex: Int, enabled: Boolean) {
    if (pageIndex !in state.pages.indices) return
    if (state.pages[pageIndex].verticalScrollEnabled == enabled) return
    LauncherLogger.d("LauncherStateHolder", "Page $pageIndex verticalScrollEnabled=$enabled")
    update { current ->
        if (enabled) {
            current.copy(
                pages = current.pages.mapIndexed { idx, p ->
                    if (idx == pageIndex) p.copy(verticalScrollEnabled = true) else p
                }
            )
        } else {
            reflowPageVerticalScrollDisabled(current, pageIndex)
        }
    }
}
