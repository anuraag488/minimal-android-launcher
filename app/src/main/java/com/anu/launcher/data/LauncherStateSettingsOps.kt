package com.anu.launcher.data

import android.appwidget.AppWidgetManager
import com.anu.launcher.model.KeyColorToneRef
import com.anu.launcher.model.LauncherSurfaceColorOverrides
import com.anu.launcher.model.LauncherSurfaceTarget
import com.anu.launcher.model.SurfaceColorOverride
import com.anu.launcher.model.ThemeAccentOption
import com.anu.launcher.model.ThemeColorOverrides
import com.anu.launcher.model.ThemeColorRole
import com.anu.launcher.model.ThemeContrastOption
import com.anu.launcher.model.ThemeFontStyleOption
import com.anu.launcher.model.ThemeModeAdjustments
import com.anu.launcher.model.ThemeSchemeStyleOption
import com.anu.launcher.model.SavedThemePreset
import com.anu.launcher.model.ThemeAppearanceConfig
import com.anu.launcher.model.ThemePresetConfig
import com.anu.launcher.model.ThemeRoleSeedAdjustment
import com.anu.launcher.model.ThemeSurfaceTintOption
import com.anu.launcher.model.ThemeToneSlot
import com.anu.launcher.model.ItemUsageStats
import com.anu.launcher.model.CachedContact
import com.anu.launcher.model.DrawerPinnedItemKeys
import com.anu.launcher.model.DrawerBrowseSection
import com.anu.launcher.model.DrawerHiddenItemKeys
import com.anu.launcher.model.HomeGestureAction
import com.anu.launcher.model.HomeGestureSlot
import com.anu.launcher.model.HomeTextColorMode
import com.anu.launcher.model.HomeGridConfig
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.HomePage
import com.anu.launcher.model.LauncherSettings
import com.anu.launcher.model.LauncherState
import com.anu.launcher.model.UsageKeys
import com.anu.launcher.model.NotificationRule
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.model.LauncherBuiltinShortcuts
import com.anu.launcher.model.PinnedShortcut
import com.anu.launcher.model.SmartFolders
import com.anu.launcher.model.WeatherConfig
import java.util.UUID
import com.anu.launcher.model.BadgeCornerPosition
import com.anu.launcher.model.IconBadgeConfig
import com.anu.launcher.model.IconBadgeType
import com.anu.launcher.model.DockAppearanceConfig
import com.anu.launcher.model.DockTokens
import com.anu.launcher.model.ContactDefaultAction
import com.anu.launcher.service.AppLockConfig
import com.anu.launcher.service.AppLockSessionStore
import android.content.Context
import android.content.pm.ShortcutInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

fun LauncherStateHolder.moveDrawerSection(section: DrawerBrowseSection, delta: Int) {
    val currentOrder = DrawerBrowseSection.sanitizeOrder(state.settings.drawerSectionOrder).toMutableList()
    val idx = currentOrder.indexOf(section)
    val targetIdx = (idx + delta).coerceIn(0, currentOrder.lastIndex)
    if (idx < 0 || idx == targetIdx) return
    val moved = currentOrder.removeAt(idx)
    currentOrder.add(targetIdx, moved)
    updateSettings { copy(drawerSectionOrder = currentOrder) }
}

fun LauncherStateHolder.toggleDrawerSectionHidden(section: DrawerBrowseSection) {
    updateSettings {
        val cur = hiddenDrawerSections.toMutableList()
        if (section in cur) cur.removeAll { it == section } else cur.add(section)
        copy(hiddenDrawerSections = cur.distinct())
    }
}

fun LauncherStateHolder.addDockToken(token: String): Boolean {
    if (!DockTokens.isValidToken(token)) return false
    var added = false
    updateSettings {
        val current = DockTokens.sanitize(dockTokens)
        if (token in current || current.size >= DockTokens.MAX_TOKENS) {
            this
        } else {
            added = true
            copy(dockTokens = current + token)
        }
    }
    return added
}

fun LauncherStateHolder.removeDockToken(token: String): Boolean {
    var removed = false
    updateSettings {
        val current = DockTokens.sanitize(dockTokens)
        if (token !in current || current.size <= 1) {
            this
        } else {
            removed = true
            copy(dockTokens = current.filterNot { it == token })
        }
    }
    return removed
}

fun LauncherStateHolder.moveDockToken(token: String, delta: Int) {
    if (delta == 0) return
    updateSettings {
        val current = DockTokens.sanitize(dockTokens).toMutableList()
        val idx = current.indexOf(token)
        val targetIdx = (idx + delta).coerceIn(0, current.lastIndex)
        if (idx < 0 || idx == targetIdx) return@updateSettings this
        val moved = current.removeAt(idx)
        current.add(targetIdx, moved)
        copy(dockTokens = current)
    }
}

fun LauncherStateHolder.resetDockToDefaults() {
    updateSettings {
        copy(
            dockTokens = DockTokens.DEFAULT_TOKENS,
            dockShowBackground = false,
            dockIconSizePercent = DockAppearanceConfig.DEFAULT_ICON_SIZE_PERCENT
        )
    }
}

fun LauncherStateHolder.resetDrawerSectionsToDefaults() {
    updateSettings {
        copy(
            showDrawerSections = true,
            drawerSectionOrder = DrawerBrowseSection.DEFAULT_ORDER,
            hiddenDrawerSections = emptyList()
        )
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
    apiKey: String,
    manualLocation: String,
    useFahrenheit: Boolean,
    updateIntervalMinutes: Int = state.settings.weatherUpdateIntervalMinutes,
    showFeelsLike: Boolean = state.settings.weatherShowFeelsLike,
    showHighLow: Boolean = state.settings.weatherShowHighLow,
    showHumidity: Boolean = state.settings.weatherShowHumidity,
    showPrecipitation: Boolean = state.settings.weatherShowPrecipitation,
    showWind: Boolean = state.settings.weatherShowWind,
    showSunrise: Boolean = state.settings.weatherShowSunrise,
    showSunset: Boolean = state.settings.weatherShowSunset,
    iconStyle: com.anu.launcher.model.WeatherIconStyle = state.settings.weatherIconStyle,
    provider: com.anu.launcher.model.WeatherProviderOption = state.settings.weatherProvider,
    openWeatherApiKey: String = state.settings.openWeatherApiKey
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
            weatherShowSunset = showSunset,
            weatherIconStyle = iconStyle
        )
    }
}

private fun nextWidgetPaddingOverride(currentRemovePadding: Boolean?, defaultZero: Boolean): Boolean? {
    val nextRemove = !(currentRemovePadding ?: defaultZero)
    return if (nextRemove == defaultZero) null else nextRemove
}

fun LauncherStateHolder.toggleHomeWidgetPadding(itemId: String) {
    update { current ->
        current.copy(
            pages = current.pages.map { page ->
                val defaultZero = page.removePadding || current.settings.widgetPaddingDp == 0
                page.copy(
                    items = page.items.map { item ->
                        when {
                            item is HomeItem.Widget && item.id == itemId ->
                                item.copy(removePadding = nextWidgetPaddingOverride(item.removePadding, defaultZero))
                            item is HomeItem.BuiltinWidget && item.id == itemId ->
                                item.copy(removePadding = nextWidgetPaddingOverride(item.removePadding, defaultZero))
                            else -> item
                        }
                    }
                )
            }
        )
    }
}

fun LauncherStateHolder.toggleFolderWidgetPadding(folderId: String, folderWidgetId: String) {
    update { current ->
        val folder = current.folders[folderId] ?: return@update current
        val defaultZero = current.settings.widgetPaddingDp == 0
        val nextWidgets = folder.widgets.map { fw ->
            if (fw.id == folderWidgetId) {
                fw.copy(removePadding = nextWidgetPaddingOverride(fw.removePadding, defaultZero))
            } else {
                fw
            }
        }
        current.copy(folders = current.folders + (folderId to folder.copy(widgets = nextWidgets)))
    }
}

fun LauncherStateHolder.recordAppLaunch(appKey: String, nowMillis: Long = System.currentTimeMillis()) {
    if (appKey.isBlank()) return
    update(debounceSaveMs = LauncherStateHolder.USAGE_SAVE_DEBOUNCE_MS) { current ->
        current.copy(usageStats = incrementUsageStat(current.usageStats, appKey, nowMillis))
    }
}

fun LauncherStateHolder.recordShortcutLaunch(shortcutId: String, nowMillis: Long = System.currentTimeMillis()) {
    if (shortcutId.isBlank() || shortcutId !in state.pinnedShortcuts) return
    val usageKey = UsageKeys.forShortcut(shortcutId)
    update(debounceSaveMs = LauncherStateHolder.USAGE_SAVE_DEBOUNCE_MS) { current ->
        current.copy(usageStats = incrementUsageStat(current.usageStats, usageKey, nowMillis))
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
        val usageKey = UsageKeys.forShortcut(targetId)
        current.copy(
            pinnedShortcuts = nextShortcuts,
            usageStats = incrementUsageStat(current.usageStats, usageKey, nowMillis)
        )
    }
    return resolvedId
}

fun LauncherStateHolder.recordContactInteraction(
    contact: CachedContact,
    nowMillis: Long = System.currentTimeMillis()
) {
    if (contact.lookupKey.isBlank()) return
    val usageKey = UsageKeys.forContact(contact.lookupKey)
    update(debounceSaveMs = LauncherStateHolder.USAGE_SAVE_DEBOUNCE_MS) { current ->
        current.copy(
            cachedContacts = current.cachedContacts + (contact.lookupKey to contact),
            usageStats = incrementUsageStat(current.usageStats, usageKey, nowMillis)
        )
    }
}

fun LauncherStateHolder.recordFolderOpen(folderId: String, nowMillis: Long = System.currentTimeMillis()) {
    if (folderId.isBlank() || SmartFolders.isSmartFolder(folderId) || folderId !in state.folders) return
    val usageKey = UsageKeys.forFolder(folderId)
    update(debounceSaveMs = LauncherStateHolder.USAGE_SAVE_DEBOUNCE_MS) { current ->
        current.copy(usageStats = incrementUsageStat(current.usageStats, usageKey, nowMillis))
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

fun LauncherStateHolder.removeFromFrequent(usageKey: String) {
    if (usageKey.isBlank()) return
    val nowMillis = System.currentTimeMillis()
    update { current ->
        current.copy(usageStats = resetUsageMapEntry(current.usageStats, usageKey, nowMillis))
    }
}

fun LauncherStateHolder.resetItemUsage(usageKey: String?) {
    val cleanUsageKey = usageKey?.takeIf { it.isNotBlank() } ?: return
    val nowMillis = System.currentTimeMillis()
    update { current ->
        if (cleanUsageKey !in current.usageStats) return@update current
        current.copy(usageStats = resetUsageMapEntry(current.usageStats, cleanUsageKey, nowMillis))
    }
}

fun LauncherStateHolder.clearUsageHistory() {
    val nowMillis = System.currentTimeMillis()
    update { current ->
        current.copy(usageStats = clearUsageMapPreservingRecentLaunches(current.usageStats, nowMillis))
    }
}

private fun LauncherStateHolder.togglePinnedDrawerToken(
    resolveTokenAndHidden: (LauncherState) -> Pair<String, String>,
    onPinExtra: (LauncherState) -> LauncherState = { it }
): Boolean {
    var nowPinned = false
    update { current ->
        val (token, hiddenToken) = resolveTokenAndHidden(current)
        val currentOrder = current.orderedPinnedDrawerItemTokens()
        if (token in currentOrder) {
            nowPinned = false
            current.copy(pinnedDrawerItemOrder = currentOrder.filterNot { it == token })
        } else {
            nowPinned = true
            onPinExtra(current).copy(
                pinnedDrawerItemOrder = (currentOrder + token).distinct(),
                hiddenDrawerItemKeys = current.hiddenDrawerItemKeys - hiddenToken
            )
        }
    }
    return nowPinned
}

fun LauncherStateHolder.togglePinAppInDrawer(appKey: String): Boolean {
    if (appKey.isBlank()) return false
    val pair = DrawerPinnedItemKeys.forApp(appKey) to DrawerHiddenItemKeys.forApp(appKey)
    return togglePinnedDrawerToken(resolveTokenAndHidden = { pair })
}

fun LauncherStateHolder.togglePinShortcutInDrawer(shortcutId: String): Boolean {
    if (shortcutId.isBlank() || shortcutId !in state.pinnedShortcuts) return false
    val pair = DrawerPinnedItemKeys.forShortcut(shortcutId) to DrawerHiddenItemKeys.forShortcut(shortcutId)
    return togglePinnedDrawerToken(
        resolveTokenAndHidden = { pair },
        onPinExtra = { cur ->
            if (shortcutId in cur.drawerShortcutIds) cur
            else cur.copy(drawerShortcutIds = cur.drawerShortcutIds + shortcutId)
        }
    )
}

fun LauncherStateHolder.togglePinContactInDrawer(contact: CachedContact): Boolean {
    if (contact.lookupKey.isBlank()) return false
    var resolvedKey = contact.lookupKey
    return togglePinnedDrawerToken(
        resolveTokenAndHidden = { cur ->
            resolvedKey = if (contact.lookupKey in cur.cachedContacts) {
                contact.lookupKey
            } else {
                cur.cachedContacts.values.firstOrNull {
                    contact.contactId > 0L && it.contactId == contact.contactId
                }?.lookupKey ?: contact.lookupKey
            }
            DrawerPinnedItemKeys.forContact(resolvedKey) to DrawerHiddenItemKeys.forContact(resolvedKey)
        },
        onPinExtra = { cur ->
            cur.copy(cachedContacts = cur.cachedContacts + (resolvedKey to contact.copy(lookupKey = resolvedKey)))
        }
    )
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
            swipeUpHomeAction = HomeGestureAction.OPEN_SEARCH,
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
            transitionDurationMs = defaults.transitionDurationMs,
            themeFontStyle = defaults.themeFontStyle,
            themeTextScalePercent = defaults.themeTextScalePercent,
            themePrimaryTextOpacityPercent = defaults.themePrimaryTextOpacityPercent,
            themeSecondaryTextOpacityPercent = defaults.themeSecondaryTextOpacityPercent,
            homeTextOpacityPercent = defaults.homeTextOpacityPercent,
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
            transparentNavigationBar = defaults.transparentNavigationBar,
            themeColorOverrides = defaults.themeColorOverrides,
            surfaceColorOverrides = defaults.surfaceColorOverrides,
            lightThemeAdjustments = defaults.lightThemeAdjustments,
            darkThemeAdjustments = defaults.darkThemeAdjustments
        )
    }
}

private inline fun LauncherSettings.updateModeAdjustments(
    isDark: Boolean,
    transform: ThemeModeAdjustments.() -> ThemeModeAdjustments
): LauncherSettings = if (isDark) {
    copy(darkThemeAdjustments = darkThemeAdjustments.transform())
} else {
    copy(lightThemeAdjustments = lightThemeAdjustments.transform())
}

fun LauncherStateHolder.updateThemeSlotTone(
    isDark: Boolean,
    slot: ThemeToneSlot,
    tone: Int?,
    debounceSaveMs: Long = 0L
) {
    updateSettings(debounceSaveMs = debounceSaveMs) {
        updateModeAdjustments(isDark) {
            copy(colorOverrides = colorOverrides.withSlotTone(slot, tone))
        }
    }
}

fun LauncherStateHolder.updateThemeRoleSeedHue(
    isDark: Boolean,
    role: ThemeColorRole,
    hueDegrees: Int?,
    debounceSaveMs: Long = 0L
) {
    if (!role.supportsSeedTuning) return
    updateSettings(debounceSaveMs = debounceSaveMs) {
        updateModeAdjustments(isDark) {
            val cur = colorOverrides.seedFor(role)
            copy(
                colorOverrides = colorOverrides.withRoleSeedAdjustment(
                    role,
                    cur.copy(hueDegrees = hueDegrees)
                )
            )
        }
    }
}

fun LauncherStateHolder.updateThemeRoleSeedChroma(
    isDark: Boolean,
    role: ThemeColorRole,
    chromaPercent: Int?,
    debounceSaveMs: Long = 0L
) {
    if (!role.supportsSeedTuning) return
    updateSettings(debounceSaveMs = debounceSaveMs) {
        updateModeAdjustments(isDark) {
            val cur = colorOverrides.seedFor(role)
            copy(
                colorOverrides = colorOverrides.withRoleSeedAdjustment(
                    role,
                    cur.copy(chromaPercent = chromaPercent)
                )
            )
        }
    }
}

fun LauncherStateHolder.resetThemeRoleSeed(
    isDark: Boolean,
    role: ThemeColorRole
) {
    if (!role.supportsSeedTuning) return
    updateSettings {
        updateModeAdjustments(isDark) {
            copy(colorOverrides = colorOverrides.withRoleSeedAdjustment(role, ThemeRoleSeedAdjustment()))
        }
    }
}

fun LauncherStateHolder.resetThemeKeyColorRole(
    isDark: Boolean,
    role: ThemeColorRole
) {
    updateSettings {
        updateModeAdjustments(isDark) {
            copy(colorOverrides = colorOverrides.resetRole(role))
        }
    }
}

fun LauncherStateHolder.clearThemeColorOverrides(isDark: Boolean) {
    updateSettings {
        updateModeAdjustments(isDark) {
            copy(colorOverrides = ThemeColorOverrides())
        }
    }
}

fun LauncherStateHolder.updateSurfaceBackgroundTone(
    isDark: Boolean,
    target: LauncherSurfaceTarget,
    ref: KeyColorToneRef?,
    debounceSaveMs: Long = 0L
) {
    updateSettings(debounceSaveMs = debounceSaveMs) {
        updateModeAdjustments(isDark) {
            val cur = surfaceColorOverrides.forTarget(target).withoutTextScale()
            copy(surfaceColorOverrides = surfaceColorOverrides.withTarget(target, cur.copy(background = ref)))
        }
    }
}

fun LauncherStateHolder.updateSurfaceTextTone(
    isDark: Boolean,
    target: LauncherSurfaceTarget,
    ref: KeyColorToneRef?,
    debounceSaveMs: Long = 0L
) {
    updateSettings(debounceSaveMs = debounceSaveMs) {
        updateModeAdjustments(isDark) {
            val cur = surfaceColorOverrides.forTarget(target).withoutTextScale()
            copy(surfaceColorOverrides = surfaceColorOverrides.withTarget(target, cur.copy(text = ref)))
        }
    }
}

fun LauncherStateHolder.updateSurfaceSecondaryTextTone(
    isDark: Boolean,
    target: LauncherSurfaceTarget,
    ref: KeyColorToneRef?,
    debounceSaveMs: Long = 0L
) {
    updateSettings(debounceSaveMs = debounceSaveMs) {
        updateModeAdjustments(isDark) {
            val cur = surfaceColorOverrides.forTarget(target).withoutTextScale()
            copy(surfaceColorOverrides = surfaceColorOverrides.withTarget(target, cur.copy(secondaryText = ref)))
        }
    }
}

fun LauncherStateHolder.updateSurfaceAccentTextTone(
    isDark: Boolean,
    target: LauncherSurfaceTarget,
    ref: KeyColorToneRef?,
    debounceSaveMs: Long = 0L
) {
    updateSettings(debounceSaveMs = debounceSaveMs) {
        updateModeAdjustments(isDark) {
            val cur = surfaceColorOverrides.forTarget(target).withoutTextScale()
            copy(surfaceColorOverrides = surfaceColorOverrides.withTarget(target, cur.copy(accentText = ref)))
        }
    }
}

fun LauncherStateHolder.updateSurfaceBorderTone(
    isDark: Boolean,
    target: LauncherSurfaceTarget,
    ref: KeyColorToneRef?,
    debounceSaveMs: Long = 0L
) {
    updateSettings(debounceSaveMs = debounceSaveMs) {
        updateModeAdjustments(isDark) {
            val cur = surfaceColorOverrides.forTarget(target).withoutTextScale()
            copy(surfaceColorOverrides = surfaceColorOverrides.withTarget(target, cur.copy(border = ref)))
        }
    }
}

fun LauncherStateHolder.updateSurfaceBorderOpacity(
    isDark: Boolean,
    target: LauncherSurfaceTarget,
    opacityPercent: Int?,
    debounceSaveMs: Long = 0L
) {
    val clean = opacityPercent?.coerceIn(
        com.anu.launcher.model.ThemeAppearanceConfig.MIN_BORDER_OPACITY_PERCENT,
        com.anu.launcher.model.ThemeAppearanceConfig.MAX_BORDER_OPACITY_PERCENT
    )
    updateSettings(debounceSaveMs = debounceSaveMs) {
        updateModeAdjustments(isDark) {
            val cur = surfaceColorOverrides.forTarget(target).withoutTextScale()
            copy(surfaceColorOverrides = surfaceColorOverrides.withTarget(target, cur.copy(borderOpacityPercent = clean)))
        }
    }
}

fun LauncherStateHolder.updateSurfaceCornerRadiusDp(
    target: LauncherSurfaceTarget,
    cornerRadiusDp: Int?,
    debounceSaveMs: Long = 0L
) {
    val clean = cornerRadiusDp?.coerceIn(
        NotificationWidgetConfig.MIN_CORNER_RADIUS_DP,
        NotificationWidgetConfig.MAX_CORNER_RADIUS_DP
    )
    updateSettings(debounceSaveMs = debounceSaveMs) {
        val shared = surfaceColorOverrides.onlyTextScales()
        val cur = shared.forTarget(target)
        copy(surfaceColorOverrides = shared.withTarget(target, cur.copy(cornerRadiusDp = clean)))
    }
}

fun LauncherStateHolder.updateSurfaceTextScalePercent(
    target: LauncherSurfaceTarget,
    scalePercent: Int?,
    debounceSaveMs: Long = 0L
) {
    val clean = scalePercent
        ?.coerceIn(
            com.anu.launcher.model.ThemeAppearanceConfig.MIN_SURFACE_TEXT_SCALE_PERCENT,
            com.anu.launcher.model.ThemeAppearanceConfig.MAX_SURFACE_TEXT_SCALE_PERCENT
        )
        ?.takeIf { it != com.anu.launcher.model.ThemeAppearanceConfig.DEFAULT_TEXT_SCALE_PERCENT }
    updateSettings(debounceSaveMs = debounceSaveMs) {
        val shared = surfaceColorOverrides.onlyTextScales()
        val cur = shared.forTarget(target)
        copy(surfaceColorOverrides = shared.withTarget(target, cur.copy(textScalePercent = clean)))
    }
}

fun LauncherStateHolder.updateSurfaceBackgroundOpacity(
    isDark: Boolean,
    target: LauncherSurfaceTarget,
    opacityPercent: Int?,
    debounceSaveMs: Long = 0L
) {
    val clean = opacityPercent?.coerceIn(
        com.anu.launcher.model.ThemeAppearanceConfig.MIN_SURFACE_OVERRIDE_OPACITY_PERCENT,
        com.anu.launcher.model.ThemeAppearanceConfig.MAX_SURFACE_OVERRIDE_OPACITY_PERCENT
    )
    updateSettings(debounceSaveMs = debounceSaveMs) {
        updateModeAdjustments(isDark) {
            val cur = surfaceColorOverrides.forTarget(target).withoutTextScale()
            copy(surfaceColorOverrides = surfaceColorOverrides.withTarget(target, cur.copy(backgroundOpacityPercent = clean)))
        }
    }
}

fun LauncherStateHolder.updateSurfaceTextOpacity(
    isDark: Boolean,
    target: LauncherSurfaceTarget,
    opacityPercent: Int?,
    debounceSaveMs: Long = 0L
) {
    val clean = opacityPercent?.coerceIn(
        com.anu.launcher.model.ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT,
        com.anu.launcher.model.ThemeAppearanceConfig.MAX_TEXT_OPACITY_PERCENT
    )
    updateSettings(debounceSaveMs = debounceSaveMs) {
        updateModeAdjustments(isDark) {
            val cur = surfaceColorOverrides.forTarget(target).withoutTextScale()
            copy(surfaceColorOverrides = surfaceColorOverrides.withTarget(target, cur.copy(textOpacityPercent = clean)))
        }
    }
}

fun LauncherStateHolder.updateSurfaceSecondaryTextOpacity(
    isDark: Boolean,
    target: LauncherSurfaceTarget,
    opacityPercent: Int?,
    debounceSaveMs: Long = 0L
) {
    val clean = opacityPercent?.coerceIn(
        com.anu.launcher.model.ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT,
        com.anu.launcher.model.ThemeAppearanceConfig.MAX_TEXT_OPACITY_PERCENT
    )
    updateSettings(debounceSaveMs = debounceSaveMs) {
        updateModeAdjustments(isDark) {
            val cur = surfaceColorOverrides.forTarget(target).withoutTextScale()
            copy(surfaceColorOverrides = surfaceColorOverrides.withTarget(target, cur.copy(secondaryTextOpacityPercent = clean)))
        }
    }
}

fun LauncherStateHolder.updateSurfaceAccentTextOpacity(
    isDark: Boolean,
    target: LauncherSurfaceTarget,
    opacityPercent: Int?,
    debounceSaveMs: Long = 0L
) {
    val clean = opacityPercent?.coerceIn(
        com.anu.launcher.model.ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT,
        com.anu.launcher.model.ThemeAppearanceConfig.MAX_TEXT_OPACITY_PERCENT
    )
    updateSettings(debounceSaveMs = debounceSaveMs) {
        updateModeAdjustments(isDark) {
            val cur = surfaceColorOverrides.forTarget(target).withoutTextScale()
            copy(surfaceColorOverrides = surfaceColorOverrides.withTarget(target, cur.copy(accentTextOpacityPercent = clean)))
        }
    }
}

fun LauncherStateHolder.updateModeSurfaceOpacityPercent(
    isDark: Boolean,
    opacityPercent: Int?,
    debounceSaveMs: Long = 0L
) {
    val clean = opacityPercent?.coerceIn(
        com.anu.launcher.model.ThemeAppearanceConfig.MIN_SURFACE_OPACITY_PERCENT,
        com.anu.launcher.model.ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT
    )
    updateSettings(debounceSaveMs = debounceSaveMs) {
        updateModeAdjustments(isDark) {
            copy(surfaceOpacityPercent = clean)
        }
    }
}

fun LauncherStateHolder.updateModePrimaryTextOpacity(
    isDark: Boolean,
    opacityPercent: Int?,
    debounceSaveMs: Long = 0L
) {
    val clean = opacityPercent?.coerceIn(
        com.anu.launcher.model.ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT,
        com.anu.launcher.model.ThemeAppearanceConfig.MAX_TEXT_OPACITY_PERCENT
    )
    updateSettings(debounceSaveMs = debounceSaveMs) {
        updateModeAdjustments(isDark) {
            copy(primaryTextOpacityPercent = clean)
        }
    }
}

fun LauncherStateHolder.updateModeSecondaryTextOpacity(
    isDark: Boolean,
    opacityPercent: Int?,
    debounceSaveMs: Long = 0L
) {
    val clean = opacityPercent?.coerceIn(
        com.anu.launcher.model.ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT,
        com.anu.launcher.model.ThemeAppearanceConfig.MAX_TEXT_OPACITY_PERCENT
    )
    updateSettings(debounceSaveMs = debounceSaveMs) {
        updateModeAdjustments(isDark) {
            copy(secondaryTextOpacityPercent = clean)
        }
    }
}

fun LauncherStateHolder.updateModeHomeTextOpacity(
    isDark: Boolean,
    opacityPercent: Int?,
    debounceSaveMs: Long = 0L
) {
    val clean = opacityPercent?.coerceIn(
        com.anu.launcher.model.ThemeAppearanceConfig.MIN_TEXT_OPACITY_PERCENT,
        com.anu.launcher.model.ThemeAppearanceConfig.MAX_TEXT_OPACITY_PERCENT
    )
    updateSettings(debounceSaveMs = debounceSaveMs) {
        updateModeAdjustments(isDark) {
            copy(homeTextOpacityPercent = clean)
        }
    }
}

fun LauncherStateHolder.updateModeHomeTextColorMode(
    isDark: Boolean,
    mode: HomeTextColorMode
) {
    updateSettings {
        updateModeAdjustments(isDark) {
            copy(homeTextColorMode = mode)
        }
    }
}

fun LauncherStateHolder.updateModeHomeTextShadowStrength(
    isDark: Boolean,
    strengthPercent: Int?,
    debounceSaveMs: Long = 0L
) {
    val clean = strengthPercent?.coerceIn(
        com.anu.launcher.model.ThemeAppearanceConfig.MIN_HOME_TEXT_SHADOW_PERCENT,
        com.anu.launcher.model.ThemeAppearanceConfig.MAX_HOME_TEXT_SHADOW_PERCENT
    )
    updateSettings(debounceSaveMs = debounceSaveMs) {
        updateModeAdjustments(isDark) {
            copy(homeTextShadowStrengthPercent = clean)
        }
    }
}

fun LauncherStateHolder.resetSurfaceColorOverride(
    isDark: Boolean,
    target: LauncherSurfaceTarget
) {
    updateSettings {
        updateModeAdjustments(isDark) {
            copy(surfaceColorOverrides = surfaceColorOverrides.withTarget(target, SurfaceColorOverride()))
        }
    }
}

fun LauncherStateHolder.clearAllSurfaceColorOverrides(isDark: Boolean) {
    updateSettings {
        updateModeAdjustments(isDark) {
            copy(surfaceColorOverrides = LauncherSurfaceColorOverrides())
        }
    }
}

fun LauncherStateHolder.resetThemeModeAdjustments(isDark: Boolean) {
    updateSettings {
        updateModeAdjustments(isDark) { ThemeModeAdjustments() }
    }
}

fun LauncherStateHolder.mirrorThemeAdjustmentsToOppositeMode(fromDark: Boolean) {
    updateSettings {
        val source = themeAdjustmentsFor(fromDark)
        val inverted = source.invertedForOppositeMode()
        if (fromDark) {
            copy(lightThemeAdjustments = inverted)
        } else {
            copy(darkThemeAdjustments = inverted)
        }
    }
}

fun LauncherStateHolder.copySurfaceStyleToTargets(
    isDark: Boolean,
    source: LauncherSurfaceTarget,
    destinations: Set<LauncherSurfaceTarget>,
    includeTextScale: Boolean = false,
    includeCornerRadius: Boolean = false
) {
    val cleanDestinations = destinations.filterTo(LinkedHashSet()) { it != source }
    if (cleanDestinations.isEmpty()) return
    updateSettings {
        val srcOverride = themeAdjustmentsFor(isDark)
            .surfaceColorOverrides
            .forTarget(source)
            .withoutTextScale()
        val withModeUpdated = updateModeAdjustments(isDark) {
            var nextSurfaces = surfaceColorOverrides
            cleanDestinations.forEach { dest ->
                val adapted = srcOverride.copy(
                    secondaryText = if (dest.supportsSecondaryText) srcOverride.secondaryText else null,
                    secondaryTextOpacityPercent = if (dest.supportsSecondaryText) srcOverride.secondaryTextOpacityPercent else null,
                    accentText = if (dest.supportsAccentText) srcOverride.accentText else null,
                    accentTextOpacityPercent = if (dest.supportsAccentText) srcOverride.accentTextOpacityPercent else null,
                    textScalePercent = null,
                    cornerRadiusDp = null
                )
                nextSurfaces = nextSurfaces.withTarget(dest, adapted)
            }
            copy(surfaceColorOverrides = nextSurfaces)
        }
        if (includeTextScale || includeCornerRadius) {
            val shared = withModeUpdated.surfaceColorOverrides.onlyTextScales()
            val srcShared = shared.forTarget(source)
            var nextShared = shared
            cleanDestinations.forEach { dest ->
                val cur = nextShared.forTarget(dest)
                nextShared = nextShared.withTarget(
                    dest,
                    cur.copy(
                        textScalePercent = if (includeTextScale) srcShared.textScalePercent else cur.textScalePercent,
                        cornerRadiusDp = if (includeCornerRadius) srcShared.cornerRadiusDp else cur.cornerRadiusDp
                    )
                )
            }
            withModeUpdated.copy(surfaceColorOverrides = nextShared)
        } else {
            withModeUpdated
        }
    }
}

fun LauncherStateHolder.applyThemeEditorSnapshot(config: ThemePresetConfig) {
    val clean = config.sanitized()
    updateSettings { withAppliedThemePreset(clean) }
}

fun LauncherStateHolder.applyThemePresetConfig(config: ThemePresetConfig) {
    val clean = config.sanitized()
    updateSettings { withAppliedThemePreset(clean) }
}

fun LauncherStateHolder.saveCurrentThemeAsPreset(
    name: String,
    overwriteId: String? = null
): SavedThemePreset {
    val cleanName = name.trim()
        .take(ThemeAppearanceConfig.MAX_THEME_PRESET_NAME_LENGTH)
        .ifBlank { "Custom Theme" }
    val preset = SavedThemePreset(
        id = overwriteId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
        name = cleanName,
        createdAtMillis = System.currentTimeMillis(),
        config = state.settings.toThemePresetConfig().sanitized()
    )
    update { current ->
        val existingIdx = current.savedThemePresets.indexOfFirst { it.id == preset.id }
        val next = if (existingIdx >= 0) {
            current.savedThemePresets.mapIndexed { idx, p -> if (idx == existingIdx) preset else p }
        } else {
            (listOf(preset) + current.savedThemePresets).take(ThemeAppearanceConfig.MAX_SAVED_THEME_PRESETS)
        }
        current.copy(savedThemePresets = next)
    }
    return preset
}

fun LauncherStateHolder.renameThemePreset(
    presetId: String,
    newName: String
) {
    val cleanName = newName.trim()
        .take(ThemeAppearanceConfig.MAX_THEME_PRESET_NAME_LENGTH)
    if (cleanName.isEmpty()) return
    update { current ->
        current.copy(
            savedThemePresets = current.savedThemePresets.map { p ->
                if (p.id == presetId) p.copy(name = cleanName) else p
            }
        )
    }
}

fun LauncherStateHolder.deleteThemePreset(presetId: String) {
    update { current ->
        current.copy(
            savedThemePresets = current.savedThemePresets.filterNot { it.id == presetId }
        )
    }
}

fun LauncherStateHolder.importThemePreset(
    name: String,
    config: ThemePresetConfig,
    applyImmediately: Boolean,
    saveAsPreset: Boolean
): SavedThemePreset? {
    val cleanConfig = config.sanitized()
    val cleanName = name.trim()
        .take(ThemeAppearanceConfig.MAX_THEME_PRESET_NAME_LENGTH)
        .ifBlank { "Imported Theme" }
    val saved = if (saveAsPreset) {
        SavedThemePreset(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            createdAtMillis = System.currentTimeMillis(),
            config = cleanConfig
        )
    } else {
        null
    }
    update { current ->
        var next = current
        if (applyImmediately) {
            next = next.copy(settings = next.settings.withAppliedThemePreset(cleanConfig))
        }
        if (saved != null) {
            next = next.copy(
                savedThemePresets = (listOf(saved) + next.savedThemePresets)
                    .distinctBy { it.id }
                    .take(ThemeAppearanceConfig.MAX_SAVED_THEME_PRESETS)
            )
        }
        next
    }
    return saved
}

fun LauncherStateHolder.resetAllSettingsToDefaults(keepWeatherApiKeys: Boolean = true) {
    val defaults = LauncherSettings()
    update { current ->
        val nextSettings = if (keepWeatherApiKeys) {
            defaults.copy(weatherApiKey = current.settings.weatherApiKey)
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

fun LauncherStateHolder.setPageRemovePadding(pageIndex: Int, enabled: Boolean) {
    if (pageIndex !in state.pages.indices) return
    if (state.pages[pageIndex].removePadding == enabled) return
    LauncherLogger.d("LauncherStateHolder", "Page $pageIndex removePadding=$enabled")
    update { current ->
        current.copy(
            pages = current.pages.mapIndexed { idx, p ->
                if (idx != pageIndex) {
                    p
                } else {
                    p.copy(
                        removePadding = enabled,
                        items = p.items.map { item ->
                            when (item) {
                                is HomeItem.Widget -> if (item.removePadding != null) item.copy(removePadding = null) else item
                                is HomeItem.BuiltinWidget -> if (item.removePadding != null) item.copy(removePadding = null) else item
                                else -> item
                            }
                        }
                    )
                }
            }
        )
    }
}


