package com.anu.launcher.data

import android.appwidget.AppWidgetManager
import com.anu.launcher.model.ItemUsageStats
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
import com.anu.launcher.model.SmartHubItemContainer
import com.anu.launcher.model.FloatingSearchExtraButton
import com.anu.launcher.model.NotificationRule
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.RecentlyUsedConfig
import com.anu.launcher.model.RecentlyUsedItem
import com.anu.launcher.model.WeatherConfig
import com.anu.launcher.model.WeatherProviderOption
import java.util.UUID
import com.anu.launcher.model.BadgeCornerPosition
import com.anu.launcher.model.IconBadgeConfig
import com.anu.launcher.model.IconBadgeType
import com.anu.launcher.model.SmartHubSectionKeys
import com.anu.launcher.model.ContactDefaultAction
import com.anu.launcher.service.AppLockConfig
import com.anu.launcher.service.AppLockSessionStore
import android.content.Context
import android.content.pm.ShortcutInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun prependRecentUsedItem(
    current: List<RecentlyUsedItem>,
    entry: RecentlyUsedItem
): List<RecentlyUsedItem> =
    (listOf(entry) + current.filterNot { it.id == entry.id })
        .take(RecentlyUsedConfig.STORAGE_MAX_ITEMS)

private fun incrementUsageStat(
    current: Map<String, ItemUsageStats>,
    usageKey: String,
    nowMillis: Long
): Map<String, ItemUsageStats> {
    val existing = current[usageKey]
    val decayedScore = existing?.effectiveScore(nowMillis) ?: 0.0
    val nextStats = ItemUsageStats(
        score = decayedScore + 1.0,
        lastLaunchMillis = nowMillis,
        totalLaunches = (existing?.totalLaunches ?: 0) + 1
    )
    return current + (usageKey to nextStats)
}

fun LauncherStateHolder.setNotificationIncludePackages(packages: List<String>) {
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

fun LauncherStateHolder.setNotificationExcludePackages(packages: List<String>) {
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

fun LauncherStateHolder.resetNotificationElementTextSizes() {
    updateSettings {
        copy(
            notificationHeaderTextScalePercent = NotificationWidgetConfig.DEFAULT_ELEMENT_TEXT_SCALE_PERCENT,
            notificationTitleTextScalePercent = NotificationWidgetConfig.DEFAULT_ELEMENT_TEXT_SCALE_PERCENT,
            notificationBodyTextScalePercent = NotificationWidgetConfig.DEFAULT_ELEMENT_TEXT_SCALE_PERCENT
        )
    }
}

fun LauncherStateHolder.resetNotificationElementImageSizes() {
    updateSettings {
        copy(
            notificationAppIconScalePercent = NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT,
            notificationThumbScalePercent = NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT,
            notificationBigPictureScalePercent = NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT,
            notificationChatPhotoScalePercent = NotificationWidgetConfig.DEFAULT_IMAGE_SCALE_PERCENT
        )
    }
}

fun LauncherStateHolder.addOrUpdateNotificationRule(rule: NotificationRule) {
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

fun LauncherStateHolder.toggleNotificationRuleEnabled(ruleId: String, enabled: Boolean) {
    update { current ->
        current.copy(
            notificationRules = current.notificationRules.map {
                if (it.id == ruleId) it.copy(enabled = enabled) else it
            }
        )
    }
}

fun LauncherStateHolder.deleteNotificationRule(ruleId: String) {
    update { current ->
        current.copy(
            notificationRules = current.notificationRules.filterNot { it.id == ruleId }
        )
    }
}

fun LauncherStateHolder.moveFloatingSearchButtonOrder(button: FloatingSearchExtraButton, delta: Int) {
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

fun LauncherStateHolder.updateSmartHub(
    itemId: String,
    transform: (HomeItem.SmartHub) -> HomeItem.SmartHub
) {
    update { current ->
        val nextPages = current.pages.map { page ->
            page.copy(
                items = page.items.map { item ->
                    if (item is HomeItem.SmartHub && item.id == itemId) {
                        val next = transform(item)
                        next.copy(
                            enabledContainerIdsOverride = next.enabledContainerIdsOverride?.distinct(),
                            enabledHubWidgetIdsOverride = next.enabledHubWidgetIdsOverride?.distinct(),
                            enabledBuiltinIdsOverride = next.enabledBuiltinIdsOverride?.distinct(),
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

internal fun LauncherStateHolder.pruneOrphanedDisabledHubSections(
    current: LauncherState,
    candidateContainerIds: Set<String>,
    candidateWidgetIds: Set<String>,
    candidateBuiltinIds: Set<String> = emptySet()
): LauncherState {
    if (candidateContainerIds.isEmpty() && candidateWidgetIds.isEmpty() && candidateBuiltinIds.isEmpty()) return current
    val remainingHubs = current.pages
        .asSequence()
        .flatMap { it.items.asSequence() }
        .filterIsInstance<HomeItem.SmartHub>()
        .toList()

    val orphanContainerIds = if (candidateContainerIds.isEmpty()) {
        emptySet()
    } else {
        current.smartHubContainers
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
    val orphanBuiltinIds = if (candidateBuiltinIds.isEmpty()) {
        emptySet()
    } else {
        current.smartHubBuiltins
            .asSequence()
            .filter { bw ->
                bw.id in candidateBuiltinIds &&
                    !bw.enabled &&
                    remainingHubs.none { hub -> hub.enabledBuiltinIdsOverride?.contains(bw.id) == true }
            }
            .map { it.id }
            .toSet()
    }
    if (orphanContainerIds.isEmpty() && orphanWidgetIds.isEmpty() && orphanBuiltinIds.isEmpty()) return current

    orphanWidgets.forEach { hw ->
        hw.slots.forEach { slot -> safeDeleteWidgetId(slot.appWidgetId) }
    }
    val removedTokens = buildSet {
        orphanContainerIds.forEach { add(SmartHubSectionKeys.forContainer(it)) }
        orphanWidgetIds.forEach { add(SmartHubSectionKeys.forWidget(it)) }
        orphanBuiltinIds.forEach { add(SmartHubSectionKeys.forBuiltin(it)) }
    }
    val removedShortcutIds = buildList {
        current.smartHubContainers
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
        current.smartHubContainers
    } else {
        current.smartHubContainers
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
    val nextBuiltins = if (orphanBuiltinIds.isEmpty()) {
        current.smartHubBuiltins
    } else {
        current.smartHubBuiltins.filterNot { it.id in orphanBuiltinIds }
    }
    val nextGlobalOrder = current.settings.smartHubSectionOrder.filterNot { it in removedTokens }
    val nextPages = current.pages.map { page ->
        val needsCleanup = page.items.any {
            it is HomeItem.SmartHub && (
                it.enabledContainerIdsOverride?.any { id -> id in orphanContainerIds } == true ||
                    it.enabledHubWidgetIdsOverride?.any { id -> id in orphanWidgetIds } == true ||
                    it.enabledBuiltinIdsOverride?.any { id -> id in orphanBuiltinIds } == true ||
                    it.sectionOrderOverride?.any { tok -> tok in removedTokens } == true
                )
        }
        if (!needsCleanup) {
            page
        } else {
            page.copy(
                items = page.items.map { item ->
                    if (item is HomeItem.SmartHub) {
                        item.copy(
                            enabledContainerIdsOverride = item.enabledContainerIdsOverride?.filterNot { it in orphanContainerIds },
                            enabledHubWidgetIdsOverride = item.enabledHubWidgetIdsOverride?.filterNot { it in orphanWidgetIds },
                            enabledBuiltinIdsOverride = item.enabledBuiltinIdsOverride?.filterNot { it in orphanBuiltinIds },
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
        smartHubContainers = nextContainers,
        smartHubWidgets = nextWidgets,
        smartHubBuiltins = nextBuiltins,
        settings = current.settings.copy(smartHubSectionOrder = nextGlobalOrder)
    )
    return pruneOrphanShortcutStats(cleaned, removedShortcutIds)
}

fun LauncherStateHolder.updateWeatherCalendarWidgetOverrides(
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

fun LauncherStateHolder.updateNotificationsWidgetOverrides(
    itemId: String,
    showHeaderOverride: Boolean?,
    hideBackgroundOverride: Boolean?,
    notificationIncludePackagesOverride: List<String>? = null,
    notificationExcludePackagesOverride: List<String>? = null,
    groupNotificationsOverride: Boolean? = null,
    maxVisibleCountOverride: Int? = null
) {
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
                            showHeaderOverride = showHeaderOverride,
                            hideBackgroundOverride = hideBackgroundOverride,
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

fun LauncherStateHolder.updateAppDrawerWidgetOverrides(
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

fun LauncherStateHolder.addOrUpdateSmartHubContainer(container: SmartHubItemContainer) {
    update { current ->
        val exists = current.smartHubContainers.any { it.id == container.id }
        val next = if (exists) {
            current.smartHubContainers.map { if (it.id == container.id) container else it }
        } else {
            current.smartHubContainers + container
        }
        val nextOrder = if (current.settings.smartHubSectionOrder.isNotEmpty()) {
            SmartHubSectionKeys.sanitizeOrder(
                rawOrder = current.settings.smartHubSectionOrder,
                containerIds = next.map { it.id },
                widgetIds = current.smartHubWidgets.map { it.id },
                builtinIds = current.smartHubBuiltins.map { it.id },
                includeLegacyBuiltins = false
            )
        } else {
            current.settings.smartHubSectionOrder
        }
        current.copy(
            smartHubContainers = next,
            settings = current.settings.copy(smartHubSectionOrder = nextOrder)
        )
    }
}

fun LauncherStateHolder.toggleSmartHubContainerEnabled(containerId: String, enabled: Boolean) {
    update { current ->
        current.copy(
            smartHubContainers = current.smartHubContainers.map {
                if (it.id == containerId) it.copy(enabled = enabled) else it
            }
        )
    }
}

fun LauncherStateHolder.deleteSmartHubContainer(containerId: String) {
    update { current ->
        val nextContainers = current.smartHubContainers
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
                it is HomeItem.SmartHub && (
                    it.enabledContainerIdsOverride?.contains(containerId) == true ||
                        it.sectionOrderOverride?.contains(token) == true
                    )
            }
            if (!needsCleanup) {
                page
            } else {
                page.copy(
                    items = page.items.map { item ->
                        if (item is HomeItem.SmartHub) {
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
        val removedShortcutIds = current.smartHubContainers
            .firstOrNull { it.id == containerId }
            ?.manualItemTokens
            ?.mapNotNull { tok -> tok.takeIf { it.startsWith("shortcut:") }?.removePrefix("shortcut:") }
            .orEmpty()
        val updated = current.copy(
            pages = nextPages,
            smartHubContainers = nextContainers,
            settings = current.settings.copy(smartHubSectionOrder = nextOrder)
        )
        pruneOrphanShortcutStats(updated, removedShortcutIds)
    }
}

fun LauncherStateHolder.moveSmartHubSection(token: String, delta: Int) {
    update { current ->
        val sanitized = SmartHubSectionKeys.sanitizeOrder(
            rawOrder = current.settings.smartHubSectionOrder,
            containerIds = current.smartHubContainers.map { it.id },
            widgetIds = current.smartHubWidgets.map { it.id },
            builtinIds = current.smartHubBuiltins.map { it.id },
            includeLegacyBuiltins = false /* move_section_builtins_cutover_v6 */
        ).toMutableList()
        val idx = sanitized.indexOf(token)
        if (idx < 0 || delta == 0) return@update current
        val step = if (delta < 0) -1 else 1
        val targetIdx = idx + step
        if (targetIdx !in sanitized.indices || targetIdx == idx) return@update current
        val moved = sanitized.removeAt(idx)
        sanitized.add(targetIdx, moved)
        val containerRank = HashMap<String, Int>()
        sanitized.forEachIndexed { i, t ->
            SmartHubSectionKeys.containerIdFrom(t)?.let { cid -> containerRank[cid] = i }
        }
        val sortedContainers = current.smartHubContainers.sortedBy { containerRank[it.id] ?: Int.MAX_VALUE }
        current.copy(
            smartHubContainers = sortedContainers,
            settings = current.settings.copy(smartHubSectionOrder = sanitized)
        )
    }
}

fun LauncherStateHolder.resetSmartHubSectionOrder() {
    update { current ->
        current.copy(
            settings = current.settings.copy(smartHubSectionOrder = emptyList())
        )
    }
}

fun LauncherStateHolder.toggleDrawerSectionVisibility(section: DrawerSectionOption) {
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

fun LauncherStateHolder.resetDrawerSectionOrder() {
    update { current ->
        current.copy(
            settings = current.settings.copy(
                drawerSectionOrder = DrawerSectionOption.DEFAULT_ORDER,
                hiddenDrawerSections = emptySet()
            )
        )
    }
}

fun LauncherStateHolder.recordRecentlyUsedItem(item: RecentlyUsedItem) {
    update(debounceSaveMs = LauncherStateHolder.USAGE_SAVE_DEBOUNCE_MS) { current ->
        val next = (listOf(item) + current.recentlyUsedItems.filterNot { it.id == item.id })
            .take(RecentlyUsedConfig.STORAGE_MAX_ITEMS)
        current.copy(recentlyUsedItems = next)
    }
}

fun LauncherStateHolder.removeRecentlyUsedItem(itemId: String) {
    if (itemId.isBlank()) return
    update { current ->
        current.copy(recentlyUsedItems = current.recentlyUsedItems.filterNot { it.id == itemId })
    }
}

fun LauncherStateHolder.clearRecentlyUsedItems() {
    update { current ->
        current.copy(recentlyUsedItems = emptyList())
    }
}

fun LauncherStateHolder.moveIconBadgeOrder(badge: IconBadgeType, delta: Int) {
    val currentOrder = IconBadgeType.sanitizeOrder(state.settings.iconBadgeOrder).toMutableList()
    val idx = currentOrder.indexOf(badge)
    val targetIdx = (idx + delta).coerceIn(0, currentOrder.lastIndex)
    if (idx < 0 || idx == targetIdx) return
    val moved = currentOrder.removeAt(idx)
    currentOrder.add(targetIdx, moved)
    updateSettings { copy(iconBadgeOrder = currentOrder) }
}

fun LauncherStateHolder.setBadgeCorner(badge: IconBadgeType, corner: BadgeCornerPosition) {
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

fun LauncherStateHolder.resetIconBadgesToDefaults() {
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

fun LauncherStateHolder.setWeatherConfig(
    provider: WeatherProviderOption = state.settings.weatherProvider,
    apiKey: String,
    openWeatherApiKey: String = state.settings.openWeatherApiKey,
    manualLocation: String,
    useFahrenheit: Boolean,
    updateIntervalMinutes: Int = state.settings.weatherUpdateIntervalMinutes,
    showFeelsLike: Boolean = state.settings.weatherShowFeelsLike,
    showHighLow: Boolean = state.settings.weatherShowHighLow,
    showHumidity: Boolean = state.settings.weatherShowHumidity,
    showPrecipitation: Boolean = state.settings.weatherShowPrecipitation,
    showWind: Boolean = state.settings.weatherShowWind,
    showSunrise: Boolean = state.settings.weatherShowSunrise,
    showSunset: Boolean = state.settings.weatherShowSunset
) {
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

fun LauncherStateHolder.toggleHomeWidgetPadding(itemId: String) {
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

fun LauncherStateHolder.toggleFolderWidgetPadding(folderId: String, folderWidgetId: String) {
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

fun LauncherStateHolder.recordAppLaunch(appKey: String, nowMillis: Long = System.currentTimeMillis()) {
    if (appKey.isBlank()) return
    val recentEntry = RecentlyUsedItem.App(appKey)
    update(debounceSaveMs = LauncherStateHolder.USAGE_SAVE_DEBOUNCE_MS) { current ->
        current.copy(
            usageStats = incrementUsageStat(current.usageStats, appKey, nowMillis),
            recentlyUsedItems = prependRecentUsedItem(current.recentlyUsedItems, recentEntry)
        )
    }
}

fun LauncherStateHolder.recordShortcutLaunch(shortcutId: String, nowMillis: Long = System.currentTimeMillis()) {
    if (shortcutId.isBlank() || shortcutId !in state.pinnedShortcuts) return
    val usageKey = MostUsedKeys.forShortcut(shortcutId)
    val recentEntry = RecentlyUsedItem.Shortcut(shortcutId)
    update(debounceSaveMs = LauncherStateHolder.USAGE_SAVE_DEBOUNCE_MS) { current ->
        current.copy(
            usageStats = incrementUsageStat(current.usageStats, usageKey, nowMillis),
            recentlyUsedItems = prependRecentUsedItem(current.recentlyUsedItems, recentEntry)
        )
    }
}

fun LauncherStateHolder.recordAppShortcutLaunch(
    shortcut: PinnedShortcut,
    nowMillis: Long = System.currentTimeMillis()
): String {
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
            current.pinnedShortcuts + (
                existing.id to existing.copy(
                    label = shortcut.label,
                    iconBase64 = shortcut.iconBase64 ?: existing.iconBase64
                )
            )
        } else {
            current.pinnedShortcuts + (shortcut.id to shortcut)
        }
        val usageKey = MostUsedKeys.forShortcut(targetId)
        val recentEntry = RecentlyUsedItem.Shortcut(targetId)
        current.copy(
            pinnedShortcuts = nextShortcuts,
            usageStats = incrementUsageStat(current.usageStats, usageKey, nowMillis),
            recentlyUsedItems = prependRecentUsedItem(current.recentlyUsedItems, recentEntry)
        )
    }
    return resolvedId
}

fun LauncherStateHolder.recordContactInteraction(
    contact: CachedContact,
    nowMillis: Long = System.currentTimeMillis()
) {
    if (contact.lookupKey.isBlank()) return
    val usageKey = MostUsedKeys.forContact(contact.lookupKey)
    val recentEntry = RecentlyUsedItem.Contact(contact.lookupKey)
    update(debounceSaveMs = LauncherStateHolder.USAGE_SAVE_DEBOUNCE_MS) { current ->
        current.copy(
            cachedContacts = current.cachedContacts + (contact.lookupKey to contact),
            usageStats = incrementUsageStat(current.usageStats, usageKey, nowMillis),
            recentlyUsedItems = prependRecentUsedItem(current.recentlyUsedItems, recentEntry)
        )
    }
}

private fun resetUsageMapEntry(
    current: Map<String, ItemUsageStats>,
    usageKey: String,
    nowMillis: Long
): Map<String, ItemUsageStats> {
    val existing = current[usageKey] ?: return current
    return if (existing.isRecentLaunchTombstone(usageKey, nowMillis)) {
        current + (
            usageKey to ItemUsageStats(
                score = 0.0,
                lastLaunchMillis = existing.lastLaunchMillis,
                totalLaunches = 0
            )
            )
    } else {
        current - usageKey
    }
}

private fun clearUsageMapPreservingRecentLaunches(
    current: Map<String, ItemUsageStats>,
    nowMillis: Long
): Map<String, ItemUsageStats> {
    if (current.isEmpty()) return emptyMap()
    val preserved = LinkedHashMap<String, ItemUsageStats>()
    current.forEach { (key, stats) ->
        if (stats.isRecentLaunchTombstone(key, nowMillis)) {
            preserved[key] = ItemUsageStats(
                score = 0.0,
                lastLaunchMillis = stats.lastLaunchMillis,
                totalLaunches = 0
            )
        }
    }
    return preserved
}

fun LauncherStateHolder.removeFromMostUsed(usageKey: String) {
    if (usageKey.isBlank()) return
    val nowMillis = System.currentTimeMillis()
    update { current ->
        current.copy(usageStats = resetUsageMapEntry(current.usageStats, usageKey, nowMillis))
    }
}

fun LauncherStateHolder.clearMostUsedHistory() {
    val nowMillis = System.currentTimeMillis()
    update { current ->
        current.copy(usageStats = clearUsageMapPreservingRecentLaunches(current.usageStats, nowMillis))
    }
}

fun LauncherStateHolder.resetItemUsage(
    usageKey: String? = null,
    recentItemId: String? = null
) {
    val cleanUsageKey = usageKey?.takeIf { it.isNotBlank() }
    val cleanRecentId = recentItemId?.takeIf { it.isNotBlank() }
    if (cleanUsageKey == null && cleanRecentId == null) return
    val nowMillis = System.currentTimeMillis()
    update { current ->
        val nextUsage = if (cleanUsageKey != null && cleanUsageKey in current.usageStats) {
            resetUsageMapEntry(current.usageStats, cleanUsageKey, nowMillis)
        } else {
            current.usageStats
        }
        val nextRecent = if (cleanRecentId != null) {
            current.recentlyUsedItems.filterNot { it.id == cleanRecentId }
        } else {
            current.recentlyUsedItems
        }
        current.copy(
            usageStats = nextUsage,
            recentlyUsedItems = nextRecent
        )
    }
}

fun LauncherStateHolder.clearAllUsageHistory() {
    val nowMillis = System.currentTimeMillis()
    update { current ->
        current.copy(
            usageStats = clearUsageMapPreservingRecentLaunches(current.usageStats, nowMillis),
            recentlyUsedItems = emptyList()
        )
    }
}

fun LauncherStateHolder.toggleDrawerBottomBarButtonVisibility(button: DrawerControlBarButton) {
    update { current ->
        val nextHidden = if (button in current.settings.hiddenDrawerBottomBarButtons) {
            current.settings.hiddenDrawerBottomBarButtons - button
        } else {
            current.settings.hiddenDrawerBottomBarButtons + button
        }
        current.copy(settings = current.settings.copy(hiddenDrawerBottomBarButtons = nextHidden))
    }
}

fun LauncherStateHolder.resetDrawerBottomBarButtons() {
    update { current ->
        current.copy(
            settings = current.settings.copy(
                drawerBottomBarOrder = DrawerControlBarButton.DEFAULT_ORDER,
                hiddenDrawerBottomBarButtons = emptySet()
            )
        )
    }
}

fun LauncherStateHolder.togglePinAppInDrawer(appKey: String): Boolean {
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

fun LauncherStateHolder.togglePinShortcutInDrawer(shortcutId: String): Boolean {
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

fun LauncherStateHolder.togglePinContactInDrawer(contact: CachedContact): Boolean {
    if (contact.lookupKey.isBlank()) return false
    var nowPinned = false
    update { current ->
        val resolvedKey = if (contact.lookupKey in current.cachedContacts) {
            contact.lookupKey
        } else {
            current.cachedContacts.values.firstOrNull {
                contact.contactId > 0L && it.contactId == contact.contactId
            }?.lookupKey ?: contact.lookupKey
        }
        val token = DrawerPinnedItemKeys.forContact(resolvedKey)
        val currentOrder = current.orderedPinnedDrawerItemTokens()
        if (token in currentOrder) {
            nowPinned = false
            current.copy(
                pinnedDrawerItemOrder = currentOrder.filterNot { it == token }
            )
        } else {
            nowPinned = true
            val hiddenToken = DrawerHiddenItemKeys.forContact(resolvedKey)
            val merged = contact.copy(lookupKey = resolvedKey)
            current.copy(
                cachedContacts = current.cachedContacts + (resolvedKey to merged),
                pinnedDrawerItemOrder = (currentOrder + token).distinct(),
                hiddenDrawerItemKeys = current.hiddenDrawerItemKeys - hiddenToken
            )
        }
    }
    return nowPinned
}

fun LauncherStateHolder.togglePinContactInDrawer(lookupKey: String): Boolean {
    if (lookupKey.isBlank()) return false
    val cached = state.cachedContacts[lookupKey]
    if (cached != null) return togglePinContactInDrawer(cached)
    val token = DrawerPinnedItemKeys.forContact(lookupKey)
    update { current ->
        val currentOrder = current.orderedPinnedDrawerItemTokens()
        if (token !in currentOrder) return@update current
        current.copy(pinnedDrawerItemOrder = currentOrder.filterNot { it == token })
    }
    return false
}

fun LauncherStateHolder.setPinnedDrawerItemOrder(orderedTokens: List<String>) {
    val clean = orderedTokens.distinct()
    update { current ->
        val currentTokens = current.orderedPinnedDrawerItemTokens()
        val currentSet = currentTokens.toSet()
        val sanitized = (clean.filter { it in currentSet } + currentTokens.filterNot { it in clean }).distinct()
        current.copy(pinnedDrawerItemOrder = sanitized)
    }
}

fun LauncherStateHolder.toggleHideDrawerItem(hiddenKey: String): Boolean {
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

private fun LauncherSettings.withHomeGesture(
    slot: HomeGestureSlot,
    action: HomeGestureAction,
    target: String
): LauncherSettings = when (slot) {
    HomeGestureSlot.DOUBLE_TAP -> copy(doubleTapHomeAction = action, doubleTapHomeTarget = target)
    HomeGestureSlot.SWIPE_UP -> copy(swipeUpHomeAction = action, swipeUpHomeTarget = target)
    HomeGestureSlot.SWIPE_DOWN -> copy(swipeDownHomeAction = action, swipeDownHomeTarget = target)
}

fun LauncherStateHolder.setHomeGesture(
    slot: HomeGestureSlot,
    action: HomeGestureAction,
    target: String = ""
) {
    val cleanTarget = if (
        action == HomeGestureAction.LAUNCH_APP ||
        action == HomeGestureAction.LAUNCH_SHORTCUT
    ) {
        target.trim()
    } else {
        ""
    }
    updateSettings { withHomeGesture(slot, action, cleanTarget) }
}

fun LauncherStateHolder.assignPinnedShortcutToGesture(
    slot: HomeGestureSlot,
    shortcut: PinnedShortcut
): String {
    var resolvedId = shortcut.id
    update { current ->
        val (id, merged) = mergeWithExistingShortcut(current, shortcut)
        resolvedId = id
        current.copy(
            pinnedShortcuts = current.pinnedShortcuts + (resolvedId to merged),
            settings = current.settings.withHomeGesture(slot, HomeGestureAction.LAUNCH_SHORTCUT, resolvedId)
        )
    }
    return resolvedId
}

fun LauncherStateHolder.resetGesturesToDefaults() {
    updateSettings {
        copy(
            doubleTapHomeAction = HomeGestureAction.LOCK_SCREEN,
            doubleTapHomeTarget = "",
            swipeUpHomeAction = HomeGestureAction.OPEN_DRAWER,
            swipeUpHomeTarget = "",
            swipeDownHomeAction = HomeGestureAction.OPEN_SEARCH,
            swipeDownHomeTarget = "",
            drawerSwipeDownToClose = true
        )
    }
}

fun LauncherStateHolder.resetThemeAndSurfacesToDefaults() {
    val defaults = LauncherSettings()
    updateSettings {
        copy(
            themeMode = defaults.themeMode,
            transparentSurfaces = defaults.transparentSurfaces,
            useAmoledInDarkMode = defaults.useAmoledInDarkMode,
            themeAccent = defaults.themeAccent,
            themeSchemeStyle = defaults.themeSchemeStyle,
            customAccentColorArgb = defaults.customAccentColorArgb,
            wallpaperSwatchIndex = defaults.wallpaperSwatchIndex,
            themeContrast = defaults.themeContrast,
            themeSurfaceTint = defaults.themeSurfaceTint,
            themeMotionStyle = defaults.themeMotionStyle,
            themeFontStyle = defaults.themeFontStyle,
            surfaceOpacityPercent = defaults.surfaceOpacityPercent,
            glassBlurRadiusDp = defaults.glassBlurRadiusDp,
            blurBehindFolder = defaults.blurBehindFolder,
            blurBehindAppDrawer = defaults.blurBehindAppDrawer,
            cardCornerRadiusDp = defaults.cardCornerRadiusDp,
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

fun LauncherStateHolder.resetAllSettingsToDefaults(keepWeatherApiKeys: Boolean = true) {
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

fun LauncherStateHolder.setHomeGridSize(columns: Int, rows: Int) {
    val clampedCols = columns.coerceIn(HomeGridConfig.MIN_COLUMNS, HomeGridConfig.MAX_COLUMNS)
    val clampedRows = rows.coerceIn(HomeGridConfig.MIN_ROWS, HomeGridConfig.MAX_ROWS)
    if (clampedCols == state.settings.homeColumns && clampedRows == state.settings.homeRows) return
    LauncherLogger.d("LauncherStateHolder", "Home grid resized to ${clampedCols}x${clampedRows}")
    update { current -> reflowHomeGridSize(current, clampedCols, clampedRows) }
}

fun LauncherStateHolder.addHomePage(): Int {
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

fun LauncherStateHolder.addHomePageAtLeft(): Boolean {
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

fun LauncherStateHolder.setPrimaryHomePage(pageIndex: Int) {
    update { current ->
        val safeIdx = pageIndex.coerceIn(0, (current.pages.size - 1).coerceAtLeast(0))
        current.copy(primaryPageIndex = safeIdx)
    }
}

fun LauncherStateHolder.moveHomePage(fromIndex: Int, toIndex: Int): Boolean {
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

fun LauncherStateHolder.updatePopupWidgetShortcutHeight(shortcutId: String, heightDp: Int) {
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

fun LauncherStateHolder.updateBoundPopupWidgetShortcutId(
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

fun LauncherStateHolder.setAppLocked(appKey: String, locked: Boolean) {
    val key = appKey.trim()
    if (key.isEmpty()) return
    update { current ->
        val currentlyLocked = key in current.lockedAppKeys
        if (currentlyLocked == locked) return@update current
        val nextSet = if (locked) current.lockedAppKeys + key else current.lockedAppKeys - key
        current.copy(lockedAppKeys = nextSet)
    }
    if (locked) {
        AppLockSessionStore.lockAppNow(key)
    }
}

fun LauncherStateHolder.setHidePrivateSpaceInDrawer(hidden: Boolean) {
    updateSettings { copy(hidePrivateSpaceInDrawer = hidden) }
}

fun LauncherStateHolder.setLockHiddenItemsVault(enabled: Boolean) {
    updateSettings { copy(lockHiddenItemsVault = enabled) }
    if (enabled) {
        AppLockSessionStore.lockHiddenVaultNow()
    }
}

fun LauncherStateHolder.setRedactLockedAppNotifications(enabled: Boolean) {
    updateSettings { copy(redactLockedAppNotifications = enabled) }
}

fun LauncherStateHolder.setAppLockTimeoutSeconds(seconds: Int) {
    val sanitized = AppLockConfig.sanitizeTimeoutSeconds(seconds)
    updateSettings { copy(appLockTimeoutSeconds = sanitized) }
    if (sanitized <= 0) {
        AppLockSessionStore.lockAllNow()
    }
}

fun LauncherStateHolder.setDirectCallContacts(enabled: Boolean) {
    updateSettings { copy(directCallContacts = enabled) }
}

fun LauncherStateHolder.setContactDefaultAction(lookupKey: String, action: ContactDefaultAction?) {
    val key = lookupKey.trim()
    if (key.isEmpty()) return
    update { current ->
        val existing = current.contactDefaultActions[key]
        if (existing == action) return@update current
        val nextMap = if (action == null) {
            current.contactDefaultActions - key
        } else {
            current.contactDefaultActions + (key to action)
        }
        current.copy(contactDefaultActions = nextMap)
    }
}

fun LauncherStateHolder.hydrateShortcutIconAsync(
    context: Context,
    shortcutInfo: ShortcutInfo
) {
    val pkg = shortcutInfo.`package`
    val scId = shortcutInfo.id
    if (pkg.isBlank() || scId.isBlank()) return
    val alreadyHasIcon = state.pinnedShortcuts.values.any { sc ->
        sc.packageName == pkg && sc.shortcutId == scId && !sc.iconBase64.isNullOrBlank()
    }
    if (alreadyHasIcon) return
    val appCtx = context.applicationContext
    AtomicJsonFileStore.ioScope.launch {
        val encoded = AppRepository.encodeShortcutIconBase64(appCtx, shortcutInfo) ?: return@launch
        withContext(Dispatchers.Main.immediate) {
            val match = state.pinnedShortcuts.values.firstOrNull { sc ->
                sc.packageName == pkg && sc.shortcutId == scId && sc.iconBase64.isNullOrBlank()
            } ?: return@withContext
            update(debounceSaveMs = LauncherStateHolder.USAGE_SAVE_DEBOUNCE_MS) { current ->
                val cur = current.pinnedShortcuts[match.id] ?: return@update current
                if (!cur.iconBase64.isNullOrBlank()) return@update current
                current.copy(
                    pinnedShortcuts = current.pinnedShortcuts + (cur.id to cur.copy(iconBase64 = encoded))
                )
            }
        }
    }
}

fun LauncherStateHolder.setPageVerticalScrollEnabled(pageIndex: Int, enabled: Boolean) {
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
