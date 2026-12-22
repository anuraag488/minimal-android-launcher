package com.anu.launcher.ui.components

import com.anu.launcher.model.BuiltinWidgetType

import com.anu.launcher.model.ThemeAppearanceConfig

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.IconAppearanceConfig
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.ui.theme.LocalLauncherPalette
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.IconButton
import com.anu.launcher.model.BadgeCornerPosition
import com.anu.launcher.model.IconBadgeConfig
import com.anu.launcher.model.IconBadgeType
import com.anu.launcher.model.CompactChipConfig
import com.anu.launcher.data.moveIconBadgeOrder
import com.anu.launcher.data.resetIconBadgesToDefaults
import com.anu.launcher.data.setBadgeCorner
import androidx.compose.ui.platform.LocalContext
import com.anu.launcher.ui.theme.WallpaperBlurRepository

@Composable
internal fun IconsAppearanceSettingsSection(
    stateHolder: LauncherStateHolder,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val settings = stateHolder.state.settings
    val palette = LocalLauncherPalette.current
    CollapsibleSettingsSection(
        iconRes = R.drawable.ic_apps,
        title = "Icons, Chips & Badges",
        summary = summary,
        expanded = expanded,
        onToggle = onToggle
    ) {
        SettingsGroupSubheader("Icons", addTopDivider = false)
        SettingSliderRow(
            title = "Icon size",
            subtitle = "Scale icons across Home, Drawer, and Folders (auto-fits cell width)",
            value = settings.iconSizePercent,
            min = IconAppearanceConfig.MIN_SIZE_PERCENT,
            max = IconAppearanceConfig.MAX_SIZE_PERCENT,
            step = IconAppearanceConfig.SIZE_STEP_PERCENT,
            valueSuffix = "%",
            onValueChange = { stateHolder.setIconSizePercent(it) }
        )

        SettingSliderRow(
            title = "Icon label size",
            subtitle = "Adjust app, folder, shortcut, and contact label text size everywhere",
            value = settings.iconLabelSizeSp,
            min = IconAppearanceConfig.MIN_LABEL_SIZE_SP,
            max = IconAppearanceConfig.MAX_LABEL_SIZE_SP,
            step = IconAppearanceConfig.LABEL_SIZE_STEP_SP,
            valueSuffix = "sp",
            onValueChange = { stateHolder.setIconLabelSizeSp(it) }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Icon label background",
            subtitle = "Show a subtle rounded backdrop behind app, folder, shortcut, and contact labels",
            checked = settings.showIconLabelBackground,
            onCheckedChange = { stateHolder.updateSettings { copy(showIconLabelBackground = it) } }
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Icon shape",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Spacer(modifier = Modifier.height(8.dp))

        IconShapePickerGrid(
            selectedShape = settings.iconShape,
            onSelectShape = { stateHolder.updateSettings { copy(iconShape = it) } }
        )

        Spacer(modifier = Modifier.height(10.dp))

        SettingToggleRow(
            title = "Normalize icon sizes",
            subtitle = "Balance visual size across adaptive apps, padded icons, legacy icons, shortcuts, and folders",
            checked = settings.normalizeIconSizes,
            onCheckedChange = { stateHolder.updateSettings { copy(normalizeIconSizes = it) } }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Reshape legacy icons",
            subtitle = "Clip or place older non-adaptive icons onto a matching shaped plate so every icon shares the same shape",
            checked = settings.reshapeLegacyIcons,
            onCheckedChange = { stateHolder.updateSettings { copy(reshapeLegacyIcons = it) } }
        )

        SettingsGroupSubheader("Compact Chips")
        SettingSliderRow(
            title = "Compact chip size",
            subtitle = "Scale compact chips across App Drawer, Recently Used & Smart Hub containers",
            value = settings.compactChipSizePercent,
            min = CompactChipConfig.MIN_SIZE_PERCENT,
            max = CompactChipConfig.MAX_SIZE_PERCENT,
            step = CompactChipConfig.SIZE_STEP_PERCENT,
            valueSuffix = "%",
            onValueChange = { stateHolder.setCompactChipSizePercent(it) }
        )

        SettingSliderRow(
            title = "Compact chip corner radius",
            subtitle = "Roundness of compact chips across App Drawer, Recently Used & Smart Hub containers",
            value = settings.compactChipCornerRadiusDp,
            min = CompactChipConfig.MIN_CORNER_RADIUS_DP,
            max = CompactChipConfig.MAX_CORNER_RADIUS_DP,
            step = CompactChipConfig.CORNER_RADIUS_STEP_DP,
            valueSuffix = "dp",
            onValueChange = { stateHolder.setCompactChipCornerRadiusDp(it) }
        )

        SettingsGroupSubheader("Badges & Pills")
        Text(
            text = "Resize pin, count, link & shortcut pills, reorder chip pills, pick icon tile corners, and toggle shortcut owner badges",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )

        Spacer(modifier = Modifier.height(8.dp))

        SettingToggleRow(
            title = "Show shortcut owner badge",
            subtitle = "Display the parent app / shortcut badge on pinned shortcut icons and compact chips",
            checked = settings.showShortcutOwnerBadge,
            onCheckedChange = { stateHolder.updateSettings { copy(showShortcutOwnerBadge = it) } }
        )

        Spacer(modifier = Modifier.height(8.dp))

        val orderedBadges = remember(settings.iconBadgeOrder) {
            IconBadgeType.sanitizeOrder(settings.iconBadgeOrder)
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.cardSurfaceSubtle)
                .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Pill order (compact chips) & corner (icon tiles)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.primary
            )
            orderedBadges.forEachIndexed { idx, badge ->
                val currentCorner = when (badge) {
                    IconBadgeType.PIN -> settings.pinBadgeCorner
                    IconBadgeType.COUNT -> settings.countBadgeCorner
                    IconBadgeType.LINK -> settings.linkBadgeCorner
                    IconBadgeType.SHORTCUT -> settings.shortcutBadgeCorner
                }
                val badgeIconRes = when (badge) {
                    IconBadgeType.PIN -> R.drawable.ic_pin
                    IconBadgeType.COUNT -> R.drawable.ic_notifications
                    IconBadgeType.LINK -> R.drawable.ic_link
                    IconBadgeType.SHORTCUT -> R.drawable.ic_shortcut
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(badgeIconRes),
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = badge.label,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BadgeCornerPosition.entries.forEach { corner ->
                            val isSel = corner == currentCorner
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isSel) palette.primaryContainer else palette.cardSurfaceElevated)
                                    .border(
                                        width = if (isSel) 1.dp else 0.75.dp,
                                        color = if (isSel) palette.primary else palette.borderSubtle,
                                        shape = RoundedCornerShape(6.dp)
                                    )
                                    .clickable { stateHolder.setBadgeCorner(badge, corner) }
                                    .padding(horizontal = 6.dp, vertical = 3.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = corner.shortLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSel) palette.onPrimaryContainer else palette.textMuted
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = { stateHolder.moveIconBadgeOrder(badge, -1) },
                        enabled = idx > 0,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_up),
                            contentDescription = "Move ${badge.label} earlier",
                            tint = if (idx > 0) palette.textSecondary else palette.textHint.copy(alpha = 0.35f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    IconButton(
                        onClick = { stateHolder.moveIconBadgeOrder(badge, +1) },
                        enabled = idx < orderedBadges.lastIndex,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_down),
                            contentDescription = "Move ${badge.label} later",
                            tint = if (idx < orderedBadges.lastIndex) palette.textSecondary else palette.textHint.copy(alpha = 0.35f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        SettingSliderRow(
            title = "Badge & pill size",
            subtitle = "Scale pin, count, link & shortcut pills on icon tiles and compact chips",
            value = settings.iconBadgeSizePercent,
            min = IconBadgeConfig.MIN_SIZE_PERCENT,
            max = IconBadgeConfig.MAX_SIZE_PERCENT,
            step = IconBadgeConfig.SIZE_STEP_PERCENT,
            valueSuffix = "%",
            onValueChange = { stateHolder.setIconBadgeSizePercent(it) }
        )

        val isCustomBadges = settings.iconBadgeSizePercent != IconBadgeConfig.DEFAULT_SIZE_PERCENT ||
            orderedBadges != IconBadgeType.DEFAULT_ORDER ||
            settings.pinBadgeCorner != IconBadgeConfig.DEFAULT_PIN_CORNER ||
            settings.countBadgeCorner != IconBadgeConfig.DEFAULT_COUNT_CORNER ||
            settings.linkBadgeCorner != IconBadgeConfig.DEFAULT_LINK_CORNER ||
            settings.shortcutBadgeCorner != IconBadgeConfig.DEFAULT_SHORTCUT_CORNER ||
            !settings.showShortcutOwnerBadge

        if (isCustomBadges) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = { stateHolder.resetIconBadgesToDefaults() }) {
                    Text("Reset badges & pills", color = palette.primary)
                }
            }
        }
    }
}

@Composable
internal fun SmartHubSettingsSection(
    stateHolder: LauncherStateHolder,
    uiCallbacks: LauncherSettingsUiCallbacks,
    @Suppress("UNUSED_PARAMETER") hasLockAccessibility: Boolean = false,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val context = LocalContext.current
    val launcherState = stateHolder.state
    val settings = launcherState.settings
    val smartHubContainerCount = launcherState.smartHubContainers.count { it.enabled }
    val smartHubWidgetCount = launcherState.smartHubWidgets.count { it.enabled }
    val smartHubBuiltinCount = launcherState.smartHubBuiltins.count { it.enabled }
    CollapsibleSettingsSection(
        iconRes = R.drawable.ic_widgets,
        title = "Smart Hub",
        summary = summary,
        expanded = expanded,
        onToggle = onToggle
    ) {
        val placedHubs = remember(launcherState.pages) {
            buildList {
                launcherState.pages.forEachIndexed { pageIdx, page ->
                    page.items.filterIsInstance<HomeItem.SmartHub>().forEach { card ->
                        add(pageIdx to card)
                    }
                }
            }
        }
        if (placedHubs.isNotEmpty()) {
            SettingsGroupSubheader("Placed Smart Hub Widgets", addTopDivider = false)
            placedHubs.forEachIndexed { idx, (pageIdx, hubCard) ->
                val activeHubBuiltins = launcherState.activeBuiltinsForHub(hubCard)
                val cCount = hubCard.enabledContainerIdsOverride?.size ?: smartHubContainerCount
                val wCount = hubCard.enabledHubWidgetIdsOverride?.size ?: smartHubWidgetCount
                val activeParts = buildList {
                    activeHubBuiltins.take(3).forEach { bw -> add(bw.title) }
                    if (activeHubBuiltins.size > 3) add("+${activeHubBuiltins.size - 3} more")
                    if (cCount > 0) add("$cCount container${if (cCount == 1) "" else "s"}")
                    if (wCount > 0) add("$wCount canvas${if (wCount == 1) "" else "es"}")
                }
                val hubSummary = if (activeParts.isEmpty()) {
                    "Page ${pageIdx + 1} • Empty"
                } else {
                    "Page ${pageIdx + 1} • ${activeParts.joinToString(", ")}"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.cardSurfaceSubtle)
                        .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                        .clickable {
                            onDismiss()
                            uiCallbacks.onOpenSmartHubSectionsForCard(hubCard.id)
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_widgets),
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (placedHubs.size > 1) "Smart Hub ${idx + 1}" else "Smart Hub",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = hubSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(
                        onClick = {
                            onDismiss()
                            uiCallbacks.onOpenSmartHubSectionsForCard(hubCard.id)
                        }
                    ) {
                        Text("Sections", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                    }
                    TextButton(
                        onClick = {
                            onDismiss()
                            uiCallbacks.onCustomizeSmartHubCard(hubCard.id)
                        }
                    ) {
                        Text("Style", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    }
                }
            }
        }

        SettingsGroupSubheader(
            title = if (placedHubs.isNotEmpty()) "Global Defaults & Shared Library" else "Sections, Built-in Widgets & Containers",
            addTopDivider = placedHubs.isNotEmpty()
        )
        val hubCustomCounts = buildList {
            if (smartHubBuiltinCount > 0) add("$smartHubBuiltinCount built-in${if (smartHubBuiltinCount == 1) "" else "s"}")
            if (smartHubContainerCount > 0) add("$smartHubContainerCount container${if (smartHubContainerCount == 1) "" else "s"}")
            if (smartHubWidgetCount > 0) add("$smartHubWidgetCount canvas${if (smartHubWidgetCount == 1) "" else "es"}")
        }.joinToString(", ")
        ActionMenuRow(
            iconRes = R.drawable.ic_apps,
            label = if (placedHubs.isNotEmpty()) {
                if (hubCustomCounts.isNotEmpty()) "Shared containers & global defaults ($hubCustomCounts)"
                else "Shared containers & global defaults"
            } else if (hubCustomCounts.isNotEmpty()) {
                "Smart Hub sections, built-in widgets & containers ($hubCustomCounts)"
            } else {
                "Smart Hub sections, built-in widgets & containers"
            },
            tint = palette.primary
        ) {
            onDismiss()
            uiCallbacks.onOpenSmartHubSectionsForCard(null)
        }

        SettingsGroupSubheader("Smart Hub Layout & Behavior")

        SettingToggleRow(
            title = "Auto-collapse containers on Back press",
            subtitle = "Pressing Back collapses expanded Smart Hub containers & widgets that have Auto-collapse enabled",
            checked = settings.collapseAutoCollapseContainersOnBack,
            onCheckedChange = { stateHolder.updateSettings { copy(collapseAutoCollapseContainersOnBack = it) } }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Stick container headers while scrolling",
            subtitle = "Keep container and expanded notification group headers pinned at the top until completely scrolled past",
            checked = settings.smartHubStickyContainerHeaders,
            onCheckedChange = { stateHolder.updateSettings { copy(smartHubStickyContainerHeaders = it) } }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Pin scrolled headers collapsed at top",
            subtitle = "Keep scrolled-past container headers pinned collapsed at the top of Smart Hub (tap any header to jump back to it)",
            checked = settings.smartHubPinCollapsedScrolledHeaders,
            onCheckedChange = { stateHolder.updateSettings { copy(smartHubPinCollapsedScrolledHeaders = it) } }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingSliderRow(
            title = "Smart Hub container spacing",
            subtitle = "Vertical gap between Weather/Calendar, Notifications, Quick Containers & Widgets",
            value = settings.smartHubContainerSpacingDp,
            min = NotificationWidgetConfig.MIN_CONTAINER_SPACING_DP,
            max = NotificationWidgetConfig.MAX_CONTAINER_SPACING_DP,
            step = NotificationWidgetConfig.CONTAINER_SPACING_STEP_DP,
            valueSuffix = "dp",
            onValueChange = { stateHolder.setSmartHubContainerSpacingDp(it) }
        )

        Spacer(modifier = Modifier.height(6.dp))

        if (!settings.hideSmartHubBackground) {
            SettingSliderRow(
                title = "Smart Hub card padding",
                subtitle = "Inner padding around content inside Smart Hub (0dp = flush edges)",
                value = settings.smartHubPaddingDp,
                min = NotificationWidgetConfig.MIN_CARD_PADDING_DP,
                max = NotificationWidgetConfig.MAX_CARD_PADDING_DP,
                step = NotificationWidgetConfig.CARD_PADDING_STEP_DP,
                valueSuffix = "dp",
                onValueChange = { stateHolder.setSmartHubPaddingDp(it) }
            )

            Spacer(modifier = Modifier.height(6.dp))
        }

        SettingToggleRow(
            title = "Hide Smart Hub background",
            subtitle = "Remove the outer Smart Hub frame & border so Weather, Notifications, Containers & Widgets float separately with the same card styling",
            checked = settings.hideSmartHubBackground,
            onCheckedChange = { stateHolder.updateSettings { copy(hideSmartHubBackground = it) } }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Blur Smart Hub",
            subtitle = if (settings.widgetBlurEnabled) {
                "Apply vibrant wallpaper blur behind Smart Hub and its section cards"
            } else {
                "Apply vibrant wallpaper blur behind Smart Hub (enabling turns on Vibrant wallpaper blur in Theme)"
            },
            checked = settings.blurSmartHubBackground && settings.widgetBlurEnabled,
            onCheckedChange = { enabled ->
                stateHolder.updateSettings {
                    if (enabled) {
                        val nextOpacity = if (!transparentSurfaces && surfaceOpacityPercent >= ThemeAppearanceConfig.MAX_SURFACE_OPACITY_PERCENT) {
                            ThemeAppearanceConfig.DEFAULT_SURFACE_OPACITY_PERCENT
                        } else {
                            surfaceOpacityPercent
                        }
                        copy(
                            blurSmartHubBackground = true,
                            widgetBlurEnabled = true,
                            surfaceOpacityPercent = nextOpacity
                        )
                    } else {
                        copy(blurSmartHubBackground = false)
                    }
                }
                if (enabled && !WallpaperBlurRepository.hasWallpaperReadAccess(context)) {
                    uiCallbacks.onRequestWallpaperBlurPermission()
                }
            }
        )

    }
}

@Composable
internal fun FloatingSearchSettingsSection(
    stateHolder: LauncherStateHolder,
    uiCallbacks: LauncherSettingsUiCallbacks,
    hasLockAccessibility: Boolean,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDismiss: () -> Unit
) { /* standalone_floating_search_section */
    val settings = stateHolder.state.settings
    CollapsibleSettingsSection(
        iconRes = R.drawable.ic_search,
        title = "Floating Search",
        summary = summary,
        expanded = expanded,
        onToggle = onToggle
    ) {
        SharedFloatingSearchControls(
            settings = settings,
            stateHolder = stateHolder,
            showLockAccessibilityStatus = true,
            hasLockAccessibility = hasLockAccessibility,
            onOpenAccessibilitySettings = {
                onDismiss()
                uiCallbacks.onOpenAccessibilitySettings()
            },
            onEnterMoveMode = {
                onDismiss()
                uiCallbacks.onMoveFloatingSearch()
            },
            showSlideTip = true
        )
    }
}

@Composable
internal fun NotificationsSettingsSection(
    stateHolder: LauncherStateHolder,
    uiCallbacks: LauncherSettingsUiCallbacks,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val launcherState = stateHolder.state
    val settings = launcherState.settings
    val enabledRulesCount = launcherState.notificationRules.count { it.enabled }

    CollapsibleSettingsSection(
        iconRes = R.drawable.ic_notifications,
        title = "Notifications & Weather",
        summary = summary,
        expanded = expanded,
        onToggle = onToggle
    ) {
        SettingsGroupSubheader("Notifications", addTopDivider = false)
        val notifSettingsLabel = buildString {
            append("Notifications widget & filter settings")
            val tags = buildList {
                if (settings.notificationIncludePackages.isNotEmpty()) add("only ${settings.notificationIncludePackages.size}")
                if (settings.notificationExcludePackages.isNotEmpty()) add("${settings.notificationExcludePackages.size} hidden")
                if (stateHolder.state.smartHubBuiltins.any { it.enabled && it.type == com.anu.launcher.model.BuiltinWidgetType.NOTIFICATIONS && it.pinnedAtTop }) add("pinned")
            }
            if (tags.isNotEmpty()) append(" (${tags.joinToString(", ")})")
        }
        ActionMenuRow(
            iconRes = R.drawable.ic_notifications,
            label = notifSettingsLabel,
            tint = palette.primary
        ) {
            onDismiss()
            uiCallbacks.onOpenNotificationsContainerSettings()
        }

        ActionMenuRow(
            iconRes = R.drawable.ic_filter_list,
            label = if (enabledRulesCount > 0) {
                "Notification rules ($enabledRulesCount active)"
            } else {
                "Notification rules & auto-OTP"
            }
        ) {
            onDismiss()
            uiCallbacks.onOpenNotificationRules()
        }

        ActionMenuRow(
            iconRes = R.drawable.ic_history,
            label = "Notification history"
        ) {
            onDismiss()
            uiCallbacks.onOpenNotificationHistory()
        }

        SettingsGroupSubheader("App Badges & Tap")
        SettingToggleRow(
            title = "Show notification count badges",
            subtitle = "Show numeric counts on app & folder icons (obeys rules) and show notified apps in App Drawer",
            checked = settings.showNotificationBadges,
            onCheckedChange = { stateHolder.updateSettings { copy(showNotificationBadges = it) } }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Show notification dialog on app tap",
            subtitle = "Tapping an app with active notifications opens its notifications with swipe actions & a Launch button",
            checked = settings.openNotificationDialogOnAppTap,
            onCheckedChange = { stateHolder.updateSettings { copy(openNotificationDialogOnAppTap = it) } }
        )

        SettingsGroupSubheader("Weather & Calendar")
        val wcLabel = buildString {
            append("Weather & Calendar settings")
            val tags = buildList {
                if (settings.showWeatherInSmartHub) add(if (settings.weatherUseFahrenheit) "°F" else "°C")
                if (settings.showCalendarInSmartHub) add("${settings.calendarEventCount} events")
                if (stateHolder.state.smartHubBuiltins.any { it.enabled && it.type == com.anu.launcher.model.BuiltinWidgetType.WEATHER_CALENDAR && it.pinnedAtTop }) add("pinned")
            }
            if (tags.isNotEmpty()) append(" (${tags.joinToString(", ")})")
        }
        ActionMenuRow(
            iconRes = R.drawable.ic_weather,
            label = wcLabel,
            tint = palette.primary
        ) {
            onDismiss()
            uiCallbacks.onOpenWeatherCalendarContainerSettings()
        }

        ActionMenuRow(
            iconRes = R.drawable.ic_settings,
            label = "Weather provider, API key & forecast"
        ) {
            onDismiss()
            uiCallbacks.onConfigureWeatherClick()
        }
    }
}
