package com.anu.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anu.launcher.R
import com.anu.launcher.data.LauncherStateHolder
import com.anu.launcher.model.HomeGestureAction
import com.anu.launcher.model.HomeItem
import com.anu.launcher.model.IconAppearanceConfig
import com.anu.launcher.model.FloatingSearchExtraButton
import com.anu.launcher.model.FloatingSearchGestureAction
import com.anu.launcher.model.NotificationCardSearchPosition
import com.anu.launcher.model.NotificationWidgetConfig
import com.anu.launcher.ui.theme.LocalLauncherPalette
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import com.anu.launcher.model.AppInfo
import com.anu.launcher.model.AppSearchMatcher
import com.anu.launcher.model.BadgeCornerPosition
import com.anu.launcher.model.HomeGestureSlot
import com.anu.launcher.model.IconBadgeConfig
import com.anu.launcher.model.IconBadgeType
import com.anu.launcher.model.CompactChipConfig
import com.anu.launcher.model.PinnedShortcut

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
            onCheckedChange = { stateHolder.setShowIconLabelBackground(it) }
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
            onSelectShape = { stateHolder.setIconShape(it) }
        )

        Spacer(modifier = Modifier.height(10.dp))

        SettingToggleRow(
            title = "Normalize icon sizes",
            subtitle = "Balance visual size across adaptive apps, padded icons, legacy icons, shortcuts, and folders",
            checked = settings.normalizeIconSizes,
            onCheckedChange = { stateHolder.setNormalizeIconSizes(it) }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Reshape legacy icons",
            subtitle = "Clip or place older non-adaptive icons onto a matching shaped plate so every icon shares the same shape",
            checked = settings.reshapeLegacyIcons,
            onCheckedChange = { stateHolder.setReshapeLegacyIcons(it) }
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
            onCheckedChange = { stateHolder.setShowShortcutOwnerBadge(it) }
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
    hasLockAccessibility: Boolean,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLauncherPalette.current
    val launcherState = stateHolder.state
    val settings = launcherState.settings
    val notificationCardContainerCount = launcherState.notificationCardContainers.count { it.enabled }
    val smartHubWidgetCount = launcherState.smartHubWidgets.count { it.enabled }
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
                    page.items.filterIsInstance<HomeItem.NotificationCard>().forEach { card ->
                        add(pageIdx to card)
                    }
                }
            }
        }
        if (placedHubs.isNotEmpty()) {
            SettingsGroupSubheader("Placed Smart Hub Widgets", addTopDivider = false)
            placedHubs.forEachIndexed { idx, (pageIdx, hubCard) ->
                val showWc = hubCard.showWeatherCalendarOverride ?: settings.showWeatherCalendarCard
                val showNotif = hubCard.showNotificationsOverride ?: settings.showNotificationsInNotificationCard
                val showDrawer = hubCard.showAppDrawerOverride ?: settings.showAppDrawerInSmartHub
                val cCount = hubCard.enabledContainerIdsOverride?.size ?: notificationCardContainerCount
                val wCount = hubCard.enabledHubWidgetIdsOverride?.size ?: smartHubWidgetCount
                val activeParts = buildList {
                    if (showWc) add("Weather")
                    if (showNotif) add("Notifications")
                    if (showDrawer) add("App Drawer")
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
            if (notificationCardContainerCount > 0) add("$notificationCardContainerCount container${if (notificationCardContainerCount == 1) "" else "s"}")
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
            onCheckedChange = { stateHolder.setCollapseAutoCollapseContainersOnBack(it) }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Stick container headers while scrolling",
            subtitle = "Keep container and expanded notification group headers pinned at the top until completely scrolled past",
            checked = settings.smartHubStickyContainerHeaders,
            onCheckedChange = { stateHolder.setSmartHubStickyContainerHeaders(it) }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Pin scrolled headers collapsed at top",
            subtitle = "Keep scrolled-past container headers pinned collapsed at the top of Smart Hub (tap any header to jump back to it)",
            checked = settings.smartHubPinCollapsedScrolledHeaders,
            onCheckedChange = { stateHolder.setSmartHubPinCollapsedScrolledHeaders(it) }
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

        if (!settings.hideNotificationCardBackground) {
            SettingSliderRow(
                title = "Smart Hub card padding",
                subtitle = "Inner padding around content inside Smart Hub (0dp = flush edges)",
                value = settings.notificationCardPaddingDp,
                min = NotificationWidgetConfig.MIN_CARD_PADDING_DP,
                max = NotificationWidgetConfig.MAX_CARD_PADDING_DP,
                step = NotificationWidgetConfig.CARD_PADDING_STEP_DP,
                valueSuffix = "dp",
                onValueChange = { stateHolder.setNotificationCardPaddingDp(it) }
            )

            Spacer(modifier = Modifier.height(6.dp))
        }

        SettingToggleRow(
            title = "Hide Smart Hub background",
            subtitle = "Remove the outer Smart Hub frame & border so Weather, Notifications, Containers & Widgets float separately with the same card styling",
            checked = settings.hideNotificationCardBackground,
            onCheckedChange = { stateHolder.setHideNotificationCardBackground(it) }
        )

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Floating Search button in Smart Hub",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary
        )
        Text(
            text = "Customize tap, long-press, swipe-up & slide gestures plus action button order",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            NotificationCardSearchPosition.entries.forEach { pos ->
                val isSelected = pos == settings.notificationCardSearchPosition
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) palette.primaryContainer else palette.cardSurfaceElevated)
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) palette.primary else palette.borderSubtle,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { stateHolder.setNotificationCardSearchPosition(pos) }
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when (pos) {
                            NotificationCardSearchPosition.OFF -> "Off"
                            NotificationCardSearchPosition.BOTTOM_LEFT -> "Left"
                            NotificationCardSearchPosition.BOTTOM_CENTER -> "Center"
                            NotificationCardSearchPosition.BOTTOM_RIGHT -> "Right"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) palette.onPrimaryContainer else palette.textPrimary,
                        maxLines = 1
                    )
                }
            }
        }

        if (settings.notificationCardSearchPosition != NotificationCardSearchPosition.OFF) {
            Spacer(modifier = Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.cardSurfaceSubtle)
                    .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Floating Search gestures",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary
                )
                val tapOptions = remember {
                    listOf(
                        FloatingSearchGestureAction.OFF,
                        FloatingSearchGestureAction.OPEN_DRAWER,
                        FloatingSearchGestureAction.OPEN_SEARCH,
                        FloatingSearchGestureAction.EXPAND_ACTIONS,
                        FloatingSearchGestureAction.LOCK_SCREEN
                    )
                }
                val dragOrHoldOptions = remember { FloatingSearchGestureAction.entries }

                FloatingSearchGestureRow(
                    label = "Tap",
                    selected = settings.floatingSearchTapAction,
                    options = tapOptions,
                    onSelect = { stateHolder.setFloatingSearchTapAction(it) }
                )
                FloatingSearchGestureRow(
                    label = "Long press",
                    selected = settings.floatingSearchLongPressAction,
                    options = dragOrHoldOptions,
                    onSelect = { stateHolder.setFloatingSearchLongPressAction(it) }
                )
                FloatingSearchGestureRow(
                    label = "Swipe up",
                    selected = settings.floatingSearchSwipeUpAction,
                    options = dragOrHoldOptions,
                    onSelect = { stateHolder.setFloatingSearchSwipeUpAction(it) }
                )
                FloatingSearchGestureRow(
                    label = "Slide left / right",
                    selected = settings.floatingSearchSlideAction,
                    options = dragOrHoldOptions,
                    onSelect = { stateHolder.setFloatingSearchSlideAction(it) }
                )
                val floatingUsesLock = settings.floatingSearchTapAction == FloatingSearchGestureAction.LOCK_SCREEN ||
                    settings.floatingSearchLongPressAction == FloatingSearchGestureAction.LOCK_SCREEN ||
                    settings.floatingSearchSwipeUpAction == FloatingSearchGestureAction.LOCK_SCREEN ||
                    settings.floatingSearchSlideAction == FloatingSearchGestureAction.LOCK_SCREEN
                if (floatingUsesLock) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (hasLockAccessibility) palette.cardSurfaceElevated else palette.warningContainer)
                            .border(
                                width = 0.75.dp,
                                color = if (hasLockAccessibility) palette.borderSubtle else palette.warning.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable {
                                onDismiss()
                                uiCallbacks.onOpenAccessibilitySettings()
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(if (hasLockAccessibility) R.drawable.ic_check else R.drawable.ic_lock),
                            contentDescription = null,
                            tint = if (hasLockAccessibility) palette.secondary else palette.warning,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (hasLockAccessibility) {
                                "Lock screen Accessibility service is enabled"
                            } else {
                                "Tap to enable Lock Screen Accessibility service"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasLockAccessibility) palette.textSecondary else palette.warning,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Text(
                    text = "Tip: With Slide set to Actions, keep holding as you slide across Sort, Filter & 3-Dot Menu and lift on a button to open it directly.",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textHint
                )

                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Action buttons order (left → right)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary
                )
                val orderedExtraButtons = remember(settings.floatingSearchButtonOrder) {
                    FloatingSearchExtraButton.sanitizeOrder(settings.floatingSearchButtonOrder)
                }
                orderedExtraButtons.forEachIndexed { idx, btn ->
                    val btnIconRes = when (btn) {
                        FloatingSearchExtraButton.SORT -> R.drawable.ic_sort
                        FloatingSearchExtraButton.FILTER -> R.drawable.ic_filter_list
                        FloatingSearchExtraButton.MENU -> R.drawable.ic_more_vert
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(btnIconRes),
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${idx + 1}. ${btn.label}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { stateHolder.moveFloatingSearchButtonOrder(btn, -1) },
                            enabled = idx > 0,
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_arrow_up),
                                contentDescription = "Move ${btn.label} left",
                                tint = if (idx > 0) palette.textSecondary else palette.textHint.copy(alpha = 0.35f),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        IconButton(
                            onClick = { stateHolder.moveFloatingSearchButtonOrder(btn, +1) },
                            enabled = idx < orderedExtraButtons.lastIndex,
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_arrow_down),
                                contentDescription = "Move ${btn.label} right",
                                tint = if (idx < orderedExtraButtons.lastIndex) palette.textSecondary else palette.textHint.copy(alpha = 0.35f),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }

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
                if (settings.pinNotificationsInSmartHub) add("pinned")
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
            onCheckedChange = { stateHolder.setShowNotificationBadges(it) }
        )

        Spacer(modifier = Modifier.height(6.dp))

        SettingToggleRow(
            title = "Show notification dialog on app tap",
            subtitle = "Tapping an app with active notifications opens its notifications with swipe actions & a Launch button",
            checked = settings.openNotificationDialogOnAppTap,
            onCheckedChange = { stateHolder.setOpenNotificationDialogOnAppTap(it) }
        )

        SettingsGroupSubheader("Weather & Calendar")
        val wcLabel = buildString {
            append("Weather & Calendar settings")
            val tags = buildList {
                if (settings.showWeatherInNotificationCard) add(if (settings.weatherUseFahrenheit) "°F" else "°C")
                if (settings.showCalendarInNotificationCard) add("${settings.calendarEventCount} events")
                if (settings.pinWeatherCalendarInNotificationCard) add("pinned")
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

@Composable
internal fun FloatingSearchGestureRow(
    label: String,
    selected: FloatingSearchGestureAction,
    options: List<FloatingSearchGestureAction>,
    onSelect: (FloatingSearchGestureAction) -> Unit
) {
    val palette = LocalLauncherPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = palette.textSecondary
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { opt ->
                val isSel = opt == selected
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSel) palette.primaryContainer else palette.cardSurfaceElevated)
                        .border(
                            width = if (isSel) 1.25.dp else 0.75.dp,
                            color = if (isSel) palette.primary else palette.borderSubtle,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable { onSelect(opt) }
                        .padding(vertical = 6.dp, horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = opt.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSel) palette.onPrimaryContainer else palette.textPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
internal fun GesturesSettingsSection(
    stateHolder: LauncherStateHolder,
    uiCallbacks: LauncherSettingsUiCallbacks,
    allApps: List<AppInfo> = emptyList(),
    appIconByPackage: Map<String, ImageBitmap?> = emptyMap(),
    shortcutIcons: Map<String, ImageBitmap?> = emptyMap(),
    hasLockAccessibility: Boolean,
    hasNotificationAccess: Boolean,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDismiss: () -> Unit
) {
    val launcherState = stateHolder.state
    val settings = launcherState.settings
    val palette = LocalLauncherPalette.current
    val appsByKey = remember(allApps) { allApps.associateBy { it.key } }
    val launcherOnlyActions = remember {
        listOf(
            HomeGestureAction.LOCK_SCREEN,
            HomeGestureAction.OPEN_DRAWER,
            HomeGestureAction.OPEN_SEARCH,
            HomeGestureAction.OPEN_SETTINGS,
            HomeGestureAction.PULL_NOTIFICATIONS,
            HomeGestureAction.PULL_STATUS_BAR,
            HomeGestureAction.RECENTS,
            HomeGestureAction.NOTIFICATIONS
        )
    }
    var pickingAppForSlot by remember { mutableStateOf<HomeGestureSlot?>(null) }
    var pickingShortcutForSlot by remember { mutableStateOf<HomeGestureSlot?>(null) }

    val usesAccessibilityGesture = settings.doubleTapHomeAction.needsAccessibility ||
        settings.swipeUpHomeAction.needsAccessibility ||
        settings.swipeDownHomeAction.needsAccessibility
    val usesNotificationGesture = settings.doubleTapHomeAction.needsNotificationAccess ||
        settings.swipeUpHomeAction.needsNotificationAccess ||
        settings.swipeDownHomeAction.needsNotificationAccess
    val isCustomGestures = settings.doubleTapHomeAction != HomeGestureAction.LOCK_SCREEN ||
        settings.doubleTapHomeTarget.isNotEmpty() ||
        settings.swipeUpHomeAction != HomeGestureAction.OPEN_DRAWER ||
        settings.swipeUpHomeTarget.isNotEmpty() ||
        settings.swipeDownHomeAction != HomeGestureAction.OPEN_SEARCH ||
        settings.swipeDownHomeTarget.isNotEmpty() ||
        !settings.drawerSwipeDownToClose

    fun onPickShortcutForSlot(slot: HomeGestureSlot) {
        if (launcherState.pinnedShortcuts.isEmpty()) {
            uiCallbacks.onPickGestureShortcut(slot)
        } else {
            pickingShortcutForSlot = slot
        }
    }

    CollapsibleSettingsSection(
        iconRes = R.drawable.ic_arrow_up,
        title = "Gestures",
        summary = summary,
        expanded = expanded,
        onToggle = onToggle
    ) {
        SettingsGroupSubheader("Home Screen Gestures", addTopDivider = false)
        GestureActionPickerSection(
            title = "Double-tap empty area",
            subtitle = "Action when double-tapping empty wallpaper on any Home page",
            selectedAction = settings.doubleTapHomeAction,
            currentValueLabel = formatHomeGestureLabel(
                settings.doubleTapHomeAction,
                settings.doubleTapHomeTarget,
                appsByKey,
                launcherState.pinnedShortcuts
            ),
            launcherActions = launcherOnlyActions,
            onSelectOff = { stateHolder.setHomeGesture(HomeGestureSlot.DOUBLE_TAP, HomeGestureAction.NONE) },
            onPickApp = { pickingAppForSlot = HomeGestureSlot.DOUBLE_TAP },
            onPickShortcut = { onPickShortcutForSlot(HomeGestureSlot.DOUBLE_TAP) },
            onSelectLauncherAction = { stateHolder.setHomeGesture(HomeGestureSlot.DOUBLE_TAP, it) }
        )

        Spacer(modifier = Modifier.height(10.dp))

        GestureActionPickerSection(
            title = "Swipe up on Home",
            subtitle = "Action when swiping upward on the Home Screen",
            selectedAction = settings.swipeUpHomeAction,
            currentValueLabel = formatHomeGestureLabel(
                settings.swipeUpHomeAction,
                settings.swipeUpHomeTarget,
                appsByKey,
                launcherState.pinnedShortcuts
            ),
            launcherActions = launcherOnlyActions,
            onSelectOff = { stateHolder.setHomeGesture(HomeGestureSlot.SWIPE_UP, HomeGestureAction.NONE) },
            onPickApp = { pickingAppForSlot = HomeGestureSlot.SWIPE_UP },
            onPickShortcut = { onPickShortcutForSlot(HomeGestureSlot.SWIPE_UP) },
            onSelectLauncherAction = { stateHolder.setHomeGesture(HomeGestureSlot.SWIPE_UP, it) }
        )

        Spacer(modifier = Modifier.height(10.dp))

        GestureActionPickerSection(
            title = "Swipe down on Home",
            subtitle = "Action when swiping downward on the Home Screen",
            selectedAction = settings.swipeDownHomeAction,
            currentValueLabel = formatHomeGestureLabel(
                settings.swipeDownHomeAction,
                settings.swipeDownHomeTarget,
                appsByKey,
                launcherState.pinnedShortcuts
            ),
            launcherActions = launcherOnlyActions,
            onSelectOff = { stateHolder.setHomeGesture(HomeGestureSlot.SWIPE_DOWN, HomeGestureAction.NONE) },
            onPickApp = { pickingAppForSlot = HomeGestureSlot.SWIPE_DOWN },
            onPickShortcut = { onPickShortcutForSlot(HomeGestureSlot.SWIPE_DOWN) },
            onSelectLauncherAction = { stateHolder.setHomeGesture(HomeGestureSlot.SWIPE_DOWN, it) }
        )

        if (usesAccessibilityGesture) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (hasLockAccessibility) palette.cardSurfaceElevated else palette.warningContainer)
                    .border(
                        width = 0.75.dp,
                        color = if (hasLockAccessibility) palette.borderSubtle else palette.warning.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .clickable {
                        onDismiss()
                        uiCallbacks.onOpenAccessibilitySettings()
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(if (hasLockAccessibility) R.drawable.ic_check else R.drawable.ic_lock),
                    contentDescription = null,
                    tint = if (hasLockAccessibility) palette.secondary else palette.warning,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (hasLockAccessibility) {
                        "Accessibility service is enabled for Lock / Shade / Recents gestures"
                    } else {
                        "Tap to enable Accessibility service (required for Lock, Shade & Recents)"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hasLockAccessibility) palette.textSecondary else palette.warning,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (usesNotificationGesture && !hasNotificationAccess) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.warningContainer)
                    .border(0.75.dp, palette.warning.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    .clickable {
                        onDismiss()
                        uiCallbacks.onOpenNotificationAccessSettings()
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_notifications),
                    contentDescription = null,
                    tint = palette.warning,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Tap to enable Notification Access for the Notifications gesture",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.warning,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        SettingsGroupSubheader("App Drawer Gesture")
        SettingToggleRow(
            title = "Swipe down to close App Drawer",
            subtitle = "Pull down from the top handle or top of the app grid to close the App Drawer",
            checked = settings.drawerSwipeDownToClose,
            onCheckedChange = { stateHolder.setDrawerSwipeDownToClose(it) }
        )

        if (isCustomGestures) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = {
                    stateHolder.resetGesturesToDefaults()
                    uiCallbacks.onShowToast("Gestures reset to defaults")
                }) {
                    Text("Reset gestures to defaults", color = palette.primary)
                }
            }
        }
    }

    pickingAppForSlot?.let { slot ->
        GestureAppPickerDialog(
            title = "App for ${slot.label}",
            allApps = allApps,
            iconShape = settings.iconShape,
            onDismiss = { pickingAppForSlot = null },
            onSelectApp = { app ->
                stateHolder.setHomeGesture(slot, HomeGestureAction.LAUNCH_APP, app.key)
                pickingAppForSlot = null
                uiCallbacks.onShowToast("${app.label} set for ${slot.label}")
            }
        )
    }

    pickingShortcutForSlot?.let { slot ->
        GestureSavedShortcutPickerDialog(
            title = "Shortcut for ${slot.label}",
            shortcuts = launcherState.pinnedShortcuts.values.sortedBy { it.label.lowercase() },
            shortcutIcons = shortcutIcons,
            appIconByPackage = appIconByPackage,
            iconShape = settings.iconShape,
            onBrowseAllShortcuts = {
                pickingShortcutForSlot = null
                uiCallbacks.onPickGestureShortcut(slot)
            },
            onDismiss = { pickingShortcutForSlot = null },
            onSelectShortcut = { sc ->
                stateHolder.setHomeGesture(slot, HomeGestureAction.LAUNCH_SHORTCUT, sc.id)
                pickingShortcutForSlot = null
                uiCallbacks.onShowToast("Shortcut '${sc.label}' set for ${slot.label}")
            }
        )
    }
}

@Composable
private fun GestureAppPickerDialog(
    title: String,
    allApps: List<AppInfo>,
    iconShape: com.anu.launcher.model.IconShapeOption,
    onDismiss: () -> Unit,
    onSelectApp: (AppInfo) -> Unit
) {
    val palette = LocalLauncherPalette.current
    var query by remember { mutableStateOf("") }
    val filteredApps = remember(allApps, query) {
        val q = query.trim()
        if (q.isEmpty()) {
            allApps
        } else {
            allApps
                .mapNotNull { app ->
                    val rank = AppSearchMatcher.labelOrPackageMatchRank(app.label, app.packageName, q)
                    if (rank >= 0) rank to app else null
                }
                .sortedWith(compareBy<Pair<Int, AppInfo>> { it.first }.thenBy { it.second.label.lowercase() })
                .map { it.second }
        }
    }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.cancel),
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search apps…") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(filteredApps, key = { it.key }) { app ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectApp(app) }
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIconImage(app = app, size = 32.dp, iconShape = iconShape)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GestureSavedShortcutPickerDialog(
    title: String,
    shortcuts: List<PinnedShortcut>,
    shortcutIcons: Map<String, ImageBitmap?>,
    appIconByPackage: Map<String, ImageBitmap?>,
    iconShape: com.anu.launcher.model.IconShapeOption,
    onBrowseAllShortcuts: () -> Unit,
    onDismiss: () -> Unit,
    onSelectShortcut: (PinnedShortcut) -> Unit
) {
    val palette = LocalLauncherPalette.current
    var query by remember { mutableStateOf("") }
    val filtered = remember(shortcuts, query) {
        val q = query.trim()
        if (q.isEmpty()) shortcuts
        else shortcuts.filter {
            it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true)
        }
    }

    LauncherBottomSheetDialog(
        onDismiss = onDismiss,
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.cancel),
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            ActionMenuRow(
                iconRes = R.drawable.ic_add,
                label = "Pick or create new shortcut…",
                tint = palette.primary,
                onClick = onBrowseAllShortcuts
            )
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search saved shortcuts…") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(filtered, key = { it.id }) { sc ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectShortcut(sc) }
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PinnedShortcutIcon(
                            shortcut = sc,
                            icon = shortcutIcons[sc.id],
                            parentAppIcon = appIconByPackage[sc.packageName],
                            size = 32.dp,
                            iconShape = iconShape
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = sc.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SystemPermissionsSettingsSection(
    stateHolder: LauncherStateHolder,
    uiCallbacks: LauncherSettingsUiCallbacks,
    hasNotificationAccess: Boolean,
    hasLockAccessibility: Boolean,
    hasContactsPermission: Boolean,
    hasSavedCrashLog: Boolean,
    hasSavedErrorLog: Boolean,
    hasSavedDebugLog: Boolean = false,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDismiss: () -> Unit,
    onClearSavedLogs: () -> Unit,
    onRequestResetAllSettings: () -> Unit = {}
) {
    val settings = stateHolder.state.settings
    val palette = LocalLauncherPalette.current

    CollapsibleSettingsSection(
        iconRes = R.drawable.ic_settings,
        title = "Permissions, Backup & System",
        summary = summary,
        expanded = expanded,
        onToggle = onToggle
    ) {
        SettingsGroupSubheader("Permissions", addTopDivider = false)
        ActionMenuRow(
            iconRes = R.drawable.ic_notifications,
            label = if (hasNotificationAccess) {
                "Notification access (Enabled)"
            } else {
                "Notification access (Tap to enable)"
            }
        ) {
            onDismiss()
            uiCallbacks.onOpenNotificationAccessSettings()
        }

        ActionMenuRow(
            iconRes = R.drawable.ic_lock,
            label = if (hasLockAccessibility) {
                "Lock screen accessibility (Enabled)"
            } else {
                "Lock screen accessibility (Tap to enable)"
            }
        ) {
            onDismiss()
            uiCallbacks.onOpenAccessibilitySettings()
        }

        ActionMenuRow(
            iconRes = R.drawable.ic_person,
            label = if (hasContactsPermission) {
                "Contacts search access (Enabled)"
            } else {
                "Contacts search access (Tap to enable)"
            }
        ) {
            onDismiss()
            uiCallbacks.onRequestContactsPermission()
        }

        SettingsGroupSubheader("Backup & Diagnostics")
        ActionMenuRow(
            iconRes = R.drawable.ic_backup,
            label = stringResource(R.string.backup_layout)
        ) {
            onDismiss()
            uiCallbacks.onBackupLayout()
        }

        ActionMenuRow(
            iconRes = R.drawable.ic_restore,
            label = stringResource(R.string.restore_layout)
        ) {
            onDismiss()
            uiCallbacks.onRestoreLayout()
        }

        Spacer(modifier = Modifier.height(6.dp))
        SettingToggleRow(
            title = "Enable verbose debug logging",
            subtitle = "Persist debug & info events in a rolling log file across restarts and Android Logcat (warnings, errors & crashes are always saved)",
            checked = settings.enableDebugLogging,
            onCheckedChange = { stateHolder.setEnableDebugLogging(it) }
        )
        Spacer(modifier = Modifier.height(4.dp))

        val logBadgeSuffix = when {
            hasSavedCrashLog && hasSavedErrorLog -> " (crash & errors captured)"
            hasSavedCrashLog -> " (crash log captured)"
            hasSavedErrorLog -> " (errors captured)"
            hasSavedDebugLog -> " (debug logs saved)"
            else -> ""
        }

        ActionMenuRow(
            iconRes = R.drawable.ic_info,
            label = "View logs$logBadgeSuffix",
            tint = if (hasSavedCrashLog) palette.warning else palette.primary
        ) {
            onDismiss()
            uiCallbacks.onOpenLogViewer()
        }

        ActionMenuRow(
            iconRes = R.drawable.ic_info,
            label = "Export debug logs$logBadgeSuffix",
            tint = if (hasSavedCrashLog) palette.warning else palette.textPrimary
        ) {
            onDismiss()
            uiCallbacks.onExportDebugLogs()
        }

        ActionMenuRow(
            iconRes = R.drawable.ic_info,
            label = "Export error logs only$logBadgeSuffix",
            tint = if (hasSavedCrashLog || hasSavedErrorLog) palette.warning else palette.textPrimary
        ) {
            onDismiss()
            uiCallbacks.onExportErrorLogs()
        }

        if (hasSavedCrashLog || hasSavedErrorLog || hasSavedDebugLog) {
            val clearLabel = when {
                hasSavedCrashLog && (hasSavedErrorLog || hasSavedDebugLog) -> "Clear saved crash & launcher logs"
                hasSavedCrashLog -> "Clear saved crash log"
                hasSavedErrorLog -> "Clear saved error logs"
                else -> "Clear saved debug logs"
            }
            ActionMenuRow(
                iconRes = R.drawable.ic_delete,
                label = clearLabel,
                tint = palette.danger
            ) {
                onClearSavedLogs()
            }
        }

        ActionMenuRow(
            iconRes = R.drawable.ic_refresh,
            label = "Reset all settings to defaults",
            tint = palette.danger
        ) {
            onRequestResetAllSettings()
        }

        SettingsGroupSubheader("System")
        ActionMenuRow(
            iconRes = R.drawable.ic_home,
            label = "Default Home app settings"
        ) {
            onDismiss()
            uiCallbacks.onOpenDefaultHomeSettings()
        }

        ActionMenuRow(
            iconRes = R.drawable.ic_refresh,
            label = "Restart launcher"
        ) {
            onDismiss()
            uiCallbacks.onRestartLauncher()
        }
    }
}
